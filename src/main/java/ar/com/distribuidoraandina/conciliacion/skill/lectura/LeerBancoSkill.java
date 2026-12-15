package ar.com.distribuidoraandina.conciliacion.skill.lectura;

import static ar.com.distribuidoraandina.conciliacion.lectura.CeldasExcel.columnas;
import static ar.com.distribuidoraandina.conciliacion.lectura.CeldasExcel.filaDeEncabezado;
import static ar.com.distribuidoraandina.conciliacion.lectura.CeldasExcel.texto;
import static ar.com.distribuidoraandina.conciliacion.lectura.CeldasExcel.textoCrudo;
import static ar.com.distribuidoraandina.conciliacion.lectura.CeldasExcel.valor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.lectura.Fechas;
import ar.com.distribuidoraandina.conciliacion.lectura.Montos;
import ar.com.distribuidoraandina.conciliacion.modelo.Cuit;
import ar.com.distribuidoraandina.conciliacion.modelo.ExtractoBancario;
import ar.com.distribuidoraandina.conciliacion.modelo.MovimientoBanco;
import ar.com.distribuidoraandina.conciliacion.modelo.MovimientoBanco.Cuenta;
import ar.com.distribuidoraandina.conciliacion.modelo.MovimientoBanco.Identificacion;
import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.TipoMovimiento;
import ar.com.distribuidoraandina.conciliacion.skill.Skill;

/**
 * Skill leer-banco: lee el extracto bancario (cuenta en pesos y caja de ahorro en dólares),
 * arregla sus problemas de formato y clasifica cada movimiento.
 * Contrato en skills/leer-banco/SKILL.md.
 */
@Component
public class LeerBancoSkill implements Skill<Path, ExtractoBancario> {

	private static final Logger log = LoggerFactory.getLogger(LeerBancoSkill.class);

	// Formatos de débito a proveedores (docs/03-DATOS.md § 3)
	private static final Pattern TRANSFERENCIA_ENVIADA = Pattern.compile("^TRANSF\\. ENVIADA A (.+)$");
	private static final Pattern TRANSFERENCIA_INMEDIATA = Pattern.compile("^TRF INMEDIATA CUIT (\\d{11})");
	private static final Pattern DEBITO_TRANSFERENCIA = Pattern.compile("^DEB\\. TRANSF (.+?) (OP-\\d+)$");
	private static final Pattern PAGO_PROVEEDORES = Pattern.compile("^PAGO PROVEEDORES (\\S+)");
	private static final Pattern CHEQUE = Pattern.compile("^CHEQUE CLEARING N° ?(\\d+)");
	private static final Pattern TRANSFERENCIA_USD = Pattern.compile("^TRANSF\\. EXTERIOR/LOCAL USD (.+)$");
	private static final Pattern DEVOLUCION = Pattern.compile("^DEVOLUCION TRANSF\\. RECHAZADA.*OP (\\d+)");
	private static final Pattern REFERENCIA_FACTURA = Pattern.compile("^F[A-Z]? ?(\\d+-\\d+)$");
	private static final Pattern REFERENCIA_ORDEN = Pattern.compile("^(OP-\\d+)$");

	private final YearMonth periodo;

	public LeerBancoSkill(ConciliacionProperties propiedades) {
		this.periodo = propiedades.periodo();
	}

	@Override
	public String nombre() {
		return "leer-banco";
	}

	@Override
	public ExtractoBancario ejecutar(Path archivo) {
		try (Workbook libro = WorkbookFactory.create(archivo.toFile(), null, true)) {
			List<MovimientoBanco> movimientos = new ArrayList<>();
			List<String> controles = new ArrayList<>();
			List<String> problemas = new ArrayList<>();
			for (Sheet hoja : libro) {
				if (hoja.getSheetName().toUpperCase().contains("USD")) {
					leerCuentaEnDolares(hoja, movimientos, controles, problemas);
				}
				else {
					leerCuentaEnPesos(hoja, movimientos, controles, problemas);
				}
			}
			long pagos = movimientos.stream().filter(m -> m.tipo() == TipoMovimiento.PAGO_A_PROVEEDOR).count();
			log.info("leer-banco: {} movimientos, {} posibles pagos a proveedores, {} problemas", movimientos.size(), pagos, problemas.size());
			controles.forEach(c -> log.info("leer-banco: {}", c));
			return new ExtractoBancario(movimientos, controles, problemas);
		}
		catch (IOException e) {
			throw new UncheckedIOException("No se pudo leer el extracto bancario " + archivo, e);
		}
	}

	private void leerCuentaEnPesos(Sheet hoja, List<MovimientoBanco> movimientos, List<String> controles, List<String> problemas) {
		int encabezado = filaDeEncabezado(hoja, "Fecha");
		Map<String, Integer> col = columnas(hoja.getRow(encabezado));
		int colConcepto = col.get("concepto");
		BigDecimal saldoInicial = null;
		BigDecimal saldoFinal = null;
		BigDecimal neto = Montos.cero();
		// El concepto de un movimiento puede seguir en la fila de abajo: se arma completo antes de clasificar.
		List<FilaPendiente> pendientes = new ArrayList<>();
		for (int i = encabezado + 1; i <= hoja.getLastRowNum(); i++) {
			Row fila = hoja.getRow(i);
			String concepto = textoCrudo(fila, colConcepto);
			Object fecha = valor(fila, col.get("fecha"));
			Object saldo = valor(fila, col.get("saldo"));
			if ("Fecha".equalsIgnoreCase(texto(fila, 0))) {
				continue; // encabezado repetido por cambio de página
			}
			if (concepto != null && concepto.trim().toUpperCase().startsWith("SALDO")) {
				if (saldoInicial == null) {
					saldoInicial = Montos.desde(saldo); // "SALDO ANTERIOR"
				}
				continue; // "SALDO TRANSPORTADO": no es un movimiento
			}
			boolean tieneImporte = valor(fila, col.get("débito")) != null || valor(fila, col.get("crédito")) != null;
			if (fecha == null && !tieneImporte) {
				if (concepto != null && !pendientes.isEmpty()) {
					pendientes.getLast().concepto().append(concepto); // fila partida
				}
				continue;
			}
			pendientes.add(new FilaPendiente(i, fila, new StringBuilder(concepto == null ? "" : concepto)));
			if (saldo != null) {
				saldoFinal = Montos.desde(saldo);
			}
		}
		for (FilaPendiente pendiente : pendientes) {
			int i = pendiente.indice();
			Row fila = pendiente.fila();
			String concepto = pendiente.concepto().toString().trim();
			try {
				BigDecimal debito = Montos.desde(valor(fila, col.get("débito")));
				BigDecimal credito = Montos.desde(valor(fila, col.get("crédito")));
				boolean esDebito = debito.signum() != 0;
				BigDecimal importe = esDebito ? debito : credito;
				neto = neto.add(credito).subtract(debito);
				Optional<String> referencia = Optional.ofNullable(texto(fila, col.get("referencia")));
				Object operacion = valor(fila, col.get("nro. operación"));
				movimientos.add(new MovimientoBanco(Cuenta.PESOS, i + 1,
						Fechas.desde(valor(fila, col.get("fecha")), periodo).fecha(),
						concepto, referencia,
						Optional.ofNullable(operacion).map(o -> new BigDecimal(o.toString()).longValue()),
						esDebito, importe,
						clasificar(concepto, esDebito),
						identificar(concepto, referencia)));
			}
			catch (RuntimeException e) {
				problemas.add("Cuenta en pesos, fila " + (i + 1) + ": " + e.getMessage());
			}
		}
		controles.add(controlDeSaldo("Cuenta en pesos", saldoInicial, neto, saldoFinal));
	}

	private void leerCuentaEnDolares(Sheet hoja, List<MovimientoBanco> movimientos, List<String> controles, List<String> problemas) {
		int encabezado = filaDeEncabezado(hoja, "Fecha");
		Map<String, Integer> col = columnas(hoja.getRow(encabezado));
		BigDecimal saldoInicial = null;
		BigDecimal saldoFinal = null;
		BigDecimal neto = Montos.cero();
		for (int i = encabezado + 1; i <= hoja.getLastRowNum(); i++) {
			Row fila = hoja.getRow(i);
			String descripcion = texto(fila, col.get("descripción"));
			if (descripcion == null) {
				continue;
			}
			Object saldo = valor(fila, col.get("saldo"));
			if (descripcion.toUpperCase().startsWith("SALDO")) {
				saldoInicial = Montos.desde(saldo);
				continue;
			}
			try {
				BigDecimal importe = Montos.desde(valor(fila, col.get("importe")));
				neto = neto.add(importe);
				saldoFinal = Montos.desde(saldo);
				boolean esDebito = importe.signum() < 0;
				movimientos.add(new MovimientoBanco(Cuenta.DOLARES, i + 1,
						Fechas.desde(valor(fila, col.get("fecha")), periodo).fecha(),
						descripcion, Optional.empty(), Optional.empty(),
						esDebito, importe.abs(),
						clasificar(descripcion, esDebito),
						identificar(descripcion, Optional.empty())));
			}
			catch (RuntimeException e) {
				problemas.add("Caja de ahorro en dólares, fila " + (i + 1) + ": " + e.getMessage());
			}
		}
		controles.add(controlDeSaldo("Caja de ahorro en dólares", saldoInicial, neto, saldoFinal));
	}

	/** Regla R26: solo los pagos a proveedores siguen a la conciliación; el resto se clasifica para el log. */
	static TipoMovimiento clasificar(String concepto, boolean esDebito) {
		String c = concepto.toUpperCase();
		// Los impuestos se reconocen por el concepto, no por la columna: el extracto trae un
		// "IMP. LEY 25413 S/DEBITOS" de $0 en la columna Crédito (fila 228).
		if (c.startsWith("IMP. LEY") || c.startsWith("IVA ") || c.startsWith("PERCEPCION") || c.startsWith("AFIP")) {
			return TipoMovimiento.IMPUESTO;
		}
		if (!esDebito) {
			return DEVOLUCION.matcher(c).find() ? TipoMovimiento.DEVOLUCION_DE_TRANSFERENCIA
					: c.startsWith("PLAZO FIJO") ? TipoMovimiento.PLAZO_FIJO : TipoMovimiento.COBRO;
		}
		if (c.startsWith("COMISION")) {
			return TipoMovimiento.COMISION;
		}
		if (c.startsWith("PAGO HABERES")) {
			return TipoMovimiento.SUELDOS;
		}
		if (c.startsWith("PLAZO FIJO")) {
			return TipoMovimiento.PLAZO_FIJO;
		}
		if (c.startsWith("DEB. AUT")) {
			return TipoMovimiento.SERVICIO;
		}
		if (Stream.of(TRANSFERENCIA_ENVIADA, TRANSFERENCIA_INMEDIATA, DEBITO_TRANSFERENCIA, PAGO_PROVEEDORES, CHEQUE, TRANSFERENCIA_USD)
				.anyMatch(p -> p.matcher(c).find())) {
			return TipoMovimiento.PAGO_A_PROVEEDOR;
		}
		return TipoMovimiento.OTRO;
	}

	/** Regla R03: extrae del concepto y la referencia los datos que identifican al proveedor y la factura. */
	static Identificacion identificar(String concepto, Optional<String> referencia) {
		Optional<Cuit> cuit = grupo(TRANSFERENCIA_INMEDIATA, concepto).flatMap(Cuit::desde);
		Optional<String> alias = grupo(PAGO_PROVEEDORES, concepto);
		Optional<String> nombre = grupo(TRANSFERENCIA_ENVIADA, concepto)
				.or(() -> grupo(DEBITO_TRANSFERENCIA, concepto))
				.or(() -> grupo(TRANSFERENCIA_USD, concepto))
				.map(String::trim);
		Optional<String> cheque = grupo(CHEQUE, concepto);
		Optional<Long> devuelta = grupo(DEVOLUCION, concepto).map(Long::parseLong);
		Optional<String> orden = referencia.flatMap(r -> grupo(REFERENCIA_ORDEN, r));
		if (orden.isEmpty()) {
			Matcher m = DEBITO_TRANSFERENCIA.matcher(concepto);
			orden = m.find() ? Optional.of(m.group(2)) : Optional.empty();
		}
		Optional<NumeroComprobante> factura = referencia.flatMap(r -> grupo(REFERENCIA_FACTURA, r)).map(NumeroComprobante::desde);
		return new Identificacion(cuit, alias, nombre, cheque, factura, orden, devuelta);
	}

	private static Optional<String> grupo(Pattern patron, String texto) {
		Matcher m = patron.matcher(texto.trim());
		return m.find() ? Optional.of(m.group(1)) : Optional.empty();
	}

	/** Un movimiento cuyo concepto todavía puede continuar en las filas siguientes. */
	private record FilaPendiente(int indice, Row fila, StringBuilder concepto) {
	}

	private static String controlDeSaldo(String cuenta, BigDecimal inicial, BigDecimal neto, BigDecimal informado) {
		if (inicial == null || informado == null) {
			return cuenta + ": no se pudo controlar el saldo (falta saldo inicial o final)";
		}
		BigDecimal calculado = inicial.add(neto);
		return calculado.compareTo(informado) == 0
				? cuenta + ": control de saldo OK (" + informado.toPlainString() + ")"
				: cuenta + ": ¡el saldo no cierra! calculado " + calculado.toPlainString() + ", informado " + informado.toPlainString();
	}
}
