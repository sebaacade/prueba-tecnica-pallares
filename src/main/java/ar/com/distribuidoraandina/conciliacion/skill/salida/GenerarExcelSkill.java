package ar.com.distribuidoraandina.conciliacion.skill.salida;

import static ar.com.distribuidoraandina.conciliacion.conciliacion.Formato.dia;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.DataValidationHelper;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.modelo.ComprobanteSinRegistro;
import ar.com.distribuidoraandina.conciliacion.modelo.CuentaCorriente;
import ar.com.distribuidoraandina.conciliacion.modelo.EstadoComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.EstadoPago;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaPagos;
import ar.com.distribuidoraandina.conciliacion.modelo.ItemRevision;
import ar.com.distribuidoraandina.conciliacion.modelo.MovimientoBanco.Cuenta;
import ar.com.distribuidoraandina.conciliacion.modelo.Origen;
import ar.com.distribuidoraandina.conciliacion.modelo.PagoConciliado;
import ar.com.distribuidoraandina.conciliacion.modelo.ResultadoCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.ResultadoPagos;
import ar.com.distribuidoraandina.conciliacion.skill.Skill;

/**
 * Skill generar-excel: escribe el Excel para el contador, con 5 hojas (D18, docs/04-ARQUITECTURA.md).
 * Contrato en skills/generar-excel/SKILL.md.
 */
@Component
public class GenerarExcelSkill implements Skill<GenerarExcelSkill.Entrada, Path> {

	private static final Logger log = LoggerFactory.getLogger(GenerarExcelSkill.class);
	private static final Locale ES = Locale.forLanguageTag("es-AR");
	private static final String[] DECISIONES = {"Aceptar la sugerencia", "Rechazar", "Otra (ver comentario)"};

	public record Entrada(ResultadoCompras compras, ResultadoPagos pagos) {
	}

	private final ConciliacionProperties propiedades;

	public GenerarExcelSkill(ConciliacionProperties propiedades) {
		this.propiedades = propiedades;
	}

	@Override
	public String nombre() {
		return "generar-excel";
	}

	@Override
	public Path ejecutar(Entrada entrada) {
		YearMonth periodo = propiedades.periodo();
		Path archivo = propiedades.carpetaSalida().resolve("conciliacion_" + periodo + ".xlsx");
		try (XSSFWorkbook libro = new XSSFWorkbook()) {
			Estilos estilos = new Estilos(libro);
			List<ItemRevision> revisar = new ArrayList<>(entrada.compras().paraRevisar());
			revisar.addAll(entrada.pagos().paraRevisar());
			escribirResumen(libro.createSheet("Resumen"), estilos, entrada, revisar.size(), periodo);
			escribirPorProveedor(libro.createSheet("Por proveedor"), estilos, entrada.pagos().cuentas(), periodo);
			escribirFacturas(libro.createSheet("Facturas"), estilos, entrada, periodo);
			escribirPagos(libro.createSheet("Pagos del banco"), estilos, entrada.pagos().pagos());
			escribirParaRevisar(libro.createSheet("Para revisar"), estilos, revisar);
			Files.createDirectories(archivo.getParent());
			try (OutputStream salida = Files.newOutputStream(archivo)) {
				libro.write(salida);
			}
		}
		catch (IOException e) {
			throw new UncheckedIOException("No se pudo escribir el Excel " + archivo, e);
		}
		log.info("generar-excel: {} casos para revisar; {}", entrada.compras().paraRevisar().size() + entrada.pagos().paraRevisar().size(), archivo.toAbsolutePath());
		return archivo;
	}

	// ---------------------------------------------------------------- hojas

	private void escribirResumen(Sheet hoja, Estilos e, Entrada entrada, int casos, YearMonth periodo) {
		String cierre = dia(periodo.atEndOfMonth());
		String siguiente = dia(periodo.plusMonths(1).atEndOfMonth());
		List<CuentaCorriente> cuentas = entrada.pagos().cuentas();
		BigDecimal deudaAlCierre = sumar(cuentas.stream().map(CuentaCorriente::deudaAlCierre).toList());
		BigDecimal pagadoDespues = sumar(cuentas.stream().map(CuentaCorriente::pagadoMesSiguiente).toList());
		int fila = 0;
		texto(hoja.createRow(fila++), 0, "Conciliación de compras y pagos: " + mes(periodo) + " " + periodo.getYear(), e.titulo);
		texto(hoja.createRow(fila++), 0, propiedades.nombreEmpresa() + " · generado el "
				+ LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), e.normal);
		fila++;

		texto(hoja.createRow(fila++), 0, "Saldo con proveedores", e.subtitulo);
		fila = celdas(hoja, fila, e.encabezado, "Concepto", "Importe");
		fila = renglon(hoja, fila, "Saldo al " + cierre, deudaAlCierre, e.tabla, e.pesosTabla);
		fila = renglon(hoja, fila, "Pagado después del cierre (hasta el " + siguiente + ")", pagadoDespues, e.tabla, e.pesosTabla);
		fila = renglon(hoja, fila, "Pendiente de pago al " + siguiente, deudaAlCierre.subtract(pagadoDespues), e.tablaNegrita, e.pesosTablaNegrita);
		fila++;
		Row casosFila = hoja.createRow(fila++);
		texto(casosFila, 0, "Casos para revisar (hoja \"Para revisar\")", e.tablaNegrita);
		Cell n = casosFila.createCell(1);
		n.setCellValue(casos);
		n.setCellStyle(e.numeroTablaNegrita);
		fila++;

		texto(hoja.createRow(fila++), 0, "¿El libro coincide con los comprobantes?", e.subtitulo);
		Map<String, Integer> estadosCompras = new HashMap<>();
		entrada.compras().facturas().forEach(f -> estadosCompras.merge(f.estado().texto(), 1, Integer::sum));
		entrada.compras().sinRegistro().stream().filter(s -> s.estado() == EstadoComprobante.NO_ESTA_EN_EL_LIBRO)
				.forEach(s -> estadosCompras.merge(s.estado().texto(), 1, Integer::sum));
		fila = conteo(hoja, fila, estadosCompras, Arrays.stream(EstadoComprobante.values()).map(EstadoComprobante::texto).toList(), e);
		fila++;

		texto(hoja.createRow(fila++), 0, "¿Están pagadas? (al " + cierre + ")", e.subtitulo);
		Map<String, Integer> estadosPagos = new HashMap<>();
		entrada.pagos().facturas().stream().filter(f -> f.origen() != Origen.MES_SIGUIENTE)
				.forEach(f -> estadosPagos.merge(f.estado().texto(), 1, Integer::sum));
		fila = conteo(hoja, fila, estadosPagos, Arrays.stream(EstadoPago.values()).map(EstadoPago::texto).toList(), e);
		fila++;

		texto(hoja.createRow(fila++), 0, "Cómo leer este Excel", e.subtitulo);
		for (String linea : List.of(
				"\"Por proveedor\": cuánto se le debe a cada proveedor, desde el saldo que quedó de " + mes(periodo.minusMonths(1)) + " hasta lo pendiente al " + siguiente + ".",
				"\"Facturas\": una fila por factura (las de " + mes(periodo) + " y las de " + mes(periodo.minusMonths(1)) + " que seguían impagas), con dos controles: si coincide con su comprobante y si está pagada.",
				"\"Pagos del banco\": cada pago a proveedores del extracto y a qué factura corresponde. Así aparecen también los pagos sin factura.",
				"\"Para revisar\": lo que el sistema no pudo resolver con certeza. Ahí se elige la decisión.",
				"Los códigos entre paréntesis en las explicaciones (R05, R10…) indican qué criterio se aplicó, por si hay que consultarlo.")) {
			texto(hoja.createRow(fila++), 0, "• " + linea, e.normal);
		}
		fila++;
		fila = celdas(hoja, fila, e.encabezado, "Color", "Significa");
		for (String[] color : List.of(new String[] {"✅ Verde", "Bien"}, new String[] {"🟡 Amarillo", "Bien, con una aclaración"},
				new String[] {"🟠 Naranja", "Pagada en parte"}, new String[] {"🔴 Rojo", "Hay que revisar"},
				new String[] {"⚫ Gris", "Falta el comprobante"}, new String[] {"Sin color", "Sin pagar, o no corresponde"})) {
			Row r = hoja.createRow(fila++);
			estado(r, 0, color[0], e);
			texto(r, 1, color[1], e.tabla);
		}
		hoja.setColumnWidth(0, 46 * 256);
		hoja.setColumnWidth(1, 26 * 256);
	}

	/** Una fila de celdas con el mismo estilo (por ejemplo, el encabezado de una tabla). */
	private static int celdas(Sheet hoja, int fila, CellStyle estilo, String... textos) {
		Row r = hoja.createRow(fila);
		for (int i = 0; i < textos.length; i++) {
			texto(r, i, textos[i], estilo);
		}
		return fila + 1;
	}

	private void escribirPorProveedor(Sheet hoja, Estilos e, List<CuentaCorriente> cuentas, YearMonth periodo) {
		String inicio = dia(periodo.minusMonths(1).atEndOfMonth());
		String cierre = dia(periodo.atEndOfMonth());
		String siguiente = dia(periodo.plusMonths(1).atEndOfMonth());
		String desde = dia(periodo.atDay(1));
		String desdeSiguiente = dia(periodo.plusMonths(1).atDay(1));
		encabezado(hoja, e, "Proveedor", "Saldo al " + inicio, "Compras (" + desde + " al " + cierre + ")", "Pagos (" + desde + " al " + cierre + ")",
				"Retenciones (" + desde + " al " + cierre + ")", "Saldo al " + cierre, "Pagos (" + desdeSiguiente + " al " + siguiente + ")",
				"Pendiente al " + siguiente);
		int fila = 1;
		for (CuentaCorriente c : cuentas) {
			Row r = hoja.createRow(fila++);
			texto(r, 0, c.proveedor(), e.normal);
			pesos(r, 1, c.deudaAnterior(), e.pesos);
			pesos(r, 2, c.facturado(), e.pesos);
			pesos(r, 3, c.pagado(), e.pesos);
			pesos(r, 4, c.retenciones(), e.pesos);
			pesos(r, 5, c.deudaAlCierre(), e.pesosNegrita);
			pesos(r, 6, c.pagadoMesSiguiente(), e.pesos);
			pesos(r, 7, c.deudaAlMesSiguiente(), e.pesosNegrita);
		}
		Row total = hoja.createRow(fila);
		texto(total, 0, "TOTAL", e.negrita);
		pesos(total, 1, sumar(cuentas.stream().map(CuentaCorriente::deudaAnterior).toList()), e.pesosNegrita);
		pesos(total, 2, sumar(cuentas.stream().map(CuentaCorriente::facturado).toList()), e.pesosNegrita);
		pesos(total, 3, sumar(cuentas.stream().map(CuentaCorriente::pagado).toList()), e.pesosNegrita);
		pesos(total, 4, sumar(cuentas.stream().map(CuentaCorriente::retenciones).toList()), e.pesosNegrita);
		pesos(total, 5, sumar(cuentas.stream().map(CuentaCorriente::deudaAlCierre).toList()), e.pesosNegrita);
		pesos(total, 6, sumar(cuentas.stream().map(CuentaCorriente::pagadoMesSiguiente).toList()), e.pesosNegrita);
		pesos(total, 7, sumar(cuentas.stream().map(CuentaCorriente::deudaAlMesSiguiente).toList()), e.pesosNegrita);
		Row nota = hoja.createRow(fila + 2);
		texto(nota, 0, "Saldo = lo que " + propiedades.nombreEmpresa() + " le debe al proveedor. Saldo al " + cierre + " = saldo al " + inicio
				+ " + compras − pagos − retenciones. Pendiente al " + siguiente + " = saldo al " + cierre + " − pagos de " + mes(periodo.plusMonths(1))
				+ " (no incluye compras de " + mes(periodo.plusMonths(1)) + "). Un saldo negativo significa que se le pagó de más al proveedor.", e.normal);
		anchos(hoja, 38, 17, 24, 24, 24, 18, 24, 18);
		terminar(hoja, 8, fila - 1);
	}

	private void escribirFacturas(Sheet hoja, Estilos e, Entrada entrada, YearMonth periodo) {
		encabezado(hoja, e, "Fecha", "Proveedor", "Factura", "Importe", "¿Coincide con el comprobante?", "¿Está pagada?", "Detalle");
		Map<Integer, FacturaCompras> compras = new HashMap<>();
		entrada.compras().facturas().forEach(f -> compras.put(f.fila(), f));
		Map<String, ComprobanteSinRegistro> sinRegistro = new HashMap<>();
		entrada.compras().sinRegistro().forEach(s -> sinRegistro.put(s.comprobante().emisor() + " " + s.comprobante().numero(), s));
		List<FacturaPagos> facturas = entrada.pagos().facturas().stream()
				.sorted(Comparator.comparing(FacturaPagos::fecha).thenComparing(FacturaPagos::proveedor)).toList();
		int fila = 1;
		for (FacturaPagos f : facturas) {
			String coincide;
			String detalleCompra;
			if (f.origen() == Origen.MES_ANTERIOR) {
				coincide = "No aplica: factura de " + mes(periodo.minusMonths(1));
				detalleCompra = "";
			}
			else if (f.fila() > 0) {
				FacturaCompras c = compras.get(f.fila());
				coincide = c.estado().texto();
				detalleCompra = c.detalle();
			}
			else {
				ComprobanteSinRegistro s = sinRegistro.get(f.cuitProveedor() + " " + f.numero());
				coincide = s == null ? EstadoComprobante.NO_ESTA_EN_EL_LIBRO.texto() : s.estado().texto();
				detalleCompra = s == null ? "" : s.detalle();
			}
			fila = filaFactura(hoja, e, fila, f.fecha(), f.proveedor(), f.tipo() + " " + f.numero(), f.importe(),
					coincide, f.estado().texto(), detalle(detalleCompra, f.detalle()));
		}
		// Comprobantes que no generan deuda: remitos, de otra empresa, copias.
		for (ComprobanteSinRegistro s : entrada.compras().sinRegistro()) {
			boolean yaEsta = facturas.stream().anyMatch(f -> f.fila() == 0 && (f.cuitProveedor() + " " + f.numero())
					.equals(s.comprobante().emisor() + " " + s.comprobante().numero()));
			if (!yaEsta) {
				String nombre = s.comprobante().tipo().map(t -> t + " ").orElse("Remito ") + s.comprobante().numero();
				fila = filaFactura(hoja, e, fila, s.comprobante().fecha(), s.proveedor(), nombre, s.comprobante().total(),
						s.estado().texto(), "—", detalle(s.detalle() + " (archivo \"" + s.comprobante().archivo() + "\")", ""));
			}
		}
		anchos(hoja, 11, 34, 20, 16, 28, 26, 90);
		terminar(hoja, 7, fila - 1);
	}

	private int filaFactura(Sheet hoja, Estilos e, int fila, LocalDate fecha, String proveedor, String factura, BigDecimal importe,
			String coincide, String pagada, String detalle) {
		Row r = hoja.createRow(fila);
		fecha(r, 0, fecha, e.fecha);
		texto(r, 1, proveedor, e.normal);
		texto(r, 2, factura, e.normal);
		pesos(r, 3, importe, e.pesos);
		estado(r, 4, coincide, e);
		estado(r, 5, pagada, e);
		texto(r, 6, detalle, e.ajustado);
		return fila + 1;
	}

	private static String detalle(String compra, String pago) {
		List<String> partes = new ArrayList<>();
		if (!compra.isBlank()) {
			partes.add("Comprobante: " + compra);
		}
		if (!pago.isBlank()) {
			partes.add("Pago: " + pago);
		}
		return String.join("\n", partes);
	}

	private void escribirPagos(Sheet hoja, Estilos e, List<PagoConciliado> pagos) {
		encabezado(hoja, e, "Fecha", "Concepto bancario", "Importe", "Proveedor", "Factura que cancela", "Estado", "Detalle");
		int fila = 1;
		for (PagoConciliado p : pagos) {
			Row r = hoja.createRow(fila++);
			fecha(r, 0, p.movimiento().fecha(), e.fecha);
			texto(r, 1, p.movimiento().concepto(), e.ajustado);
			pesos(r, 2, p.movimiento().importe(), p.movimiento().cuenta() == Cuenta.DOLARES ? e.dolares : e.pesos);
			texto(r, 3, p.proveedor().isEmpty() ? "Sin identificar" : p.proveedor(), e.normal);
			texto(r, 4, p.paga().isEmpty() ? "—" : p.paga(), e.ajustado);
			estado(r, 5, p.estado(), e);
			texto(r, 6, p.detalle(), e.ajustado);
		}
		anchos(hoja, 11, 44, 16, 34, 30, 30, 60);
		terminar(hoja, 7, fila - 1);
	}

	private void escribirParaRevisar(Sheet hoja, Estilos e, List<ItemRevision> revisar) {
		encabezado(hoja, e, "N°", "Tipo de control", "Proveedor", "Problema detectado", "Sugerencia del sistema", "Decisión", "Comentario");
		int fila = 1;
		for (ItemRevision item : revisar) {
			Row r = hoja.createRow(fila);
			Cell numero = r.createCell(0);
			numero.setCellValue(fila);
			numero.setCellStyle(e.normal);
			texto(r, 1, item.tema(), e.normal);
			texto(r, 2, item.proveedor(), e.normal);
			texto(r, 3, item.quePasa(), e.ajustado);
			texto(r, 4, item.sugerencia(), e.ajustado);
			texto(r, 5, "", e.decision);
			texto(r, 6, "", e.ajustado);
			fila++;
		}
		if (!revisar.isEmpty()) {
			DataValidationHelper ayuda = hoja.getDataValidationHelper();
			DataValidation lista = ayuda.createValidation(ayuda.createExplicitListConstraint(DECISIONES),
					new CellRangeAddressList(1, revisar.size(), 5, 5));
			lista.setShowErrorBox(true);
			hoja.addValidationData(lista);
		}
		anchos(hoja, 5, 22, 34, 70, 50, 24, 40);
		terminar(hoja, 7, fila - 1);
	}

	// ---------------------------------------------------------------- ayudas

	private static int renglon(Sheet hoja, int fila, String etiqueta, BigDecimal importe, CellStyle estiloTexto, CellStyle estiloImporte) {
		Row r = hoja.createRow(fila);
		texto(r, 0, etiqueta, estiloTexto);
		pesos(r, 1, importe, estiloImporte);
		return fila + 1;
	}

	/** Cuenta los estados en el orden lógico del enum (no alfabético), con borde y su color. */
	private static int conteo(Sheet hoja, int fila, Map<String, Integer> cantidades, List<String> orden, Estilos e) {
		fila = celdas(hoja, fila, e.encabezado, "Estado", "Cantidad");
		for (String estado : orden) {
			if (cantidades.containsKey(estado)) {
				Row r = hoja.createRow(fila++);
				estado(r, 0, estado, e);
				Cell c = r.createCell(1);
				c.setCellValue(cantidades.get(estado));
				c.setCellStyle(e.numeroTabla);
			}
		}
		return fila;
	}

	private static void encabezado(Sheet hoja, Estilos e, String... titulos) {
		Row r = hoja.createRow(0);
		r.setHeightInPoints(32);
		for (int i = 0; i < titulos.length; i++) {
			texto(r, i, titulos[i], e.encabezado);
		}
	}

	/** Encabezado fijo y filtros (docs/04-ARQUITECTURA.md § El Excel de salida). */
	private static void terminar(Sheet hoja, int columnas, int ultimaFila) {
		hoja.createFreezePane(0, 1);
		if (ultimaFila >= 1) {
			hoja.setAutoFilter(new CellRangeAddress(0, ultimaFila, 0, columnas - 1));
		}
	}

	private static void anchos(Sheet hoja, int... anchos) {
		for (int i = 0; i < anchos.length; i++) {
			hoja.setColumnWidth(i, anchos[i] * 256);
		}
	}

	/**
	 * Escribe un estado: el color de la celda sale del símbolo, y el símbolo no se escribe,
	 * porque varios programas muestran los emojis sin color y todos se ven iguales (D18).
	 */
	private static void estado(Row fila, int columna, String valor, Estilos e) {
		String sinSimbolo = valor == null ? "" : valor.replaceFirst("^(✅|🟡|🟠|🔴|⚫|⬜)\\s*", "");
		texto(fila, columna, sinSimbolo, e.estado(valor));
	}

	/**
	 * Todo texto se escribe como texto, nunca como fórmula. Si empieza con =, +, - o @ se marca además
	 * con "prefijo de comilla", para que Excel no lo interprete aunque se edite la celda (D24).
	 */
	private static void texto(Row fila, int columna, String valor, CellStyle estilo) {
		Cell celda = fila.createCell(columna);
		celda.setCellValue(valor == null ? "" : valor);
		celda.setCellStyle(estilo);
		if (valor != null && !valor.isEmpty() && "=+-@".indexOf(valor.charAt(0)) >= 0) {
			CellStyle seguro = fila.getSheet().getWorkbook().createCellStyle();
			seguro.cloneStyleFrom(estilo);
			seguro.setQuotePrefixed(true);
			celda.setCellStyle(seguro);
		}
	}

	private static void pesos(Row fila, int columna, BigDecimal valor, CellStyle estilo) {
		Cell celda = fila.createCell(columna);
		celda.setCellValue(valor.doubleValue());
		celda.setCellStyle(estilo);
	}

	private static void fecha(Row fila, int columna, LocalDate valor, CellStyle estilo) {
		Cell celda = fila.createCell(columna);
		celda.setCellValue(valor);
		celda.setCellStyle(estilo);
	}

	private static BigDecimal sumar(List<BigDecimal> importes) {
		return importes.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private static String mes(YearMonth mes) {
		return mes.getMonth().getDisplayName(TextStyle.FULL, ES);
	}

	/** Estilos del libro: se crean una sola vez (Excel admite una cantidad limitada). */
	private static final class Estilos {

		final CellStyle titulo;
		final CellStyle subtitulo;
		final CellStyle encabezado;
		final CellStyle normal;
		final CellStyle negrita;
		final CellStyle ajustado;
		final CellStyle pesos;
		final CellStyle pesosNegrita;
		final CellStyle dolares;
		final CellStyle fecha;
		final CellStyle decision;
		final CellStyle tabla;
		final CellStyle tablaNegrita;
		final CellStyle pesosTabla;
		final CellStyle pesosTablaNegrita;
		final CellStyle numeroTabla;
		final CellStyle numeroTablaNegrita;
		private final Map<IndexedColors, CellStyle> estados = new HashMap<>();
		private final XSSFWorkbook libro;

		Estilos(XSSFWorkbook libro) {
			this.libro = libro;
			Font grande = libro.createFont();
			grande.setBold(true);
			grande.setFontHeightInPoints((short) 14);
			Font fuerte = libro.createFont();
			fuerte.setBold(true);
			titulo = libro.createCellStyle();
			titulo.setFont(grande);
			subtitulo = libro.createCellStyle();
			subtitulo.setFont(fuerte);
			encabezado = libro.createCellStyle();
			encabezado.setFont(fuerte);
			encabezado.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
			encabezado.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			encabezado.setBorderBottom(BorderStyle.THIN);
			encabezado.setWrapText(true);
			normal = libro.createCellStyle();
			normal.setVerticalAlignment(VerticalAlignment.TOP);
			negrita = libro.createCellStyle();
			negrita.setFont(fuerte);
			ajustado = libro.createCellStyle();
			ajustado.setWrapText(true);
			ajustado.setVerticalAlignment(VerticalAlignment.TOP);
			short formatoPesos = libro.createDataFormat().getFormat("\"$\" #,##0.00;[Red]\"$\" -#,##0.00");
			pesos = libro.createCellStyle();
			pesos.setDataFormat(formatoPesos);
			pesos.setVerticalAlignment(VerticalAlignment.TOP);
			pesosNegrita = libro.createCellStyle();
			pesosNegrita.cloneStyleFrom(pesos);
			pesosNegrita.setFont(fuerte);
			dolares = libro.createCellStyle();
			dolares.setDataFormat(libro.createDataFormat().getFormat("\"USD\" #,##0.00"));
			dolares.setVerticalAlignment(VerticalAlignment.TOP);
			fecha = libro.createCellStyle();
			fecha.setDataFormat(libro.createDataFormat().getFormat("dd/mm/yyyy"));
			fecha.setVerticalAlignment(VerticalAlignment.TOP);
			decision = libro.createCellStyle();
			decision.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex());
			decision.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			decision.setBorderBottom(BorderStyle.THIN);
			decision.setBorderTop(BorderStyle.THIN);
			decision.setBorderLeft(BorderStyle.THIN);
			decision.setBorderRight(BorderStyle.THIN);
			encabezado.setBorderTop(BorderStyle.THIN);
			encabezado.setBorderLeft(BorderStyle.THIN);
			encabezado.setBorderRight(BorderStyle.THIN);
			encabezado.setVerticalAlignment(VerticalAlignment.CENTER);
			tabla = conBorde(normal);
			tablaNegrita = conBorde(negrita);
			pesosTabla = conBorde(pesos);
			pesosTablaNegrita = conBorde(pesosNegrita);
			numeroTabla = conBorde(normal);
			numeroTabla.setDataFormat(libro.createDataFormat().getFormat("0"));
			numeroTablaNegrita = conBorde(negrita);
			numeroTablaNegrita.setDataFormat(libro.createDataFormat().getFormat("0"));
		}

		private CellStyle conBorde(CellStyle base) {
			CellStyle estilo = libro.createCellStyle();
			estilo.cloneStyleFrom(base);
			estilo.setBorderTop(BorderStyle.THIN);
			estilo.setBorderBottom(BorderStyle.THIN);
			estilo.setBorderLeft(BorderStyle.THIN);
			estilo.setBorderRight(BorderStyle.THIN);
			return estilo;
		}

		/** Color solo en las columnas de estado, según el emoji con que empieza el texto. */
		CellStyle estado(String texto) {
			IndexedColors color = Optional.ofNullable(texto).map(t -> {
				if (t.startsWith("✅")) {
					return IndexedColors.LIGHT_GREEN;
				}
				if (t.startsWith("🟡")) {
					return IndexedColors.LIGHT_YELLOW;
				}
				if (t.startsWith("🟠")) {
					return IndexedColors.LIGHT_ORANGE;
				}
				if (t.startsWith("🔴")) {
					return IndexedColors.ROSE;
				}
				if (t.startsWith("⚫")) {
					return IndexedColors.GREY_40_PERCENT;
				}
				return null;
			}).orElse(null);
			if (color == null) {
				return ajustado;
			}
			return estados.computeIfAbsent(color, c -> {
				CellStyle estilo = libro.createCellStyle();
				estilo.cloneStyleFrom(ajustado);
				estilo.setFillForegroundColor(c.getIndex());
				estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
				return estilo;
			});
		}
	}
}
