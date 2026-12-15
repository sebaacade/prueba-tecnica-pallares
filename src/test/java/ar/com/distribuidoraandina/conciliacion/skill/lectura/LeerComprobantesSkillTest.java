package ar.com.distribuidoraandina.conciliacion.skill.lectura;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import ar.com.distribuidoraandina.conciliacion.modelo.Comprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes.ArchivoSinLeer.Motivo;
import ar.com.distribuidoraandina.conciliacion.modelo.Cuit;
import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;

/** Lee los comprobantes reales de data/facturas (docs/03-DATOS.md § 2). */
class LeerComprobantesSkillTest {

	private static Comprobantes comprobantes;

	@BeforeAll
	static void leer() {
		comprobantes = new LeerComprobantesSkill().ejecutar(Path.of("data/facturas"));
	}

	@Test
	void leeTodosLosPdfConTextoYSeparaLosEscaneados() {
		assertThat(comprobantes.leidos()).hasSize(59);
		assertThat(comprobantes.sinLeer()).filteredOn(s -> s.motivo() == Motivo.ESCANEADO).hasSize(7);
		assertThat(comprobantes.sinLeer()).filteredOn(s -> s.motivo() == Motivo.DANADO)
				.singleElement().satisfies(s -> assertThat(s.archivo()).isEqualTo("Factura A 0004-00022981.pdf"));
	}

	@Test
	void formatoAfip() {
		Comprobante c = uno("00001-00015785");
		assertThat(c.emisor()).isEqualTo(Cuit.desde("30-71716367-1").orElseThrow());
		assertThat(c.total()).isEqualByComparingTo("1917992.75");
		assertThat(c.iva()).isEqualByComparingTo("182252.71");
	}

	@Test
	void formatoSimpleSinSeparadorDeMiles() {
		assertThat(uno("00001-00012396").total()).isEqualByComparingTo("881059.16");
	}

	@Test
	void formatoModernoConNumerosEnIngles() {
		Comprobante c = uno("00005-00016795");
		assertThat(c.total()).isEqualByComparingTo("9927787.48");
		assertThat(c.emisor()).hasToString("30-76285648-9");
	}

	@Test
	void ivaEnDosColumnasYPercepciones() {
		Comprobante envases = uno("00003-00012605");
		assertThat(envases.iva()).isEqualByComparingTo("182804.17");
		assertThat(envases.otrosTributos()).isEqualByComparingTo("21762.40");
		assertThat(envases.total()).isEqualByComparingTo("1075062.59");
	}

	@Test
	void multipaginaTomaElTotalDeLaUltimaHoja() {
		assertThat(uno("00004-00016662").total()).isEqualByComparingTo("5831239.74");
	}

	@Test
	void unArchivoConDosFacturasSeLeeComoDos() {
		assertThat(comprobantes.leidos()).filteredOn(c -> c.archivo().equals("transportes_andinos_nov.pdf")).hasSize(2);
		assertThat(uno("00002-00020220").total()).isEqualByComparingTo("323363.92");
	}

	@Test
	void elNombreDelArchivoNoIdentificaAlComprobante() {
		Comprobante c = comprobantes.leidos().stream().filter(x -> x.archivo().equals("papelera_del_sur_FA_dic.pdf")).findFirst().orElseThrow();
		assertThat(c.razonSocialEmisor()).startsWith("TRANSPORTES DEL LITORAL");
	}

	@Test
	void monedaExtranjeraConSuTipoDeCambio() {
		Comprobante nubesoft = uno("00005-00018283");
		assertThat(nubesoft.moneda()).isEqualTo("USD");
		assertThat(nubesoft.tipoDeCambio()).hasValueSatisfying(tc -> assertThat(tc).isEqualByComparingTo("1449.03"));
		assertThat(uno("00003-00023154").moneda()).isEqualTo("EUR");
	}

	@Test
	void remitoNoEsComprobanteFiscal() {
		Comprobante remito = uno("00002-00023502");
		assertThat(remito.esComprobanteFiscal()).isFalse();
	}

	@Test
	void notaDeCreditoConSuFacturaAsociada() {
		Comprobante nc = uno("00001-00010047");
		assertThat(nc.tipo()).hasValueSatisfying(t -> assertThat(t.resta()).isTrue());
		assertThat(nc.avisos()).anyMatch(a -> a.contains("0004-00012335"));
	}

	private static Comprobante uno(String numero) {
		return comprobantes.leidos().stream().filter(c -> c.numero().equals(NumeroComprobante.desde(numero))).findFirst()
				.orElseThrow(() -> new AssertionError("No está " + numero));
	}
}
