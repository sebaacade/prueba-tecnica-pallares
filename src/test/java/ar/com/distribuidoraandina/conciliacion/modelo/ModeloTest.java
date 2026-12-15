package ar.com.distribuidoraandina.conciliacion.modelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ModeloTest {

	@ParameterizedTest(name = "\"{0}\" → {1}")
	@CsvSource({"FA, FA", "Factura A, FA", "FB, FB", "FC, FC", "NC A, NC A", "ND A, ND A"})
	void tipoDeComprobanteNormalizaLasVariantesDelLibro(String texto, String esperado) {
		assertThat(TipoComprobante.desde(texto)).hasToString(esperado);
	}

	@Test
	void soloLaNotaDeCreditoResta() {
		assertThat(TipoComprobante.desde("NC A").resta()).isTrue();
		assertThat(TipoComprobante.desde("ND A").resta()).isFalse();
		assertThat(TipoComprobante.desde("FA").resta()).isFalse();
	}

	@ParameterizedTest(name = "\"{0}\" → {1}")
	@CsvSource({"5-16795, 00005-00016795", "0001-15785, 00001-00015785", "0004-00016291, 00004-00016291"})
	void numeroDeComprobanteNormalizaFormatosCortos(String texto, String esperado) {
		assertThat(NumeroComprobante.desde(texto)).hasToString(esperado);
	}

	@Test
	void mismoComprobanteConDistintoFormatoEsIgual() {
		assertThat(NumeroComprobante.desde("5-16795")).isEqualTo(NumeroComprobante.desde("00005-00016795"));
	}

	@Test
	void cuitConYSinGuionesEsElMismo() {
		assertThat(Cuit.desde("30648006923")).isEqualTo(Cuit.desde("30-64800692-3"));
		assertThat(Cuit.desde("30648006923").orElseThrow()).hasToString("30-64800692-3");
	}

	@Test
	void cuitVacioNoExiste() {
		assertThat(Cuit.desde(null)).isEmpty();
		assertThat(Cuit.desde("  ")).isEmpty();
	}

	@Test
	void cuitConLargoIncorrectoSeRechaza() {
		assertThatThrownBy(() -> Cuit.desde("30-123")).isInstanceOf(IllegalArgumentException.class);
	}
}
