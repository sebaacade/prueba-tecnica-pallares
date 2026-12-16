package ar.com.distribuidoraandina.conciliacion.skill.conciliacion;

import static ar.com.distribuidoraandina.conciliacion.conciliacion.Formato.dia;
import static ar.com.distribuidoraandina.conciliacion.conciliacion.Formato.pesos;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ar.com.distribuidoraandina.conciliacion.conciliacion.Formato;
import ar.com.distribuidoraandina.conciliacion.conciliacion.Padron;
import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.ComprobanteSinRegistro;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes.ArchivoSinLeer;
import ar.com.distribuidoraandina.conciliacion.modelo.Cotizacion;
import ar.com.distribuidoraandina.conciliacion.modelo.Cuit;
import ar.com.distribuidoraandina.conciliacion.modelo.EstadoComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaLibro;
import ar.com.distribuidoraandina.conciliacion.modelo.ItemRevision;
import ar.com.distribuidoraandina.conciliacion.modelo.LibroCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.Proveedor;
import ar.com.distribuidoraandina.conciliacion.modelo.ResultadoCompras;
import ar.com.distribuidoraandina.conciliacion.skill.Skill;

/**
 * Skill conciliar-compras: responde la pregunta 1 (¿el libro coincide con los comprobantes?), en las dos
 * direcciones (R01): libro → comprobante y comprobante → libro.
 * Contrato en skills/conciliar-compras/SKILL.md; reglas R02, R04, R16 a R22.
 */
@Component
public class ConciliarComprasSkill implements Skill<ConciliarComprasSkill.Entrada, ResultadoCompras> {

	/** Diferencia que se considera la misma cifra (redondeo al centavo). */
	private static final BigDecimal UN_CENTAVO = new BigDecimal("0.01");

	private static final Logger log = LoggerFactory.getLogger(ConciliarComprasSkill.class);
	private static final Locale ES = Locale.forLanguageTag("es-AR");

	public record Entrada(LibroCompras libro, Comprobantes comprobantes) {
	}

	private final ConciliacionProperties propiedades;

	public ConciliarComprasSkill(ConciliacionProperties propiedades) {
		this.propiedades = propiedades;
	}

	@Override
	public String nombre() {
		return "conciliar-compras";
	}

	@Override
	public ResultadoCompras ejecutar(Entrada entrada) {
		return new Conciliacion(entrada).resolver();
	}

	/** Estado de una conciliación (una por ejecución, para que la skill no guarde estado). */
	private final class Conciliacion {

		private final LibroCompras libro;
		private final Comprobantes comprobantes;
		private final Padron padron;
		private final Cuit empresa = Cuit.desde(propiedades.cuitEmpresa()).orElseThrow();
		private final YearMonth periodo = propiedades.periodo();
		private final BigDecimal tolerancia = propiedades.tolerancia();
		private final Set<Comprobante> usados = new HashSet<>();
		private final List<ItemRevision> revisar = new ArrayList<>();

		Conciliacion(Entrada entrada) {
			this.libro = entrada.libro();
			this.comprobantes = entrada.comprobantes();
			this.padron = new Padron(libro.proveedores());
		}

		ResultadoCompras resolver() {
			List<FacturaCompras> facturas = new ArrayList<>();
			List<FacturaLibro> vistas = new ArrayList<>();
			for (FacturaLibro f : libro.facturas()) {
				facturas.add(conciliar(f, vistas));
				vistas.add(f);
			}
			List<ComprobanteSinRegistro> sinRegistro = new ArrayList<>();
			List<FacturaLibro> paraPagos = new ArrayList<>();
			for (Comprobante c : comprobantes.leidos()) {
				if (!usados.contains(c)) {
					sinRegistro.add(clasificarSinRegistro(c, paraPagos));
				}
			}
			log.info("conciliar-compras: {} registros, {} coinciden, {} no coinciden, {} sin comprobante, {} comprobantes sin registro",
					facturas.size(),
					facturas.stream().filter(f -> f.estado() == EstadoComprobante.COINCIDE).count(),
					facturas.stream().filter(f -> f.estado() == EstadoComprobante.NO_COINCIDE).count(),
					facturas.stream().filter(f -> f.estado() == EstadoComprobante.FALTA_COMPROBANTE).count(),
					sinRegistro.size());
			return new ResultadoCompras(facturas, sinRegistro, paraPagos, revisar);
		}

		private FacturaCompras conciliar(FacturaLibro f, List<FacturaLibro> anteriores) {
			Optional<Proveedor> proveedor = padron.deFactura(f.cuit(), f.proveedor());
			String nombre = proveedor.map(Proveedor::razonSocial).orElse(f.proveedor());
			// Regla R19
			Optional<FacturaLibro> original = anteriores.stream()
					.filter(o -> o.numero().equals(f.numero()) && o.tipo().equals(f.tipo())
							&& padron.deFactura(o.cuit(), o.proveedor()).equals(proveedor))
					.findFirst();
			if (original.isPresent()) {
				return new FacturaCompras(f.fila(), EstadoComprobante.NO_COINCIDE,
						"registro duplicado: el mismo comprobante ya está en la fila " + original.get().fila() + " (R19)", "");
			}
			// Regla R02: se busca por CUIT del emisor + número, nunca por el nombre del archivo.
			Optional<Comprobante> comprobante = buscar(f, proveedor, true);
			if (comprobante.isEmpty()) {
				// Segundo intento: mismo emisor y número, otro punto de venta (error de tipeo en el libro).
				comprobante = buscar(f, proveedor, false).filter(c -> !usados.contains(c));
			}
			if (comprobante.isEmpty()) {
				return sinComprobante(f, nombre);
			}
			Comprobante c = comprobante.get();
			comprobantes.leidos().stream().filter(otro -> mismoComprobante(otro, c)).forEach(usados::add);
			return comparar(f, nombre, c);
		}

		private Optional<Comprobante> buscar(FacturaLibro f, Optional<Proveedor> proveedor, boolean conPuntoDeVenta) {
			return comprobantes.leidos().stream()
					.filter(c -> c.esComprobanteFiscal() && c.numero().numero() == f.numero().numero()
							&& (!conPuntoDeVenta || c.numero().puntoDeVenta() == f.numero().puntoDeVenta())
							&& (proveedor.map(p -> p.cuit().equals(c.emisor())).orElse(false) || f.cuit().map(c.emisor()::equals).orElse(false)))
					.min(Comparator.comparing(Comprobante::archivo));
		}

		/** Regla R20. */
		private FacturaCompras sinComprobante(FacturaLibro f, String nombre) {
			String numero = f.numero().toString().replaceFirst("^0", "");
			Optional<ArchivoSinLeer> danado = comprobantes.sinLeer().stream()
					.filter(s -> s.motivo() == ArchivoSinLeer.Motivo.DANADO && s.archivo().contains(numero)).findFirst();
			String etiqueta = f.tipo() + " " + f.numero() + " (" + pesos(f.total()) + ")";
			if (danado.isPresent()) {
				// El archivo existe pero está roto: no tiene sentido buscarlo entre los escaneados.
				revisar.add(new ItemRevision(ItemRevision.LIBRO_VS_COMPROBANTE, nombre,
						"El comprobante de la " + etiqueta + " es el archivo \"" + danado.get().archivo() + "\", que está dañado y no se puede leer",
						"Pedirle al proveedor una copia del comprobante"));
				return new FacturaCompras(f.fila(), EstadoComprobante.FALTA_COMPROBANTE,
						"el archivo \"" + danado.get().archivo() + "\" está dañado y no se puede leer (R20)", "");
			}
			long escaneados = comprobantes.sinLeer().stream().filter(s -> s.motivo() == ArchivoSinLeer.Motivo.ESCANEADO).count();
			String detalle = "no se encontró el comprobante (R20)" + (escaneados > 0
					? "; puede ser uno de los " + escaneados + " comprobantes escaneados que no se leyeron (D11)" : "");
			revisar.add(new ItemRevision(ItemRevision.LIBRO_VS_COMPROBANTE, nombre,
					"No se encontró el comprobante de la " + etiqueta,
					escaneados > 0 ? "Buscarlo entre los escaneados o pedirlo al proveedor" : "Pedir el comprobante al proveedor"));
			return new FacturaCompras(f.fila(), EstadoComprobante.FALTA_COMPROBANTE, detalle, "");
		}

		/** Regla R04: el libro y el comprobante dicen lo mismo, campo por campo. */
		private FacturaCompras comparar(FacturaLibro f, String nombre, Comprobante c) {
			List<String> diferencias = new ArrayList<>();
			List<String> aclaraciones = new ArrayList<>();
			// Regla R17
			if (f.cuit().isEmpty()) {
				diferencias.add("el libro no tiene CUIT; el comprobante dice " + c.emisor() + " (R17)");
			}
			else if (!f.cuit().get().equals(c.emisor())) {
				diferencias.add("CUIT: el libro dice " + f.cuit().get() + " y el comprobante " + c.emisor() + " (R17)");
			}
			if (f.numero().puntoDeVenta() != c.numero().puntoDeVenta()) {
				diferencias.add("punto de venta: el libro dice " + f.numero() + " y el comprobante " + c.numero() + " (R02)");
			}
			if (!f.tipo().equals(c.tipo().orElseThrow())) {
				diferencias.add("tipo: el libro dice " + f.tipo() + " y el comprobante " + c.tipo().get());
			}
			if (!f.fecha().equals(c.fecha())) {
				diferencias.add("fecha: el libro dice " + dia(f.fecha()) + " y el comprobante " + dia(c.fecha()));
			}
			// Regla R22
			if (!YearMonth.from(c.fecha()).equals(periodo)) {
				aclaraciones.add("el comprobante es de " + mes(YearMonth.from(c.fecha())) + ", no de " + mes(periodo) + " (R22)");
			}
			// Regla R18
			boolean discriminaIva = c.tipo().get().letra() == 'A';
			if (!discriminaIva && f.iva().signum() != 0) {
				diferencias.add("es una Factura " + c.tipo().get().letra() + ", que no discrimina IVA, pero el libro computa "
						+ pesos(f.iva()) + " de IVA como crédito fiscal (R18)");
			}
			if (c.moneda().equals("ARS")) {
				if (discriminaIva) {
					comparar("neto", f.neto().abs(), c.neto(), diferencias, aclaraciones);
					comparar("IVA", f.iva().abs(), c.iva(), diferencias, aclaraciones);
				}
				comparar("percepciones", f.percepciones().abs(), c.otrosTributos(), diferencias, aclaraciones);
				comparar("total", f.total().abs(), c.total(), diferencias, aclaraciones);
			}
			else {
				compararMonedaExtranjera(f, c, diferencias, aclaraciones);
			}
			// La factura del proveedor no suma: no es un error del libro, pero hay que avisar.
			BigDecimal suma = c.neto().add(c.iva()).add(c.otrosTributos());
			if (c.neto().signum() != 0 && suma.subtract(c.total()).abs().compareTo(tolerancia) >= 0) {
				aclaraciones.add("la factura del proveedor no suma: neto + IVA = " + pesos(suma) + ", pero el total impreso es " + pesos(c.total()));
				revisar.add(new ItemRevision(ItemRevision.LIBRO_VS_COMPROBANTE, nombre,
						"La " + c.tipo().get() + " " + c.numero() + " no suma: neto + IVA = " + pesos(suma) + ", total impreso " + pesos(c.total()),
						"Pedir al proveedor que la corrija (nota de crédito por " + pesos(c.total().subtract(suma).abs()) + ")"));
			}
			if (c.leidoPorIa()) {
				aclaraciones.add("el comprobante es un escaneo leído por IA (R23)");
			}
			EstadoComprobante estado = !diferencias.isEmpty() ? EstadoComprobante.NO_COINCIDE
					: aclaraciones.isEmpty() ? EstadoComprobante.COINCIDE : EstadoComprobante.COINCIDE_CON_ACLARACION;
			if (estado == EstadoComprobante.NO_COINCIDE) {
				revisar.add(new ItemRevision(ItemRevision.LIBRO_VS_COMPROBANTE, nombre,
						"La " + f.tipo() + " " + f.numero() + " no coincide con el comprobante: " + String.join("; ", diferencias),
						"Corregir el libro según el comprobante"));
			}
			List<String> partes = new ArrayList<>(diferencias);
			partes.addAll(aclaraciones);
			if (partes.isEmpty()) {
				partes.add("CUIT, tipo, número, fecha, neto, IVA y total coinciden (R04)");
			}
			partes.addAll(c.avisos());
			return new FacturaCompras(f.fila(), estado, String.join("; ", partes), c.archivo());
		}

		private void comparar(String campo, BigDecimal libro, BigDecimal comprobante, List<String> diferencias, List<String> aclaraciones) {
			BigDecimal diferencia = libro.subtract(comprobante).abs();
			if (diferencia.signum() == 0) {
				return;
			}
			if (diferencia.compareTo(tolerancia) < 0) {
				aclaraciones.add(campo + ": diferencia de centavos (" + pesos(diferencia) + ", R10)");
			}
			else {
				diferencias.add(campo + ": el libro dice " + pesos(libro) + " y el comprobante " + pesos(comprobante) + " (R04)");
			}
		}

		/** Regla R16: el tipo de cambio es el BNA vendedor del día (o del día hábil anterior) o el de la factura. */
		private void compararMonedaExtranjera(FacturaLibro f, Comprobante c, List<String> diferencias, List<String> aclaraciones) {
			BigDecimal cambio = f.total().abs().divide(c.total(), 2, RoundingMode.HALF_UP);
			String enMoneda = c.moneda() + " " + Formato.numero(c.total());
			if (c.tipoDeCambio().filter(tc -> cerca(tc, cambio)).isPresent()) {
				aclaraciones.add(enMoneda + " al tipo de cambio que indica la factura (" + pesos(cambio) + ")"
						+ bnaDelDia(c).map(b -> "; el BNA vendedor de ese día era " + pesos(b.vendedor())).orElse("") + " (R16)");
				return;
			}
			Optional<Cotizacion> bna = bnaDelDia(c);
			if (!c.moneda().equals("USD") || bna.isEmpty()) {
				aclaraciones.add(enMoneda + ": no hay cotización del " + c.moneda() + " en los datos; el tipo de cambio usado ("
						+ pesos(cambio) + ") no se puede verificar (R16)");
				return;
			}
			if (cerca(bna.get().vendedor(), cambio)) {
				aclaraciones.add(enMoneda + " al BNA vendedor del " + dia(bna.get().fecha()) + " (" + pesos(cambio) + ")"
						+ (bna.get().fecha().equals(c.fecha()) ? "" : ", el día hábil anterior") + " (R16)");
			}
			else {
				diferencias.add("tipo de cambio: el libro usa " + pesos(cambio) + " y el BNA vendedor del " + dia(bna.get().fecha())
						+ " es " + pesos(bna.get().vendedor()) + " (R16)");
			}
		}

		private Optional<Cotizacion> bnaDelDia(Comprobante c) {
			if (!c.moneda().equals("USD")) {
				return Optional.empty();
			}
			return libro.cotizaciones().stream().filter(q -> !q.fecha().isAfter(c.fecha()))
					.max(Comparator.comparing(Cotizacion::fecha));
		}

		/** Regla R21 (dirección inversa): comprobante sin registro en el libro. */
		private ComprobanteSinRegistro clasificarSinRegistro(Comprobante c, List<FacturaLibro> paraPagos) {
			String nombre = padron.porCuit(c.emisor()).map(Proveedor::razonSocial).orElse(c.razonSocialEmisor());
			String etiqueta = c.tipo().map(t -> t + " " + c.numero()).orElse(c.numero().toString());
			Optional<Comprobante> copia = comprobantes.leidos().stream()
					.filter(o -> o != c && mismoComprobante(o, c) && o.archivo().compareTo(c.archivo()) < 0).findFirst();
			if (copia.isPresent()) {
				return new ComprobanteSinRegistro(c, nombre, EstadoComprobante.NO_SE_REGISTRA,
						"es una copia del archivo \"" + copia.get().archivo() + "\"");
			}
			if (!c.esComprobanteFiscal()) {
				return new ComprobanteSinRegistro(c, nombre, EstadoComprobante.NO_SE_REGISTRA, String.join("; ", c.avisos()));
			}
			if (c.receptor().filter(r -> !r.equals(empresa)).isPresent()) {
				revisar.add(new ItemRevision(ItemRevision.LIBRO_VS_COMPROBANTE, nombre,
						"La " + etiqueta + " por " + pesos(c.total()) + " está a nombre de otra empresa (CUIT " + c.receptor().get() + ")",
						"No registrarla; devolverla al proveedor"));
				return new ComprobanteSinRegistro(c, nombre, EstadoComprobante.NO_SE_REGISTRA,
						"está a nombre de otra empresa (CUIT " + c.receptor().get() + "): no es un comprobante de esta empresa");
			}
			FacturaLibro comoRegistro = comoRegistro(c, nombre);
			if (YearMonth.from(c.fecha()).isAfter(periodo)) {
				paraPagos.add(comoRegistro);
				return new ComprobanteSinRegistro(c, nombre, EstadoComprobante.NO_SE_REGISTRA,
						"es del " + dia(c.fecha()) + ": va en el libro de " + mes(YearMonth.from(c.fecha())) + " (R22)");
			}
			if (c.moneda().equals("ARS")) {
				paraPagos.add(comoRegistro);
			}
			revisar.add(new ItemRevision(ItemRevision.LIBRO_VS_COMPROBANTE, nombre,
					"Llegó la " + etiqueta + " del " + dia(c.fecha()) + " por " + pesos(c.total()) + ", pero no está en el libro",
					"Registrarla en el libro de " + mes(periodo)));
			return new ComprobanteSinRegistro(c, nombre, EstadoComprobante.NO_ESTA_EN_EL_LIBRO,
					"llegó el comprobante pero no se registró en el libro (R21)");
		}

		private FacturaLibro comoRegistro(Comprobante c, String nombre) {
			BigDecimal signo = c.tipo().get().resta() ? BigDecimal.ONE.negate() : BigDecimal.ONE;
			return new FacturaLibro(0, c.fecha(), c.tipo().get(), c.numero(), Optional.of(c.emisor()), nombre,
					c.neto().multiply(signo), BigDecimal.ZERO, c.iva().multiply(signo), c.otrosTributos().multiply(signo),
					c.total().multiply(signo), c.moneda(), null, List.of("no está en el libro: datos tomados del comprobante"));
		}

		private boolean cerca(BigDecimal a, BigDecimal b) {
			return a.subtract(b).abs().compareTo(UN_CENTAVO) <= 0;
		}

		private String mes(YearMonth mes) {
			return mes.getMonth().getDisplayName(TextStyle.FULL, ES);
		}
	}

	private static boolean mismoComprobante(Comprobante a, Comprobante b) {
		return a.emisor().equals(b.emisor()) && a.numero().equals(b.numero()) && a.tipo().equals(b.tipo());
	}
}
