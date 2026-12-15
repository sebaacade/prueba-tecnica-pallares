package ar.com.distribuidoraandina.conciliacion.conciliacion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Formato argentino para los textos que lee el contador: $ 1.371.142,32 y 24/11. */
public final class Formato {

	private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");

	private Formato() {
	}

	public static String pesos(BigDecimal importe) {
		return "$ " + numero(importe);
	}

	public static String numero(BigDecimal importe) {
		DecimalFormatSymbols simbolos = new DecimalFormatSymbols();
		simbolos.setGroupingSeparator('.');
		simbolos.setDecimalSeparator(',');
		return new DecimalFormat("#,##0.00", simbolos).format(importe.setScale(2, RoundingMode.HALF_UP));
	}

	public static String dia(LocalDate fecha) {
		return fecha.format(DIA);
	}
}
