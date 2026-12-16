package ar.com.distribuidoraandina.conciliacion.skill.conciliacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.modelo.ComprobanteSinRegistro;
import ar.com.distribuidoraandina.conciliacion.modelo.EstadoComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.LibroCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.ResultadoCompras;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerComprobantesSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerLibroSkill;

/** Pregunta 1 sobre los datos reales (docs/03-DATOS.md y hallazgos de A07). */
class ConciliarComprasSkillTest {

	private static LibroCompras libro;
	private static ResultadoCompras resultado;

	@BeforeAll
	static void conciliar() {
		var propiedades = new ConciliacionProperties(Path.of("data"), Path.of("salida"), "2026-11", BigDecimal.ONE, "30-63380612-9");
		libro = new LeerLibroSkill(propiedades).ejecutar(Path.of("data/libro_compras.xlsx"));
		var comprobantes = new LeerComprobantesSkill().ejecutar(Path.of("data/facturas"));
		resultado = new ConciliarComprasSkill(propiedades).ejecutar(new ConciliarComprasSkill.Entrada(libro, comprobantes));
	}

	@Test
	void R04_coincide() {
		assertThat(factura("00001-00013556").estado()).isEqualTo(EstadoComprobante.COINCIDE);
	}

	@Test
	void R04_totalMalTipeado_Seguridad() {
		FacturaCompras f = factura("00005-00023516");
		assertThat(f.estado()).isEqualTo(EstadoComprobante.NO_COINCIDE);
		assertThat(f.detalle()).contains("$ 1.736.775,51", "$ 1.376.775,51");
	}

	@Test
	void R04_percepcionNoRegistrada_Envases() {
		assertThat(factura("00003-00012605").detalle()).contains("percepciones", "$ 21.762,40");
	}

	@Test
	void R17_cuitMalTipeadoYCuitVacio() {
		assertThat(factura("00004-00002744").detalle()).contains("30-60668276-0", "30-60368276-0");
		assertThat(factura("00002-00011530").detalle()).contains("el libro no tiene CUIT");
	}

	@Test
	void R02_puntoDeVentaMalTipeado_TransportesDelLitoral() {
		assertThat(factura("00003-00019672").detalle()).contains("punto de venta");
	}

	@Test
	void R18_facturaBConIvaComputado_Quimica() {
		assertThat(factura("00004-00007535").detalle()).contains("(R18)");
	}

	@Test
	void R19_registroDuplicado() {
		assertThat(resultado.facturas()).filteredOn(f -> f.detalle().contains("(R19)")).hasSize(1);
	}

	@Test
	void R10_diferenciaDeCentavos_Catering() {
		assertThat(factura("00005-00005345").estado()).isEqualTo(EstadoComprobante.COINCIDE_CON_ACLARACION);
	}

	@Test
	void R16_tipoDeCambio() {
		assertThat(factura("00005-00009799").detalle()).contains("día hábil anterior");
		assertThat(factura("00005-00018283").detalle()).contains("tipo de cambio que indica la factura");
		assertThat(factura("00003-00023154").detalle()).contains("no se puede verificar");
	}

	@Test
	void R22_comprobanteDeOctubre() {
		assertThat(factura("00005-00001719").detalle()).contains("(R22)");
	}

	@Test
	void R20_faltanLos7EscaneadosYElArchivoDanado() {
		assertThat(resultado.facturas()).filteredOn(f -> f.estado() == EstadoComprobante.FALTA_COMPROBANTE).hasSize(8);
	}

	@Test
	void R21_comprobantesSinRegistro() {
		assertThat(sinRegistro("00001-00015880").estado()).isEqualTo(EstadoComprobante.NO_ESTA_EN_EL_LIBRO);
		assertThat(sinRegistro("00002-00002674").detalle()).contains("otra empresa");
		assertThat(sinRegistro("00002-00023502").detalle()).contains("remito");
		assertThat(sinRegistro("00003-00001597").detalle()).contains("diciembre");
		assertThat(resultado.paraConciliarPagos()).hasSize(2);
	}

	private static FacturaCompras factura(String numero) {
		int fila = libro.facturas().stream().filter(f -> f.numero().equals(NumeroComprobante.desde(numero))).findFirst().orElseThrow().fila();
		return resultado.facturas().stream().filter(f -> f.fila() == fila).findFirst().orElseThrow();
	}

	private static ComprobanteSinRegistro sinRegistro(String numero) {
		return resultado.sinRegistro().stream().filter(s -> s.comprobante().numero().equals(NumeroComprobante.desde(numero)))
				.findFirst().orElseThrow();
	}
}
