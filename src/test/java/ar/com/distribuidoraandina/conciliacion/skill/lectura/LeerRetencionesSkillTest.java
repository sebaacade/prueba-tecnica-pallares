package ar.com.distribuidoraandina.conciliacion.skill.lectura;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.Retencion;

/** Lee el CSV real de data/ y verifica los casos documentados en docs/03-DATOS.md § 4. */
class LeerRetencionesSkillTest {

	private static List<Retencion> retenciones;

	@BeforeAll
	static void leer() {
		retenciones = new LeerRetencionesSkill().ejecutar(Path.of("data/retenciones_practicadas.csv"));
	}

	@Test
	void leeLasOchoRetencionesConAcentosCorrectos() {
		assertThat(retenciones).hasSize(8);
		assertThat(retenciones.getFirst().razonSocial()).isEqualTo("FERRETERÍA INDUSTRIAL ROSARIO S.A.");
	}

	@Test
	void leeMontosYAlicuotasEnFormatoArgentino() {
		Retencion ganancias = retenciones.getFirst();
		assertThat(ganancias.baseImponible()).isEqualByComparingTo("1166929.63");
		assertThat(ganancias.alicuota()).isEqualByComparingTo("2.00");
		assertThat(ganancias.importe()).isEqualByComparingTo("23338.59");
		assertThat(ganancias.comprobante()).hasValue(NumeroComprobante.desde("0001-00013556"));
	}

	@Test
	void lasRetencionesSinComprobanteQuedanVaciasSinInventar() {
		assertThat(retenciones).filteredOn(r -> r.comprobante().isEmpty())
				.hasSize(2)
				.allMatch(r -> r.razonSocial().startsWith("CLIMATIZACIÓN"));
	}
}
