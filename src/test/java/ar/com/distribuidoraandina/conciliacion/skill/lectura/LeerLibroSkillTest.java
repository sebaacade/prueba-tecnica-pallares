package ar.com.distribuidoraandina.conciliacion.skill.lectura;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaLibro;
import ar.com.distribuidoraandina.conciliacion.modelo.LibroCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.SaldoAnterior;

/** Lee el libro real de data/ y verifica los casos documentados en docs/03-DATOS.md § 1. */
class LeerLibroSkillTest {

	private static LibroCompras libro;

	@BeforeAll
	static void leerLibro() {
		var propiedades = new ConciliacionProperties(Path.of("data"), Path.of("salida"), "2026-11", BigDecimal.ONE, "30-63380612-9");
		libro = new LeerLibroSkill(propiedades).ejecutar(Path.of("data/libro_compras.xlsx"));
	}

	@Test
	void leeTodasLasHojasSinProblemas() {
		assertThat(libro.problemas()).isEmpty();
		assertThat(libro.facturas()).hasSize(63);
		assertThat(libro.saldosAnteriores()).hasSize(32);
		assertThat(libro.proveedores()).hasSize(30);
		assertThat(libro.cotizaciones()).hasSize(46);
	}

	@Test
	void controlCruzadoLaSumaLeidaEsIgualAlTotalDelLibro() {
		assertThat(libro.totalInformado()).isEqualByComparingTo("146389011.45");
		assertThat(libro.totalLeido()).isEqualByComparingTo(libro.totalInformado());
	}

	@Test
	void totalComoTextoConSignoPesos() {
		FacturaLibro agroPampa = factura("00001-00015785");
		assertThat(agroPampa.total()).isEqualByComparingTo("1917992.75");
		assertThat(agroPampa.avisos()).anyMatch(a -> a.contains("total venía como texto"));
	}

	@Test
	void notaDeCreditoConTotalEntreParentesisEsNegativa() {
		FacturaLibro nc = factura("00004-00010418");
		assertThat(nc.tipo().resta()).isTrue();
		assertThat(nc.total()).isEqualByComparingTo("-537611.37");
	}

	@Test
	void fechaAmbiguaSeInterpretaDentroDeNoviembre() {
		assertThat(factura("00004-00013643").fecha()).isEqualTo(LocalDate.of(2026, 11, 5));
	}

	@Test
	void numeroCortoSeNormaliza() {
		assertThat(factura("00005-00016795").cuit()).hasValueSatisfying(c -> assertThat(c).hasToString("30-76285648-9"));
	}

	@Test
	void cuitVacioQuedaVacioConAviso() {
		FacturaLibro telecom = factura("00002-00011530");
		assertThat(telecom.cuit()).isEmpty();
		assertThat(telecom.avisos()).contains("el libro no tiene CUIT");
	}

	@Test
	void registroDuplicadoSeLeeDosVeces() {
		// No se deduplica acá: lo detecta conciliar-compras (R19).
		assertThat(libro.facturas()).filteredOn(f -> f.numero().equals(NumeroComprobante.desde("0003-00021242"))).hasSize(2);
	}

	@Test
	void saldoDeOctubreSeCalculaPorqueLaFormulaNoTieneValor() {
		SaldoAnterior imprenta = libro.saldosAnteriores().stream()
				.filter(s -> s.numero().equals(NumeroComprobante.desde("0003-00001890"))).findFirst().orElseThrow();
		assertThat(imprenta.saldo()).isEqualByComparingTo("1805083.20");
	}

	@Test
	void proveedorSinAlias() {
		assertThat(libro.proveedores()).filteredOn(p -> p.razonSocial().startsWith("TRANSPORTES DEL LITORAL"))
				.singleElement().satisfies(p -> assertThat(p.aliasCbu()).isEmpty());
	}

	private static FacturaLibro factura(String numero) {
		return libro.facturas().stream()
				.filter(f -> f.numero().equals(NumeroComprobante.desde(numero)))
				.findFirst().orElseThrow(() -> new AssertionError("No está la factura " + numero));
	}
}
