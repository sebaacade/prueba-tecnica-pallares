package ar.com.distribuidoraandina.conciliacion.skill.conciliacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.modelo.CuentaCorriente;
import ar.com.distribuidoraandina.conciliacion.modelo.EstadoPago;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaPagos;
import ar.com.distribuidoraandina.conciliacion.modelo.ItemRevision;
import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.PagoConciliado;
import ar.com.distribuidoraandina.conciliacion.modelo.ResultadoPagos;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerBancoSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerComprobantesSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerLibroSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerRetencionesSkill;

/** Casos verificados C01 a C23 de docs/03-DATOS.md § 6, sobre los datos reales. */
class ConciliarPagosSkillTest {

	private static ResultadoPagos resultado;

	@BeforeAll
	static void conciliar() {
		var propiedades = new ConciliacionProperties(Path.of("data"), Path.of("salida"), "2026-11", BigDecimal.ONE, "30-63380612-9");
		var entrada = new ConciliarPagosSkill.Entrada(
				new LeerLibroSkill(propiedades).ejecutar(Path.of("data/libro_compras.xlsx")),
				new LeerBancoSkill(propiedades).ejecutar(Path.of("data/banco/extracto_bancario.xlsx")),
				new LeerRetencionesSkill().ejecutar(Path.of("data/retenciones_practicadas.csv")),
				List.of(), List.of());
		resultado = new ConciliarPagosSkill(propiedades).ejecutar(entrada);
	}

	@Test
	void C01_R05_pagoNetoDeRetenciones_Ferreteria() {
		FacturaPagos f = factura("FERRETER", "0001-00013556");
		assertThat(f.estado()).isEqualTo(EstadoPago.PAGADA);
		assertThat(f.detalle()).contains("retención Ganancias $ 23.338,59", "(R05)");
	}

	@Test
	void R06_lasOchoRetencionesEstanBienCalculadas() {
		// base × alícuota = importe retenido, y la base es el neto de la factura: ninguna va a revisión.
		assertThat(resultado.paraRevisar()).extracting(ItemRevision::tema).doesNotContain(ItemRevision.RETENCION);
	}

	@Test
	void C02_R05_pagoNetoDeRetenciones_Combustibles() {
		FacturaPagos f = factura("COMBUSTIBLES", "0002-00022007");
		assertThat(f.estado()).isEqualTo(EstadoPago.PAGADA);
		assertThat(pago("1800317.50").paga()).contains("00002-00022007");
	}

	@Test
	void C04_R05_R14_retencionesYPagoDespuesDelCierre_Maderera() {
		FacturaPagos f = factura("MADERERA", "0003-00010676");
		assertThat(f.estado()).isEqualTo(EstadoPago.PAGADA_DESPUES_DEL_CIERRE);
		assertThat(f.saldoAlMesSiguiente()).isEqualByComparingTo("0");
		assertThat(pago("2926709.89").paga()).contains("00003-00010676");
	}

	@Test
	void C08_R08_unPagoParaTresFacturas_TransportesAndinos() {
		assertThat(pago("2289716.58").paga()).contains("00011285", "00006079", "00020220");
	}

	@Test
	void C03_R07_retencionSinComprobanteSeAsignaPorLaBase_Climatizacion() {
		FacturaPagos f = factura("CLIMATIZ", "0002-00020644");
		assertThat(f.saldoAlCierre()).isEqualByComparingTo("0");
		assertThat(f.detalle()).contains("(R07)");
	}

	@Test
	void C05_R09_pagoEnCuotas_Quimica() {
		assertThat(factura("QU", "0001-00006312").estado()).isEqualTo(EstadoPago.PAGADA);
		assertThat(pago("1441349.61").estado()).isEqualTo("🟠 Pago parcial");
	}

	@Test
	void C06_R08_unPagoParaTresFacturas_Papelera() {
		assertThat(pago("6213947.73").paga()).contains("00004-00016291", "00004-00001505", "00004-00010564");
	}

	@Test
	void C07_C09_pagoNetoDeNotaDeCredito() {
		assertThat(pago("616109.41").paga()).contains("NC A 00004-00022251");
		assertThat(pago("2314288.61").paga()).contains("FA 00002-00004411", "NC A 00001-00003301");
	}

	@Test
	void C10_R15_saldoDeOctubreConPagoACuenta_Imprenta() {
		assertThat(pago("1805083.20").paga()).isEqualTo("FA 00003-00001890");
	}

	@Test
	void C11_R04_totalDelLibroMalTipeado_Seguridad() {
		FacturaPagos f = factura("SEGURIDAD", "0005-00023516");
		assertThat(f.estado()).isEqualTo(EstadoPago.REVISAR);
		assertThat(f.detalle()).contains("el libro registró $ 1.736.775,51 (R04)");
	}

	@Test
	void C12_R09_pagoParcialQuedaSaldo_DistribElectrica() {
		FacturaPagos f = factura("DISTRIBUIDORA", "0001-00010555");
		assertThat(f.estado()).isEqualTo(EstadoPago.PAGADA_EN_PARTE);
		assertThat(f.saldoAlCierre()).isEqualByComparingTo("1358762.00");
	}

	@Test
	void C13_R14_pagadaEnDiciembre_TransportesAndinos() {
		FacturaPagos f = factura("ANDINOS", "0002-00017671");
		assertThat(f.estado()).isEqualTo(EstadoPago.PAGADA_DESPUES_DEL_CIERRE);
		assertThat(f.saldoAlCierre()).isEqualByComparingTo("19141355.78");
		assertThat(f.saldoAlMesSiguiente()).isEqualByComparingTo("0");
	}

	@Test
	void C14_R13_pagoDuplicado_MantenimientoEdilicio() {
		assertThat(factura("MANTENIMIENTO", "0003-00009693").estado()).isEqualTo(EstadoPago.REVISAR);
		assertThat(resultado.pagos()).filteredOn(p -> p.estado().contains("duplicado")).hasSize(1)
				.allMatch(p -> p.movimiento().fecha().getDayOfMonth() == 21);
	}

	@Test
	void C15_R12_transferenciaRechazadaNoCuenta_Telecom() {
		assertThat(resultado.pagos()).filteredOn(p -> p.movimiento().importe().compareTo(new BigDecimal("2065733.67")) == 0)
				.extracting(PagoConciliado::estado).containsExactly("— No cuenta", "— No cuenta", "✅ Coincide");
	}

	@Test
	void C17_C18_R11_chequePorMontoExacto() {
		assertThat(pago("1878460.85").paga()).isEqualTo("FA 00003-00015563");
		assertThat(pago("1917992.75").paga()).isEqualTo("FA 00001-00015785");
		assertThat(pago("1878460.85").estado()).startsWith("🟡");
	}

	@Test
	void C19_R10_diferenciaDe100VaARevisar() {
		assertThat(pago("1062920.91").estado()).isEqualTo("🔴 Diferencia de $ 100,00");
	}

	@Test
	void C20_C21_R10_diferenciaDeCentavosEsRedondeo() {
		assertThat(pago("2833251.00").estado()).isEqualTo("🟡 Redondeo de $ 0,30");
		assertThat(pago("952400.00").estado()).isEqualTo("🟡 Redondeo de $ 0,66");
	}

	@Test
	void C22_R19_duplicadoEnElLibroSeCuentaUnaSolaVez() {
		assertThat(resultado.facturas()).filteredOn(f -> f.numero().equals(NumeroComprobante.desde("0003-00021242")))
				.extracting(FacturaPagos::estado).containsExactly(EstadoPago.PAGADA_DESPUES_DEL_CIERRE, EstadoPago.REVISAR);
	}

	@Test
	void C23_R24_pagosEnDolares_Nubesoft() {
		assertThat(resultado.facturas()).filteredOn(f -> f.proveedor().startsWith("NUBESOFT"))
				.allMatch(f -> f.estado() == EstadoPago.PAGADA);
	}

	@Test
	void R25_pagoAUnCuitDesconocidoVaARevisar() {
		assertThat(pago("696406.00").estado()).isEqualTo("🔴 Pago sin factura");
		assertThat(resultado.paraRevisar()).anyMatch(r -> r.quePasa().contains("30-62859920-5"));
	}

	@Test
	void cuentaCorrienteVerificadaAMano_Ferreteria() {
		CuentaCorriente c = cuenta("FERRETER");
		assertThat(c.deudaAnterior()).isEqualByComparingTo("5627302.00");
		assertThat(c.facturado()).isEqualByComparingTo("9974772.51");
		assertThat(c.pagado()).isEqualByComparingTo("12829684.06");
		assertThat(c.retenciones()).isEqualByComparingTo("40842.53");
		assertThat(c.deudaAlCierre()).isEqualByComparingTo("2731547.92");
		assertThat(c.deudaAlMesSiguiente()).isEqualByComparingTo("0");
	}

	@Test
	void R01_todoPagoAProveedorTerminaAsignadoOEnParaRevisar() {
		assertThat(resultado.pagos()).allMatch(p -> !p.paga().isEmpty() || p.estado().startsWith("🔴") || p.estado().startsWith("—"));
	}

	@Test
	void C16_R21_pagoDeUnComprobanteQueNoEstaEnElLibro_LimpiezaTotal() {
		// Este caso necesita los comprobantes: conciliar-compras le pasa a conciliar-pagos los que no están en el libro.
		var p = new ConciliacionProperties(Path.of("data"), Path.of("salida"), "2026-11", BigDecimal.ONE, "30-63380612-9");
		var libro = new LeerLibroSkill(p).ejecutar(p.libro());
		var comprobantes = new LeerComprobantesSkill().ejecutar(p.comprobantes());
		var compras = new ConciliarComprasSkill(p).ejecutar(new ConciliarComprasSkill.Entrada(libro, comprobantes));
		var completo = new ConciliarPagosSkill(p).ejecutar(new ConciliarPagosSkill.Entrada(libro,
				new LeerBancoSkill(p).ejecutar(p.banco()), new LeerRetencionesSkill().ejecutar(p.retenciones()),
				compras.paraConciliarPagos(), comprobantes.leidos()));
		var limpieza = completo.pagos().stream().filter(x -> x.movimiento().importe().compareTo(new BigDecimal("151181.03")) == 0)
				.findFirst().orElseThrow();
		assertThat(limpieza.paga()).contains("00001-00015880");
	}

	private static FacturaPagos factura(String proveedor, String numero) {
		return resultado.facturas().stream()
				.filter(f -> f.proveedor().contains(proveedor) && f.numero().equals(NumeroComprobante.desde(numero)))
				.findFirst().orElseThrow(() -> new AssertionError("No está " + proveedor + " " + numero));
	}

	private static PagoConciliado pago(String importe) {
		return resultado.pagos().stream().filter(p -> p.movimiento().importe().compareTo(new BigDecimal(importe)) == 0)
				.findFirst().orElseThrow(() -> new AssertionError("No está el pago " + importe));
	}

	private static CuentaCorriente cuenta(String proveedor) {
		return resultado.cuentas().stream().filter(c -> c.proveedor().startsWith(proveedor)).findFirst().orElseThrow();
	}
}
