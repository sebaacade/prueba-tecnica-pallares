package ar.com.distribuidoraandina.conciliacion.lectura;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * Interpreta fechas que vienen como fecha de Excel o como texto ("2026-11-04", "10/11/2026", "11/05/2026").
 *
 * <p>Un texto como "11/05/2026" es ambiguo: puede ser 11 de mayo (día/mes) o 5 de noviembre (mes/día).
 * Se elige la interpretación que cae en el período esperado, y se deja un aviso.
 */
public final class Fechas {

	private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM/uuuu");
	private static final DateTimeFormatter MES_DIA = DateTimeFormatter.ofPattern("MM/dd/uuuu");
	private static final DateTimeFormatter DIA_MES_CORTO = DateTimeFormatter.ofPattern("dd/MM/uu");

	private Fechas() {
	}

	/** Una fecha leída, con el aviso de cómo se interpretó (vacío si vino como fecha real). */
	public record FechaLeida(LocalDate fecha, Optional<String> aviso) {
	}

	public static FechaLeida desde(Object valor, YearMonth periodoEsperado) {
		if (valor instanceof LocalDateTime fechaHora) {
			return new FechaLeida(fechaHora.toLocalDate(), Optional.empty());
		}
		if (valor instanceof LocalDate fecha) {
			return new FechaLeida(fecha, Optional.empty());
		}
		if (valor == null) {
			throw new IllegalArgumentException("Fecha vacía");
		}
		String texto = valor.toString().trim();
		if (texto.matches("\\d{4}-\\d{2}-\\d{2}")) {
			return new FechaLeida(LocalDate.parse(texto), Optional.of("la fecha venía como texto ('" + texto + "')"));
		}
		if (texto.matches("\\d{2}/\\d{2}/\\d{2}")) {
			return new FechaLeida(LocalDate.parse(texto, DIA_MES_CORTO), Optional.empty());
		}
		Optional<LocalDate> diaMes = intentar(texto, DIA_MES);
		Optional<LocalDate> mesDia = intentar(texto, MES_DIA);
		if (diaMes.filter(f -> YearMonth.from(f).equals(periodoEsperado)).isPresent()) {
			return new FechaLeida(diaMes.get(), Optional.of("la fecha venía como texto ('" + texto + "')"));
		}
		if (mesDia.filter(f -> YearMonth.from(f).equals(periodoEsperado)).isPresent()) {
			return new FechaLeida(mesDia.get(), Optional.of(
					"la fecha venía como texto en formato mes/día ('" + texto + "'); se interpretó como "
							+ mesDia.get().format(DIA_MES) + " por ser del período"));
		}
		return diaMes.map(f -> new FechaLeida(f, Optional.of("fecha fuera del período ('" + texto + "')")))
				.orElseThrow(() -> new IllegalArgumentException("Fecha con formato desconocido: '" + texto + "'"));
	}

	private static Optional<LocalDate> intentar(String texto, DateTimeFormatter formato) {
		try {
			return Optional.of(LocalDate.parse(texto, formato));
		}
		catch (DateTimeParseException e) {
			return Optional.empty();
		}
	}
}
