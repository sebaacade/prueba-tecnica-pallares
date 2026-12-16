package ar.com.distribuidoraandina.conciliacion.skill.lectura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes;

/** R23: lo que devuelve la IA se valida con código. Estos tests no llaman a la API. */
class LeerComprobanteEscaneadoSkillTest {

	private static final String LUMEN = """
			{"tipo": "FA", "punto_de_venta": 1, "numero": 13361, "fecha": "2026-11-25",
			 "cuit_emisor": "30596503197", "razon_social_emisor": "AGENCIA CREATIVA LUMEN S.R.L.",
			 "cuit_receptor": "30633806129", "moneda": "ARS",
			 "neto": 145793.08, "iva": 30616.55, "otros_tributos": 0, "total": 176409.63}""";

	@Test
	void R23_aceptaUnaLecturaQueCierra() {
		var c = LeerComprobanteEscaneadoSkill.validar("IMG.jpg", "Acá está:\n" + LUMEN);
		assertThat(c.leidoPorIa()).isTrue();
		assertThat(c.numero()).hasToString("00001-00013361");
		assertThat(c.emisor()).hasToString("30-59650319-7");
	}

	@Test
	void R23_rechazaImportesQueNoCierran() {
		assertThatThrownBy(() -> LeerComprobanteEscaneadoSkill.validar("x", LUMEN.replace("176409.63", "176509.63")))
				.hasMessageContaining("no cierran");
	}

	@Test
	void R23_rechazaCamposFaltantes() {
		assertThatThrownBy(() -> LeerComprobanteEscaneadoSkill.validar("x", LUMEN.replace("\"2026-11-25\"", "null")))
				.hasMessageContaining("fecha");
	}

	@Test
	void sinClaveLosEscaneadosQuedanParaRevisionManual() {
		var sinLeer = new Comprobantes.ArchivoSinLeer("scan_1.pdf", Comprobantes.ArchivoSinLeer.Motivo.ESCANEADO, "es un escaneo");
		var entrada = new Comprobantes(java.util.List.of(), java.util.List.of(sinLeer));
		if (System.getenv("ANTHROPIC_API_KEY") == null) {
			assertThat(new LeerComprobanteEscaneadoSkill(new ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties(Path.of("data"), Path.of("salida"), "2026-11", java.math.BigDecimal.ONE, "30-63380612-9")).ejecutar(new LeerComprobanteEscaneadoSkill.Entrada(entrada, Path.of("data/facturas"))))
					.isEqualTo(entrada);
		}
	}
}
