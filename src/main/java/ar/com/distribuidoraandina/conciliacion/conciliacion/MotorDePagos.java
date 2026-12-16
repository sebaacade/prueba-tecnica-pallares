package ar.com.distribuidoraandina.conciliacion.conciliacion;

import static ar.com.distribuidoraandina.conciliacion.conciliacion.Formato.dia;
import static ar.com.distribuidoraandina.conciliacion.conciliacion.Formato.pesos;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import ar.com.distribuidoraandina.conciliacion.conciliacion.Deuda.Aplicacion;
import ar.com.distribuidoraandina.conciliacion.lectura.Montos;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.CuentaCorriente;
import ar.com.distribuidoraandina.conciliacion.modelo.EstadoPago;
import ar.com.distribuidoraandina.conciliacion.modelo.ExtractoBancario;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaLibro;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaPagos;
import ar.com.distribuidoraandina.conciliacion.modelo.ItemRevision;
import ar.com.distribuidoraandina.conciliacion.modelo.LibroCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.MovimientoBanco;
import ar.com.distribuidoraandina.conciliacion.modelo.MovimientoBanco.Cuenta;
import ar.com.distribuidoraandina.conciliacion.modelo.Proveedor;
import ar.com.distribuidoraandina.conciliacion.modelo.ResultadoPagos;
import ar.com.distribuidoraandina.conciliacion.modelo.Retencion;
import ar.com.distribuidoraandina.conciliacion.modelo.Origen;
import ar.com.distribuidoraandina.conciliacion.modelo.PagoConciliado;
import ar.com.distribuidoraandina.conciliacion.modelo.SaldoAnterior;
import ar.com.distribuidoraandina.conciliacion.modelo.TipoMovimiento;

/**
 * Cruza pagos del banco, retenciones y notas de crédito contra las facturas (pregunta 2).
 *
 * <p>Estrategia, de la más segura a la menos segura (contrato en skills/conciliar-pagos/SKILL.md):
 * referencia de factura en el banco → monto exacto de una o varias facturas del proveedor →
 * total mal tipeado → pago duplicado → pago parcial → "Para revisar". Ante la duda, nunca se adivina (R99).
 */
public class MotorDePagos {

	private static final Pattern DOLARES = Pattern.compile("USD ([\\d.,]+)");
	/** Una diferencia menor a este porcentaje de la factura se trata como "se pagó de menos" y no como pago parcial (D26). */
	private static final BigDecimal DIFERENCIA_CHICA = new BigDecimal("0.01");
	private static final int MAXIMO_PARA_COMBINAR = 16;

	private record PagoSuelto(Proveedor proveedor, LocalDate fecha, BigDecimal importe) {
	}

	private record Identificado(Optional<Proveedor> proveedor, String problema) {
	}

	private final Padron padron;
	private final BigDecimal tolerancia;
	private final LocalDate cierre;
	private final String empresa;
	private final List<Deuda> deudas = new ArrayList<>();
	private final List<PagoConciliado> pagos = new ArrayList<>();
	private final List<PagoSuelto> pagosSueltos = new ArrayList<>();
	private final List<ItemRevision> revisar = new ArrayList<>();

	public MotorDePagos(LibroCompras libro, BigDecimal tolerancia, LocalDate cierre, String empresa) {
		this.padron = new Padron(libro.proveedores());
		this.tolerancia = tolerancia;
		this.cierre = cierre;
		this.empresa = empresa;
		for (SaldoAnterior s : libro.saldosAnteriores()) {
			Deuda d = new Deuda(Origen.MES_ANTERIOR, s.fila(), s.fecha(), s.tipo(), s.numero(), padron.deFactura(s.cuit(), s.proveedor()),
					s.proveedor(), s.saldo(), BigDecimal.ZERO, s.saldo(), Optional.empty());
			if (s.pagadoACuenta().signum() != 0) {
				d.aclaraciones.add("saldo del mes anterior: total " + pesos(s.total()) + " menos " + pesos(s.pagadoACuenta()) + " pagado a cuenta (R15)");
			}
			deudas.add(d);
		}
		libro.facturas().forEach(f -> agregar(f, Origen.LIBRO));
	}

	public ResultadoPagos conciliar(ExtractoBancario extracto, List<Retencion> retenciones, List<FacturaLibro> sinRegistrar,
			List<Comprobante> comprobantes) {
		// Un comprobante posterior al cierre (por ejemplo, de diciembre) puede explicar un pago, pero no es deuda del mes.
		sinRegistrar.forEach(f -> agregar(f, f.fecha().isAfter(cierre) ? Origen.MES_SIGUIENTE : Origen.SIN_REGISTRAR));
		for (Deuda d : activas()) {
			comprobantes.stream()
					.filter(c -> c.esComprobanteFiscal() && c.moneda().equals("ARS") && c.numero().equals(d.numero)
							&& d.proveedor.filter(p -> p.cuit().equals(c.emisor())).isPresent()
							&& c.total().compareTo(d.importe.abs()) != 0)
					.findFirst().ifPresent(c -> d.totalSegunComprobante = Optional.of(c.total()));
		}
		aplicarNotasDeCreditoExactas();
		retenciones.forEach(this::aplicarRetencion);
		conciliarMovimientos(extracto);
		return new ResultadoPagos(facturas(), pagos, cuentas(), revisar);
	}

	// ---------------------------------------------------------------- carga

	private void agregar(FacturaLibro f, Origen origen) {
		Optional<Proveedor> proveedor = padron.deFactura(f.cuit(), f.proveedor());
		Optional<BigDecimal> dolares = Optional.empty();
		if (f.observaciones() != null) {
			Matcher m = DOLARES.matcher(f.observaciones());
			if (m.find()) {
				dolares = Optional.of(Montos.desdeTexto(m.group(1)));
			}
		}
		BigDecimal componentes = f.neto().add(f.noGravado()).add(f.iva()).add(f.percepciones());
		Deuda d = new Deuda(origen, f.fila(), f.fecha(), f.tipo(), f.numero(), proveedor, f.proveedor(),
				f.total(), f.neto(), componentes, dolares);
		// Regla R17
		if (proveedor.isPresent() && f.cuit().flatMap(padron::porCuit).isEmpty()) {
			d.aclaraciones.add(f.cuit().isEmpty()
					? "el libro no tiene CUIT; se identificó al proveedor por el nombre (R17)"
					: "el CUIT del libro (" + f.cuit().get() + ") no está en el padrón; el del proveedor es " + proveedor.get().cuit() + " (R17)");
		}
		if (proveedor.isEmpty()) {
			d.problemas.add("no se pudo identificar al proveedor en el padrón (R17)");
		}
		// Regla R19
		deudas.stream().filter(o -> !o.esDuplicado && mismaFactura(o, d)).findFirst().ifPresent(original -> {
			d.esDuplicado = true;
			d.problemas.add("registro duplicado: la misma factura ya está en la fila " + original.fila + "; se cuenta una sola vez (R19)");
			revisar.add(new ItemRevision(ItemRevision.LIBRO_VS_COMPROBANTE, d.nombre(),
					"La " + d.etiquetaCorta() + " está registrada dos veces en el libro (filas " + original.fila + " y " + d.fila + ")",
					"Borrar el registro de la fila " + d.fila));
		});
		deudas.add(d);
	}

	private static boolean mismaFactura(Deuda a, Deuda b) {
		boolean mismoProveedor = a.proveedor.isPresent() && b.proveedor.isPresent()
				? a.proveedor.get().cuit().equals(b.proveedor.get().cuit())
				: a.nombreEnLibro.equalsIgnoreCase(b.nombreEnLibro);
		return mismoProveedor && a.tipo.equals(b.tipo) && a.numero.equals(b.numero);
	}

	private List<Deuda> activas() {
		return deudas.stream().filter(d -> !d.esDuplicado).toList();
	}

	private List<Deuda> abiertasDe(Proveedor proveedor) {
		return activas().stream().filter(d -> d.esDe(proveedor) && d.saldo().abs().compareTo(tolerancia) >= 0).toList();
	}

	// ---------------------------------------------------------------- notas de crédito y retenciones

	/** Regla R05: una NC que anula exactamente una única factura del mismo proveedor se aplica a esa factura. */
	private void aplicarNotasDeCreditoExactas() {
		for (Deuda nc : activas().stream().filter(Deuda::esNotaDeCredito).toList()) {
			List<Deuda> candidatas = activas().stream()
					.filter(f -> !f.esNotaDeCredito() && nc.proveedor.isPresent() && f.esDe(nc.proveedor.get())
							&& f.saldo().compareTo(nc.saldo().negate()) == 0)
					.toList();
			if (candidatas.size() == 1) {
				aplicarNotaDeCredito(nc, candidatas.getFirst(), nc.fecha);
				candidatas.getFirst().aclaraciones.add("anulada por la " + nc.etiquetaCorta() + " por el mismo importe");
			}
		}
	}

	private static void aplicarNotaDeCredito(Deuda nc, Deuda factura, LocalDate fecha) {
		BigDecimal monto = nc.saldo().negate();
		factura.aplicaciones.add(new Aplicacion(fecha, Aplicacion.Clase.NOTA_DE_CREDITO, monto,
				nc.etiquetaCorta() + " " + pesos(monto)));
		nc.aplicaciones.add(new Aplicacion(fecha, Aplicacion.Clase.NOTA_DE_CREDITO, monto.negate(),
				"aplicada a la " + factura.etiquetaCorta()));
	}

	private void aplicarRetencion(Retencion r) {
		Optional<Proveedor> proveedor = padron.porCuit(r.cuit());
		String nombre = proveedor.map(Proveedor::razonSocial).orElse(r.razonSocial());
		// Regla R06
		BigDecimal esperado = r.baseImponible().multiply(r.alicuota()).divide(new BigDecimal(100), 2, RoundingMode.HALF_UP);
		if (esperado.subtract(r.importe()).abs().compareTo(DIFERENCIA_CHICA) > 0) {
			revisar.add(new ItemRevision(ItemRevision.RETENCION, nombre,
					"Retención " + r.certificado() + ": " + pesos(r.baseImponible()) + " × " + r.alicuota() + " % da " + pesos(esperado)
							+ ", pero se retuvo " + pesos(r.importe()) + " (R06)",
					"Revisar el certificado de retención"));
		}
		Optional<Deuda> factura = Optional.empty();
		String aclaracion = null;
		if (r.comprobante().isPresent() && proveedor.isPresent()) {
			factura = activas().stream().filter(d -> d.esDe(proveedor.get()) && d.numero.equals(r.comprobante().get())).findFirst();
		}
		else if (proveedor.isPresent()) {
			// Regla R07
			List<Deuda> porBase = activas().stream()
					.filter(d -> d.esDe(proveedor.get()) && !d.esNotaDeCredito() && d.neto.compareTo(r.baseImponible()) == 0).toList();
			if (porBase.size() == 1) {
				factura = Optional.of(porBase.getFirst());
				aclaracion = "la retención del " + dia(r.fecha()) + " no indicaba la factura; se asignó porque su base es igual al neto (R07)";
			}
		}
		if (factura.isEmpty()) {
			revisar.add(new ItemRevision(ItemRevision.RETENCION, nombre,
					"La retención " + r.certificado() + " de " + pesos(r.importe()) + " (" + dia(r.fecha()) + ") no se puede asignar a una factura",
					"Indicar a qué factura corresponde"));
			return;
		}
		Deuda d = factura.get();
		if (aclaracion != null && !d.aclaraciones.contains(aclaracion)) {
			d.aclaraciones.add(aclaracion);
		}
		if (r.comprobante().isPresent() && d.neto.compareTo(r.baseImponible()) != 0) {
			d.problemas.add("la base de la retención (" + pesos(r.baseImponible()) + ") no es el neto de la factura (R06)");
		}
		String impuesto = r.impuesto().toUpperCase().contains("GANANCIAS") ? "Ganancias" : "IIBB";
		d.aplicaciones.add(new Aplicacion(r.fecha(), Aplicacion.Clase.RETENCION, r.importe(),
				"retención " + impuesto + " " + pesos(r.importe())));
	}

	// ---------------------------------------------------------------- pagos del banco

	private void conciliarMovimientos(ExtractoBancario extracto) {
		Map<Long, MovimientoBanco> devoluciones = new HashMap<>();
		extracto.deTipo(TipoMovimiento.DEVOLUCION_DE_TRANSFERENCIA)
				.forEach(d -> d.identificacion().operacionDevuelta().ifPresent(op -> devoluciones.put(op, d)));
		List<MovimientoBanco> movimientos = extracto.movimientos().stream()
				.filter(m -> m.tipo() == TipoMovimiento.PAGO_A_PROVEEDOR || m.tipo() == TipoMovimiento.DEVOLUCION_DE_TRANSFERENCIA)
				.sorted(Comparator.comparing(MovimientoBanco::fecha))
				.toList();
		for (MovimientoBanco m : movimientos) {
			// Regla R12
			if (m.tipo() == TipoMovimiento.DEVOLUCION_DE_TRANSFERENCIA) {
				pagos.add(pago(m, "", "", "— No cuenta", "devolución de una transferencia rechazada; se cancela con el débito original (R12)"));
				continue;
			}
			MovimientoBanco devolucion = m.numeroOperacion().map(devoluciones::get).orElse(null);
			if (devolucion != null) {
				String proveedor = identificar(m).proveedor().map(Proveedor::razonSocial).orElse("");
				pagos.add(pago(m, proveedor, "", "— No cuenta",
						"el banco la rechazó y la devolvió el " + dia(devolucion.fecha()) + ": no cuenta como pago (R12)"));
				continue;
			}
			conciliar(m);
		}
	}

	/** Regla R03: CUIT → alias → nombre truncado. Un cheque no identifica a nadie. */
	private Identificado identificar(MovimientoBanco m) {
		var id = m.identificacion();
		if (id.cuit().isPresent()) {
			Optional<Proveedor> p = padron.porCuit(id.cuit().get());
			return new Identificado(p, p.isEmpty() ? "el CUIT " + id.cuit().get() + " no está en el padrón de proveedores" : null);
		}
		if (id.alias().isPresent()) {
			Optional<Proveedor> p = padron.porAlias(id.alias().get());
			return new Identificado(p, p.isEmpty() ? "el alias " + id.alias().get() + " no está en el padrón" : null);
		}
		if (id.nombre().isPresent()) {
			List<Proveedor> candidatos = padron.porNombre(id.nombre().get());
			if (candidatos.size() == 1) {
				return new Identificado(Optional.of(candidatos.getFirst()), null);
			}
			return new Identificado(Optional.empty(), candidatos.isEmpty()
					? "el nombre \"" + id.nombre().get() + "\" no coincide con ningún proveedor"
					: "el nombre \"" + id.nombre().get() + "\" coincide con varios proveedores: "
							+ candidatos.stream().map(Proveedor::razonSocial).collect(Collectors.joining(", ")));
		}
		return new Identificado(Optional.empty(), "el movimiento no dice a quién se pagó");
	}

	private void conciliar(MovimientoBanco m) {
		if (m.identificacion().cheque().isPresent()) {
			conciliarCheque(m);
			return;
		}
		Identificado id = identificar(m);
		if (id.proveedor().isEmpty()) {
			sinFactura(m, null, "No sabemos a quién se pagó: " + id.problema() + " (R03, R25)",
					"Identificar al destinatario y la factura que se pagó");
			return;
		}
		Proveedor proveedor = id.proveedor().get();
		if (m.cuenta() == Cuenta.DOLARES) {
			conciliarEnDolares(m, proveedor);
			return;
		}
		BigDecimal importe = m.importe();
		List<Deuda> abiertas = abiertasDe(proveedor).stream().filter(d -> d.importeEnDolares.isEmpty()).toList();

		// 1. La referencia del banco indica la factura.
		Optional<Deuda> referida = m.identificacion().facturaReferida()
				.flatMap(n -> activas().stream().filter(d -> d.esDe(proveedor) && d.numero.equals(n)).findFirst());
		if (referida.isPresent()) {
			Deuda f = referida.get();
			if (f.saldo().compareTo(tolerancia) < 0) {
				duplicado(m, proveedor, f);
				return;
			}
			Optional<List<Deuda>> combinacion = elegir(combinaciones(abiertas, importe).stream().filter(c -> c.contains(f)).toList());
			if (combinacion.isPresent()) {
				aplicar(m, proveedor, combinacion.get());
				return;
			}
			if (importe.compareTo(f.saldo()) < 0) {
				aplicarParcial(m, proveedor, f);
				return;
			}
		}

		// 2. Monto exacto de una factura, o de una combinación (varias facturas, factura − NC). Reglas R05, R08.
		List<List<Deuda>> combinaciones = combinaciones(abiertas, importe);
		Optional<List<Deuda>> elegida = elegir(combinaciones);
		if (elegida.isPresent()) {
			aplicar(m, proveedor, elegida.get());
			return;
		}
		if (!combinaciones.isEmpty()) {
			sinFactura(m, proveedor, "El pago coincide con más de una combinación de facturas (R08)",
					"Indicar cuál se pagó: " + combinaciones.stream().map(MotorDePagos::etiquetas).collect(Collectors.joining(" / ")));
			return;
		}

		// 3. Regla R04: el total del libro está mal, pero neto + IVA es lo pagado.
		List<Deuda> malTipeadas = abiertas.stream().filter(d -> !d.esNotaDeCredito() && !cerca(d.importe, importe)
				&& (cerca(d.sumaDeComponentes, importe) || d.totalSegunComprobante.filter(t -> cerca(t, importe)).isPresent())).toList();
		if (malTipeadas.size() == 1) {
			aplicarConTotalMalTipeado(m, proveedor, malTipeadas.getFirst());
			return;
		}

		// 4. Regla R13: coincide con una factura que ya estaba cancelada.
		List<Deuda> canceladas = activas().stream().filter(d -> d.esDe(proveedor) && !d.esNotaDeCredito()
				&& d.saldo().abs().compareTo(tolerancia) < 0 && cerca(d.importe, importe)).toList();
		if (!canceladas.isEmpty()) {
			duplicado(m, proveedor, canceladas.getFirst());
			return;
		}

		// 5. Regla R10: casi el total de una única factura (se pagó de menos).
		List<Deuda> cercanas = abiertas.stream().filter(d -> !d.esNotaDeCredito() && d.saldo().compareTo(importe) > 0
				&& d.saldo().subtract(importe).compareTo(d.importe.multiply(DIFERENCIA_CHICA)) < 0).toList();
		if (cercanas.size() == 1) {
			aplicarParcial(m, proveedor, cercanas.getFirst());
			return;
		}

		// 6. Regla R25: no se encontró la factura.
		String pendientes = abiertas.stream().filter(d -> d.saldo().signum() > 0)
				.map(d -> d.etiquetaCorta() + " (saldo " + pesos(d.saldo()) + ")").collect(Collectors.joining(", "));
		sinFactura(m, proveedor, "El pago no coincide con ninguna factura pendiente del proveedor (R25)",
				pendientes.isEmpty() ? "El proveedor no tiene facturas pendientes: pedir la factura o verificar si es un anticipo"
						: "Facturas pendientes del proveedor: " + pendientes);
	}

	/** Regla R11: un cheque se asigna solo si su importe coincide exacto con una única factura pendiente. */
	private void conciliarCheque(MovimientoBanco m) {
		String cheque = "cheque N° " + m.identificacion().cheque().get();
		List<Deuda> candidatas = activas().stream().filter(d -> !d.esNotaDeCredito() && d.importeEnDolares.isEmpty()
				&& d.saldo().compareTo(m.importe()) == 0).toList();
		if (candidatas.size() != 1) {
			sinFactura(m, null, "El " + cheque + " no dice a quién se pagó, y su importe "
					+ (candidatas.isEmpty() ? "no coincide con ninguna factura pendiente" : "coincide con varias facturas") + " (R11)",
					candidatas.isEmpty() ? "Buscar el cheque en la chequera" : "Indicar cuál: " + etiquetas(candidatas));
			return;
		}
		Deuda f = candidatas.getFirst();
		f.aplicaciones.add(new Aplicacion(m.fecha(), Aplicacion.Clase.PAGO, m.importe(), dia(m.fecha()) + ": " + cheque + " " + pesos(m.importe())));
		f.aclaraciones.add("el cheque no dice a quién se pagó: se asignó porque el importe coincide exacto; confirmar (R11)");
		pagos.add(pago(m, f.nombre(), f.etiqueta(), "🟡 El cheque no dice a quién", "asignado por importe exacto (R11)"));
		revisar.add(new ItemRevision(ItemRevision.BANCO, f.nombre(),
				"El " + cheque + " del " + dia(m.fecha()) + " por " + pesos(m.importe()) + " no dice a quién se pagó",
				"Coincide exacto con la " + f.etiquetaCorta() + ": confirmar con la chequera"));
	}

	/** Regla R24: los pagos en dólares se comparan en dólares. */
	private void conciliarEnDolares(MovimientoBanco m, Proveedor proveedor) {
		List<Deuda> candidatas = abiertasDe(proveedor).stream()
				.filter(d -> d.importeEnDolares.filter(u -> u.compareTo(m.importe()) == 0).isPresent()).toList();
		if (candidatas.size() != 1) {
			sinFactura(m, proveedor, "Pago de USD " + Formato.numero(m.importe()) + " que no coincide con una única factura en dólares (R24)",
					"Indicar qué factura se pagó");
			return;
		}
		Deuda f = candidatas.getFirst();
		f.aplicaciones.add(new Aplicacion(m.fecha(), Aplicacion.Clase.PAGO, f.saldo(),
				dia(m.fecha()) + ": USD " + Formato.numero(m.importe()) + " desde la caja de ahorro en dólares (R24)"));
		pagos.add(pago(m, proveedor.razonSocial(), f.etiqueta(), "✅ Coincide", "pago en dólares (R24)"));
	}

	/** Reglas R05, R08 y R10: aplica un pago a una o varias facturas (y NC) que suman su importe. */
	private void aplicar(MovimientoBanco m, Proveedor proveedor, List<Deuda> combinacion) {
		List<Deuda> facturas = combinacion.stream().filter(d -> !d.esNotaDeCredito()).toList();
		for (Deuda nc : combinacion.stream().filter(Deuda::esNotaDeCredito).toList()) {
			aplicarNotaDeCredito(nc, facturas.getFirst(), m.fecha());
		}
		BigDecimal suma = facturas.stream().map(Deuda::saldo).reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal diferencia = m.importe().subtract(suma);
		String varias = facturas.size() > 1 ? " (un solo pago de " + pesos(m.importe()) + " para " + facturas.size() + " facturas, R08)" : "";
		for (int i = 0; i < facturas.size(); i++) {
			Deuda f = facturas.get(i);
			BigDecimal monto = f.saldo();
			if (i == facturas.size() - 1) {
				monto = monto.add(diferencia);
				if (diferencia.signum() != 0) {
					f.aclaraciones.add("redondeo: se pagó " + pesos(diferencia.abs()) + (diferencia.signum() < 0 ? " de menos" : " de más") + " (R10)");
				}
			}
			f.aplicaciones.add(new Aplicacion(m.fecha(), Aplicacion.Clase.PAGO, monto, dia(m.fecha()) + ": " + pesos(monto) + varias));
		}
		String estado = diferencia.signum() != 0 ? "🟡 Redondeo de " + pesos(diferencia.abs()) : "✅ Coincide";
		pagos.add(pago(m, proveedor.razonSocial(), etiquetas(combinacion), estado,
				combinacion.size() > 1 ? "cancela " + combinacion.size() + " comprobantes (R08)"
						: diferencia.signum() != 0 ? "diferencia menor a la tolerancia: se toma como redondeo (R10)" : "importe exacto (R05)"));
	}

	/** Reglas R09 y R10: el pago no llega al total de la factura. */
	private void aplicarParcial(MovimientoBanco m, Proveedor proveedor, Deuda f) {
		BigDecimal falta = f.saldo().subtract(m.importe());
		f.aplicaciones.add(new Aplicacion(m.fecha(), Aplicacion.Clase.PAGO, m.importe(), dia(m.fecha()) + ": " + pesos(m.importe())));
		if (falta.compareTo(f.importe.multiply(DIFERENCIA_CHICA)) < 0) {
			f.problemas.add("se pagó " + pesos(falta) + " menos que la factura (R10)");
			pagos.add(pago(m, proveedor.razonSocial(), f.etiqueta(), "🔴 Diferencia de " + pesos(falta), "se pagó de menos (R10)"));
			revisar.add(new ItemRevision(ItemRevision.BANCO, proveedor.razonSocial(),
					"La " + f.etiquetaCorta() + " es de " + pesos(f.importe) + " y el " + dia(m.fecha()) + " se pagaron " + pesos(m.importe())
							+ ": faltan " + pesos(falta),
					"¿Descuento acordado o error? Si es un descuento, pedir la nota de crédito"));
		}
		else {
			pagos.add(pago(m, proveedor.razonSocial(), f.etiqueta(), "🟠 Pago parcial", "queda saldo (R09)"));
		}
	}

	/** Regla R04: lo pagado es neto + IVA, distinto del total que registró el libro. */
	private void aplicarConTotalMalTipeado(MovimientoBanco m, Proveedor proveedor, Deuda f) {
		f.aplicaciones.add(new Aplicacion(m.fecha(), Aplicacion.Clase.PAGO, m.importe(), dia(m.fecha()) + ": " + pesos(m.importe())));
		boolean segunComprobante = f.totalSegunComprobante.filter(t -> cerca(t, m.importe())).isPresent();
		String fuente = segunComprobante ? "el total del comprobante" : "neto + IVA";
		f.problemas.add("se pagó " + fuente + " (" + pesos(m.importe()) + "); el libro registró " + pesos(f.importe) + " (R04)");
		pagos.add(pago(m, proveedor.razonSocial(), f.etiqueta(), "🟡 El libro tiene mal el total", "coincide con " + fuente + " (R04)"));
		if (!segunComprobante) {
			// Si hay comprobante, la diferencia ya la informa conciliar-compras: no se repite.
			revisar.add(new ItemRevision(ItemRevision.LIBRO_VS_COMPROBANTE, proveedor.razonSocial(),
					"El libro registra la " + f.etiquetaCorta() + " por " + pesos(f.importe) + ", pero " + fuente + " es " + pesos(m.importe())
							+ ", que es lo que se pagó el " + dia(m.fecha()),
					"Corregir el total del libro a " + pesos(m.importe())));
		}
	}

	/** Regla R13. */
	private void duplicado(MovimientoBanco m, Proveedor proveedor, Deuda f) {
		f.problemas.add("probable pago duplicado: se volvió a pagar " + pesos(m.importe()) + " el " + dia(m.fecha()) + " (R13)");
		pagosSueltos.add(new PagoSuelto(proveedor, m.fecha(), m.importe()));
		pagos.add(pago(m, proveedor.razonSocial(), f.etiqueta(), "🔴 Probable pago duplicado", "la factura ya estaba pagada (R13)"));
		revisar.add(new ItemRevision(ItemRevision.BANCO, proveedor.razonSocial(),
				"El " + dia(m.fecha()) + " se pagaron " + pesos(m.importe()) + " por la " + f.etiquetaCorta() + ", que ya estaba pagada",
				"Pedir al proveedor la devolución, o dejarlo a cuenta de la próxima factura"));
	}

	/** Regla R25: débito a proveedor que no se pudo asignar a ninguna factura. */
	private void sinFactura(MovimientoBanco m, Proveedor proveedor, String quePasa, String sugerencia) {
		String nombre = proveedor == null ? "" : proveedor.razonSocial();
		if (proveedor != null) {
			pagosSueltos.add(new PagoSuelto(proveedor, m.fecha(), m.importe()));
		}
		pagos.add(pago(m, nombre, "", "🔴 Pago sin factura", quePasa));
		revisar.add(new ItemRevision(ItemRevision.BANCO, proveedor == null ? "Sin identificar" : nombre,
				dia(m.fecha()) + " \"" + m.concepto() + "\" por " + pesos(m.importe()) + ". " + quePasa, sugerencia));
	}

	// ---------------------------------------------------------------- combinaciones

	/** Todas las combinaciones de comprobantes abiertos (al menos una factura) cuyo saldo suma el importe (± tolerancia). */
	private List<List<Deuda>> combinaciones(List<Deuda> abiertas, BigDecimal importe) {
		List<Deuda> items = abiertas.size() > MAXIMO_PARA_COMBINAR ? abiertas.subList(0, MAXIMO_PARA_COMBINAR) : abiertas;
		List<List<Deuda>> resultado = new ArrayList<>();
		for (int mascara = 1; mascara < (1 << items.size()); mascara++) {
			List<Deuda> combinacion = new ArrayList<>();
			BigDecimal suma = BigDecimal.ZERO;
			for (int i = 0; i < items.size(); i++) {
				if ((mascara & (1 << i)) != 0) {
					combinacion.add(items.get(i));
					suma = suma.add(items.get(i).saldo());
				}
			}
			if (combinacion.stream().anyMatch(d -> !d.esNotaDeCredito()) && cerca(suma, importe)) {
				resultado.add(combinacion);
			}
		}
		return resultado;
	}

	/** Si hay una sola combinación con la menor cantidad de comprobantes, es esa; si no, es ambiguo (R08, R99). */
	private static Optional<List<Deuda>> elegir(List<List<Deuda>> combinaciones) {
		int menor = combinaciones.stream().mapToInt(List::size).min().orElse(0);
		List<List<Deuda>> mejores = combinaciones.stream().filter(c -> c.size() == menor).toList();
		return mejores.size() == 1 ? Optional.of(mejores.getFirst()) : Optional.empty();
	}

	private boolean cerca(BigDecimal a, BigDecimal b) {
		return a.subtract(b).abs().compareTo(tolerancia) < 0;
	}

	private static String etiquetas(List<Deuda> deudas) {
		return deudas.stream().map(Deuda::etiqueta).collect(Collectors.joining(", "));
	}

	private static PagoConciliado pago(MovimientoBanco m, String proveedor,
			String paga, String estado, String detalle) {
		return new PagoConciliado(m, proveedor, paga, estado, detalle);
	}

	// ---------------------------------------------------------------- resultados

	private List<FacturaPagos> facturas() {
		activas().stream().filter(d -> estado(d) == EstadoPago.NC_SIN_APLICAR).forEach(nc -> revisar.add(new ItemRevision(ItemRevision.BANCO, nc.nombre(),
				"La " + nc.etiquetaCorta() + " por " + pesos(nc.saldo().abs()) + " no se descontó de ningún pago: es saldo a favor de " + empresa + " (el proveedor se lo debe)",
				"Descontarla del próximo pago o pedir la devolución")));
		return deudas.stream().map(d -> {
			EstadoPago estado = estado(d);
			BigDecimal alCierre = d.esDuplicado ? Montos.cero() : d.saldoHasta(cierre);
			BigDecimal alSiguiente = d.esDuplicado ? Montos.cero() : d.saldo();
			return new FacturaPagos(d.origen, d.fila, d.fecha, d.tipo, d.numero,
					d.proveedor.map(p -> p.cuit().toString()).orElse(""), d.nombre(), d.importe,
					alCierre, alSiguiente, estado, detalle(d, estado));
		}).toList();
	}

	private EstadoPago estado(Deuda d) {
		boolean saldada = d.saldo().abs().compareTo(tolerancia) < 0;
		if (d.esNotaDeCredito()) {
			return saldada ? EstadoPago.NC_APLICADA : EstadoPago.NC_SIN_APLICAR;
		}
		if (d.esDuplicado || !d.problemas.isEmpty()) {
			return EstadoPago.REVISAR;
		}
		if (d.saldoHasta(cierre).abs().compareTo(tolerancia) < 0) {
			return d.aclaraciones.isEmpty() ? EstadoPago.PAGADA : EstadoPago.PAGADA_CON_ACLARACION;
		}
		if (saldada) {
			return EstadoPago.PAGADA_DESPUES_DEL_CIERRE;
		}
		return d.aplicaciones.isEmpty() ? EstadoPago.SIN_PAGAR : EstadoPago.PAGADA_EN_PARTE;
	}

	private String detalle(Deuda d, EstadoPago estado) {
		List<String> partes = new ArrayList<>();
		if (!d.esDuplicado) {
			d.aplicaciones.stream().map(Aplicacion::descripcion).forEach(partes::add);
		}
		boolean conRetenciones = d.aplicaciones.stream().anyMatch(a -> a.clase() == Aplicacion.Clase.RETENCION);
		switch (estado) {
			case PAGADA, PAGADA_CON_ACLARACION, PAGADA_DESPUES_DEL_CIERRE -> {
				if (conRetenciones) {
					partes.add("pagos + retenciones = total (R05)");
				}
				if (estado == EstadoPago.PAGADA_DESPUES_DEL_CIERRE) {
					partes.add("al " + dia(cierre) + " estaba impaga (R14)");
				}
			}
			case PAGADA_EN_PARTE -> partes.add("queda saldo " + pesos(d.saldo()) + " (R09)");
			case SIN_PAGAR -> partes.add("sin pagos en el banco");
			default -> {
			}
		}
		partes.addAll(d.aclaraciones);
		partes.addAll(d.problemas);
		return String.join("; ", partes);
	}

	private List<CuentaCorriente> cuentas() {
		List<CuentaCorriente> cuentas = new ArrayList<>();
		for (Proveedor p : padron.todos().stream().sorted(Comparator.comparing(Proveedor::razonSocial)).toList()) {
			List<Deuda> suyas = activas().stream().filter(d -> d.esDe(p) && d.origen != Origen.MES_SIGUIENTE).toList();
			List<PagoSuelto> sueltos = pagosSueltos.stream().filter(s -> s.proveedor().cuit().equals(p.cuit())).toList();
			if (suyas.isEmpty() && sueltos.isEmpty()) {
				continue;
			}
			Predicate<LocalDate> hastaCierre = f -> !f.isAfter(cierre);
			BigDecimal anterior = sumar(suyas.stream().filter(d -> d.origen == Origen.MES_ANTERIOR).map(d -> d.importe).toList());
			BigDecimal facturado = sumar(suyas.stream().filter(d -> d.origen != Origen.MES_ANTERIOR).map(d -> d.importe).toList());
			BigDecimal pagado = sumar(aplicaciones(suyas, Aplicacion.Clase.PAGO, hastaCierre))
					.add(sumar(sueltos.stream().filter(s -> hastaCierre.test(s.fecha())).map(PagoSuelto::importe).toList()));
			BigDecimal retenciones = sumar(aplicaciones(suyas, Aplicacion.Clase.RETENCION, hastaCierre));
			BigDecimal alCierre = anterior.add(facturado).subtract(pagado).subtract(retenciones);
			BigDecimal pagadoDespues = sumar(aplicaciones(suyas, Aplicacion.Clase.PAGO, hastaCierre.negate()))
					.add(sumar(aplicaciones(suyas, Aplicacion.Clase.RETENCION, hastaCierre.negate())))
					.add(sumar(sueltos.stream().filter(s -> !hastaCierre.test(s.fecha())).map(PagoSuelto::importe).toList()));
			cuentas.add(new CuentaCorriente(p.cuit().toString(), p.razonSocial(), anterior, facturado, pagado, retenciones,
					alCierre, pagadoDespues, alCierre.subtract(pagadoDespues)));
		}
		return cuentas;
	}

	private static List<BigDecimal> aplicaciones(List<Deuda> deudas, Aplicacion.Clase clase, Predicate<LocalDate> cuando) {
		return deudas.stream().flatMap(d -> d.aplicaciones.stream())
				.filter(a -> a.clase() == clase && cuando.test(a.fecha())).map(Aplicacion::importe).toList();
	}

	private static BigDecimal sumar(List<BigDecimal> importes) {
		return importes.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
	}
}
