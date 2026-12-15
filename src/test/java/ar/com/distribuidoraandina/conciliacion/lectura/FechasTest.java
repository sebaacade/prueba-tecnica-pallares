package ar.com.distribuidoraandina.conciliacion.lectura;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;

class FechasTest {

	private static final YearMonth NOVIEMBRE = YearMonth.of(2026, 11);

	@Test
	void textoIsoSeLeeTalCual() {
		var fecha = Fechas.desde("2026-11-04", NOVIEMBRE);
		assertThat(fecha.fecha()).isEqualTo(LocalDate.of(2026, 11, 4));
		assertThat(fecha.aviso()).isPresent();
	}

	@Test
	void diaMesDelPeriodo() {
		assertThat(Fechas.desde("10/11/2026", NOVIEMBRE).fecha()).isEqualTo(LocalDate.of(2026, 11, 10));
	}

	@Test
	void textoAmbiguoSeInterpretaComoMesDiaSiAsiCaeEnElPeriodo() {
		// "11/05/2026" como día/mes sería 11 de mayo: fuera de noviembre. Como mes/día es 5 de noviembre.
		var fecha = Fechas.desde("11/05/2026", NOVIEMBRE);
		assertThat(fecha.fecha()).isEqualTo(LocalDate.of(2026, 11, 5));
		assertThat(fecha.aviso()).hasValueSatisfying(aviso -> assertThat(aviso).contains("mes/día"));
	}

	@Test
	void formatoCortoDelBancoUsd() {
		assertThat(Fechas.desde("16/11/26", NOVIEMBRE).fecha()).isEqualTo(LocalDate.of(2026, 11, 16));
	}

	@Test
	void fechaRealDeExcelNoGeneraAviso() {
		var fecha = Fechas.desde(LocalDate.of(2026, 11, 2).atStartOfDay(), NOVIEMBRE);
		assertThat(fecha.aviso()).isEmpty();
	}
}
