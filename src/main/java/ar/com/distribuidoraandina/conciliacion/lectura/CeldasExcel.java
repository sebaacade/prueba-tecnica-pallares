package ar.com.distribuidoraandina.conciliacion.lectura;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;

/** Utilidades para leer celdas de POI como valores Java simples. */
public final class CeldasExcel {

	private CeldasExcel() {
	}

	/**
	 * Valor de una celda: {@code LocalDateTime} si es fecha, {@code BigDecimal} si es número,
	 * {@code String} si es texto, {@code null} si está vacía. En fórmulas, usa el valor guardado.
	 */
	public static Object valor(Row fila, int columna) {
		if (fila == null || columna < 0) {
			return null;
		}
		Cell celda = fila.getCell(columna);
		if (celda == null) {
			return null;
		}
		CellType tipo = celda.getCellType() == CellType.FORMULA ? celda.getCachedFormulaResultType() : celda.getCellType();
		return switch (tipo) {
			case NUMERIC -> DateUtil.isCellDateFormatted(celda)
					? celda.getLocalDateTimeCellValue()
					: BigDecimal.valueOf(celda.getNumericCellValue());
			case STRING -> {
				String texto = celda.getStringCellValue().trim();
				yield texto.isEmpty() ? null : texto;
			}
			case BOOLEAN -> celda.getBooleanCellValue();
			default -> null;
		};
	}

	/**
	 * Texto de la celda tal cual, sin recortar espacios. Hace falta en el banco, donde un concepto
	 * partido en dos filas puede continuar con un espacio adelante (" CUIT 30666807169").
	 */
	public static String textoCrudo(Row fila, int columna) {
		if (fila == null || fila.getCell(columna) == null || fila.getCell(columna).getCellType() != CellType.STRING) {
			return null;
		}
		return fila.getCell(columna).getStringCellValue();
	}

	public static String texto(Row fila, int columna) {
		Object valor = valor(fila, columna);
		return valor == null ? null : valor.toString();
	}

	/**
	 * Busca la fila de encabezados (la primera cuya columna A dice {@code primerEncabezado})
	 * y devuelve su número.
	 */
	public static int filaDeEncabezado(Sheet hoja, String primerEncabezado) {
		for (Row fila : hoja) {
			if (primerEncabezado.equalsIgnoreCase(texto(fila, 0))) {
				return fila.getRowNum();
			}
		}
		throw new IllegalStateException("No se encontró el encabezado '" + primerEncabezado + "' en la hoja " + hoja.getSheetName());
	}

	/** Mapa "nombre de columna en minúsculas" → índice. Así no dependemos del orden de las columnas. */
	public static Map<String, Integer> columnas(Row encabezado) {
		Map<String, Integer> columnas = new HashMap<>();
		for (Cell celda : encabezado) {
			if (celda.getCellType() == CellType.STRING) {
				columnas.put(celda.getStringCellValue().trim().toLowerCase(Locale.ROOT), celda.getColumnIndex());
			}
		}
		return columnas;
	}
}
