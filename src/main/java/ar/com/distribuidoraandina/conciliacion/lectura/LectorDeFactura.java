package ar.com.distribuidoraandina.conciliacion.lectura;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ar.com.distribuidoraandina.conciliacion.modelo.Comprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.Cuit;
import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.TipoComprobante;

/**
 * Interpreta el texto de un comprobante. Los proveedores usan 3 formatos (docs/03-DATOS.md § 2):
 * <ul>
 * <li><b>AFIP</b>: "Punto de Venta: 00001 Comp. Nro: 00015785", "Importe Total: $ 1.917.992,75";</li>
 * <li><b>simple</b>: "FACTURA A Nº 00001-00012396", "Total: 881059,16" (sin separador de miles);</li>
 * <li><b>moderno</b>: "FACT. (A) N° A-0005-00016795", "TOTAL A PAGAR ARS 9,927,787.48" (formato numérico en inglés).</li>
 * </ul>
 * Lo que no reconoce lo rechaza con una excepción: nunca completa datos a ojo.
 */
public final class LectorDeFactura {

	private static final String NUMERO = "([\\d.,]+)";
	private static final Pattern AFIP_NUMERO = Pattern.compile("Punto de Venta: (\\d+) Comp\\. Nro: (\\d+)");
	private static final Pattern AFIP_TIPO = Pattern.compile("\\b([ABCR]) (FACTURA|NOTA DE CRÉDITO|NOTA DE DÉBITO|REMITO)\\b");
	private static final Pattern AFIP_FECHA = Pattern.compile("Fecha de Emisión: (\\d{2}/\\d{2}/\\d{4})");
	private static final Pattern AFIP_CUIT = Pattern.compile("CUIT: (\\d{2}-\\d{8}-\\d)");
	private static final Pattern AFIP_NETO = Pattern.compile("Importe Neto Gravado: (?:\\$|USD|EUR) " + NUMERO);
	private static final Pattern AFIP_IVA = Pattern.compile("\\bIVA [\\d,]+%: (?:\\$|USD|EUR) " + NUMERO);
	private static final Pattern AFIP_OTROS = Pattern.compile("Importe Otros Tributos: (?:\\$|USD|EUR) " + NUMERO);
	private static final Pattern AFIP_TOTAL = Pattern.compile("Importe Total: (\\$|USD|EUR) " + NUMERO);
	private static final Pattern AFIP_CAMBIO = Pattern.compile("Tipo de cambio: " + NUMERO);
	private static final Pattern AFIP_ASOCIADO = Pattern.compile("Comprobante asociado: (.+)");

	private static final Pattern SIMPLE_NUMERO = Pattern.compile("FACTURA ([ABC]) Nº (\\d+-\\d+)");
	private static final Pattern SIMPLE_FECHA = Pattern.compile("^Fecha (\\d{4}/\\d{2}/\\d{2})", Pattern.MULTILINE);
	private static final Pattern SIMPLE_EMISOR = Pattern.compile("^(.+?) - .*\\R\\s*CUIT (\\d{2}-\\d{8}-\\d)", Pattern.MULTILINE);
	private static final Pattern SIMPLE_RECEPTOR = Pattern.compile("C\\.U\\.I\\.T\\.: (\\d{2}-\\d{8}-\\d)");
	private static final Pattern SIMPLE_NETO = Pattern.compile("^Neto: " + NUMERO, Pattern.MULTILINE);
	private static final Pattern SIMPLE_IVA = Pattern.compile("^IVA [\\d,]+%: " + NUMERO, Pattern.MULTILINE);
	private static final Pattern SIMPLE_TOTAL = Pattern.compile("^Total: " + NUMERO, Pattern.MULTILINE);

	private static final Pattern MODERNO_NUMERO = Pattern.compile("FACT\\. \\(([ABC])\\) N° [ABC]-(\\d+)-(\\d+)");
	private static final Pattern MODERNO_EMISOR = Pattern.compile("\\A\\s*(.+)\\R.*C\\.U\\.I\\.T\\. (\\d{11})");
	private static final Pattern MODERNO_RECEPTOR = Pattern.compile("CUIT (\\d{11}) Fecha: (\\d{2}-[A-Za-z]{3}-\\d{4})");
	private static final Pattern MODERNO_NETO = Pattern.compile("Base imponible (ARS|USD|EUR) " + NUMERO);
	private static final Pattern MODERNO_IVA = Pattern.compile("I\\.V\\.A\\. \\([\\d.]+ %\\) (?:ARS|USD|EUR) " + NUMERO);
	private static final Pattern MODERNO_TOTAL = Pattern.compile("TOTAL A PAGAR (?:ARS|USD|EUR) " + NUMERO);

	private LectorDeFactura() {
	}

	/** El número del comprobante que aparece en una página, para agrupar las páginas de un mismo comprobante. */
	public static Optional<String> numeroEnPagina(String texto) {
		for (Pattern patron : List.of(AFIP_NUMERO, SIMPLE_NUMERO, MODERNO_NUMERO)) {
			Matcher m = patron.matcher(texto);
			if (m.find()) {
				return Optional.of(m.group());
			}
		}
		return Optional.empty();
	}

	public static Comprobante leer(String archivo, String texto) {
		if (AFIP_NUMERO.matcher(texto).find()) {
			return leerAfip(archivo, texto);
		}
		if (SIMPLE_NUMERO.matcher(texto).find()) {
			return leerSimple(archivo, texto);
		}
		if (MODERNO_NUMERO.matcher(texto).find()) {
			return leerModerno(archivo, texto);
		}
		throw new IllegalArgumentException("formato de comprobante desconocido");
	}

	private static Comprobante leerAfip(String archivo, String texto) {
		List<String> avisos = new ArrayList<>();
		Matcher numero = buscar(AFIP_NUMERO, texto);
		Matcher tipo = buscar(AFIP_TIPO, texto);
		List<String> cuits = todos(AFIP_CUIT, texto);
		Optional<TipoComprobante> tipoComprobante = Optional.empty();
		if (tipo.group(1).equals("R")) {
			avisos.add("es un remito, no una factura: no se registra en el libro IVA Compras");
		}
		else {
			tipoComprobante = Optional.of(TipoComprobante.desde(siglaAfip(tipo.group(2)) + " " + tipo.group(1)));
		}
		if (texto.contains("NO VÁLIDO COMO FACTURA")) {
			avisos.add("dice \"documento no válido como factura\"");
		}
		Matcher asociado = AFIP_ASOCIADO.matcher(texto);
		if (asociado.find()) {
			avisos.add("comprobante asociado: " + asociado.group(1).trim());
		}
		String primeraLinea = texto.strip().lines().findFirst().orElse("");
		String razonSocial = primeraLinea.replaceAll("\\s*\\b[ABCR] (FACTURA|NOTA DE CRÉDITO|NOTA DE DÉBITO|REMITO)\\b.*", "").trim();
		if (razonSocial.isEmpty() || razonSocial.equals(primeraLinea)) {
			razonSocial = texto.lines().skip(1).findFirst().orElse("").trim();
		}
		// Comprobantes multipágina: el total está en la última hoja (las anteriores dicen "Transporte").
		Optional<Matcher> total = ultimo(AFIP_TOTAL, texto);
		String moneda = total.map(m -> m.group(1).equals("$") ? "ARS" : m.group(1)).orElse("ARS");
		BigDecimal iva = todos(AFIP_IVA, texto).stream().map(Montos::desdeTexto).reduce(BigDecimal.ZERO, BigDecimal::add);
		return new Comprobante(archivo, tipoComprobante,
				new NumeroComprobante(Integer.parseInt(numero.group(1)), Long.parseLong(numero.group(2))),
				LocalDate.parse(buscar(AFIP_FECHA, texto).group(1), DateTimeFormatter.ofPattern("dd/MM/uuuu")),
				Cuit.desde(cuits.getFirst()).orElseThrow(), razonSocial,
				cuits.size() > 1 ? Cuit.desde(cuits.get(1)) : Optional.empty(),
				moneda,
				ultimo(AFIP_CAMBIO, texto).map(m -> Montos.desdeTexto(m.group(1))),
				ultimo(AFIP_NETO, texto).map(m -> Montos.desdeTexto(m.group(1))).orElse(Montos.cero()),
				iva.setScale(2, RoundingMode.HALF_UP),
				ultimo(AFIP_OTROS, texto).map(m -> Montos.desdeTexto(m.group(1))).orElse(Montos.cero()),
				total.map(m -> Montos.desdeTexto(m.group(2))).orElse(Montos.cero()),
				false, avisos);
	}

	private static Comprobante leerSimple(String archivo, String texto) {
		Matcher numero = buscar(SIMPLE_NUMERO, texto);
		Matcher emisor = buscar(SIMPLE_EMISOR, texto);
		return new Comprobante(archivo,
				Optional.of(TipoComprobante.desde("F" + numero.group(1))),
				NumeroComprobante.desde(numero.group(2)),
				LocalDate.parse(buscar(SIMPLE_FECHA, texto).group(1), DateTimeFormatter.ofPattern("uuuu/MM/dd")),
				Cuit.desde(emisor.group(2)).orElseThrow(), emisor.group(1).trim(),
				Cuit.desde(buscar(SIMPLE_RECEPTOR, texto).group(1)),
				"ARS", Optional.empty(),
				Montos.desdeTexto(buscar(SIMPLE_NETO, texto).group(1)),
				todos(SIMPLE_IVA, texto).stream().map(Montos::desdeTexto).reduce(Montos.cero(), BigDecimal::add),
				Montos.cero(),
				Montos.desdeTexto(buscar(SIMPLE_TOTAL, texto).group(1)),
				false, List.of());
	}

	private static Comprobante leerModerno(String archivo, String texto) {
		Matcher numero = buscar(MODERNO_NUMERO, texto);
		Matcher emisor = buscar(MODERNO_EMISOR, texto);
		Matcher receptor = buscar(MODERNO_RECEPTOR, texto);
		Matcher neto = buscar(MODERNO_NETO, texto);
		return new Comprobante(archivo,
				Optional.of(TipoComprobante.desde("F" + numero.group(1))),
				new NumeroComprobante(Integer.parseInt(numero.group(2)), Long.parseLong(numero.group(3))),
				LocalDate.parse(receptor.group(2), DateTimeFormatter.ofPattern("dd-MMM-uuuu", Locale.ENGLISH)),
				Cuit.desde(emisor.group(2)).orElseThrow(), emisor.group(1).trim(),
				Cuit.desde(receptor.group(1)),
				neto.group(1), Optional.empty(),
				montoEnIngles(neto.group(2)),
				todos(MODERNO_IVA, texto).stream().map(LectorDeFactura::montoEnIngles).reduce(Montos.cero(), BigDecimal::add),
				Montos.cero(),
				montoEnIngles(buscar(MODERNO_TOTAL, texto).group(1)),
				false, List.of());
	}

	/** "9,927,787.48" → 9927787.48. */
	static BigDecimal montoEnIngles(String texto) {
		return new BigDecimal(texto.replace(",", "")).setScale(2, RoundingMode.HALF_UP);
	}

	private static String siglaAfip(String clase) {
		return switch (clase) {
			case "NOTA DE CRÉDITO" -> "NC";
			case "NOTA DE DÉBITO" -> "ND";
			default -> "Factura";
		};
	}

	private static Matcher buscar(Pattern patron, String texto) {
		Matcher m = patron.matcher(texto);
		if (!m.find()) {
			throw new IllegalArgumentException("no se encontró " + patron.pattern());
		}
		return m;
	}

	private static Optional<Matcher> ultimo(Pattern patron, String texto) {
		Matcher m = patron.matcher(texto);
		Matcher ultimo = null;
		while (m.find()) {
			ultimo = patron.matcher(texto);
			ultimo.find(m.start());
		}
		return Optional.ofNullable(ultimo);
	}

	private static List<String> todos(Pattern patron, String texto) {
		List<String> encontrados = new ArrayList<>();
		Matcher m = patron.matcher(texto);
		while (m.find()) {
			encontrados.add(m.group(1));
		}
		return encontrados;
	}
}
