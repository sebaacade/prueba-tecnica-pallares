package ar.com.distribuidoraandina.conciliacion.lectura;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MontosTest {

	@ParameterizedTest(name = "\"{0}\" → {1}")
	@CsvSource(delimiter = '|', textBlock = """
			$ 1.917.992,75 | 1917992.75
			(537.611,37)   | -537611.37
			1.166.929,63   | 1166929.63
			728148,07      | 728148.07
			2,00%          | 2.00
			""")
	void interpretaLosFormatosDeTextoDeLosDatos(String texto, BigDecimal esperado) {
		assertThat(Montos.desdeTexto(texto)).isEqualByComparingTo(esperado);
	}

	@ParameterizedTest
	@CsvSource({"605629.16, 605629.16", "-142004.39, -142004.39"})
	void respetaLosNumerosDeExcel(double numero, BigDecimal esperado) {
		assertThat(Montos.desde(numero)).isEqualByComparingTo(esperado);
	}

	@org.junit.jupiter.api.Test
	void vacioEsCero() {
		assertThat(Montos.desde(null)).isEqualByComparingTo(BigDecimal.ZERO);
	}
}
