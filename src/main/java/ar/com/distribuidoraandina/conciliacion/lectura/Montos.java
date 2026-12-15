package ar.com.distribuidoraandina.conciliacion.lectura;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Convierte montos en cualquiera de los formatos de los datos a {@link BigDecimal} con 2 decimales.
 * Formatos: número de Excel, "$ 1.917.992,75", "(537.611,37)" (paréntesis = negativo), "1.166.929,63", "728148,07".
 */
public final class Montos {

	private Montos() {
	}

	/** Vacío o nulo → 0. */
	public static BigDecimal desde(Object valor) {
		if (valor == null) {
			return cero();
		}
		if (valor instanceof BigDecimal numero) {
			return numero.setScale(2, RoundingMode.HALF_UP);
		}
		if (valor instanceof Number numero) {
			return BigDecimal.valueOf(numero.doubleValue()).setScale(2, RoundingMode.HALF_UP);
		}
		return desdeTexto(valor.toString());
	}

	/** Formato argentino: punto de miles y coma decimal. */
	public static BigDecimal desdeTexto(String texto) {
		String t = texto.trim();
		if (t.isEmpty()) {
			return cero();
		}
		boolean negativo = t.startsWith("(") && t.endsWith(")") || t.startsWith("-");
		t = t.replaceAll("[$()\\s-]", "").replace("%", "");
		t = t.replace(".", "").replace(',', '.');
		BigDecimal monto = new BigDecimal(t).setScale(2, RoundingMode.HALF_UP);
		return negativo ? monto.negate() : monto;
	}

	public static BigDecimal cero() {
		return BigDecimal.ZERO.setScale(2);
	}
}
