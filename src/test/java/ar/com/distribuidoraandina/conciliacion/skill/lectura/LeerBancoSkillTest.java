package ar.com.distribuidoraandina.conciliacion.skill.lectura;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.function.Predicate;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.modelo.Cuit;
import ar.com.distribuidoraandina.conciliacion.modelo.ExtractoBancario;
import ar.com.distribuidoraandina.conciliacion.modelo.MovimientoBanco;
import ar.com.distribuidoraandina.conciliacion.modelo.MovimientoBanco.Cuenta;
import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.TipoMovimiento;

/** Lee el extracto real de data/ y verifica los casos documentados en docs/03-DATOS.md § 3. */
class LeerBancoSkillTest {

	private static ExtractoBancario extracto;

	@BeforeAll
	static void leerExtracto() {
		var propiedades = new ConciliacionProperties(Path.of("data"), Path.of("salida"), "2026-11", BigDecimal.ONE, "30-63380612-9");
		extracto = new LeerBancoSkill(propiedades).ejecutar(Path.of("data/banco/extracto_bancario.xlsx"));
	}

	@Test
	void controlCruzadoLosSaldosDeAmbasCuentasCierran() {
		assertThat(extracto.problemas()).isEmpty();
		assertThat(extracto.controles()).hasSize(2).allMatch(c -> c.contains("control de saldo OK"));
	}

	@Test
	void lasFilasPartidasSeUnenAlMovimientoAnterior() {
		assertThat(extracto.movimientos()).anyMatch(m -> m.concepto().equals("TRANSF RECIBIDA INDUMENTARIA URBANA SA CUIT 30758014961"));
		assertThat(extracto.movimientos()).anyMatch(m -> m.concepto().equals("TRANSF RECIBIDA HOTEL BOULEVARD SA CUIT 30666807169"));
	}

	@Test
	void transferenciaInmediataIdentificaElCuit() {
		MovimientoBanco papelera = uno(m -> m.importe().compareTo(new BigDecimal("6213947.73")) == 0);
		assertThat(papelera.tipo()).isEqualTo(TipoMovimiento.PAGO_A_PROVEEDOR);
		assertThat(papelera.identificacion().cuit()).isEqualTo(Cuit.desde("30-53997000-5"));
	}

	@Test
	void pagoProveedoresIdentificaAliasYFacturaReferida() {
		MovimientoBanco quimica = uno(m -> m.importe().compareTo(new BigDecimal("1441349.61")) == 0);
		assertThat(quimica.identificacion().alias()).hasValue("QUIMICA.PLATA.PAGOS");
		assertThat(quimica.identificacion().facturaReferida()).hasValue(NumeroComprobante.desde("0001-00006312"));
	}

	@Test
	void debitoTransferenciaIdentificaNombreTruncadoYOrdenDePago() {
		MovimientoBanco alquileres = uno(m -> m.concepto().startsWith("DEB. TRANSF ALQUILERES"));
		assertThat(alquileres.identificacion().nombre()).hasValue("ALQUILERES IND. OE");
		assertThat(alquileres.identificacion().ordenDePago()).hasValue("OP-5742");
	}

	@Test
	void chequeNoDiceAQuienSePago() {
		MovimientoBanco cheque = uno(m -> m.concepto().contains("86123753"));
		assertThat(cheque.tipo()).isEqualTo(TipoMovimiento.PAGO_A_PROVEEDOR);
		assertThat(cheque.identificacion().cheque()).hasValue("86123753");
		assertThat(cheque.identificacion().cuit()).isEmpty();
		assertThat(cheque.identificacion().nombre()).isEmpty();
	}

	@Test
	void devolucionDeTransferenciaRechazadaApuntaALaOperacionOriginal() {
		MovimientoBanco devolucion = uno(m -> m.tipo() == TipoMovimiento.DEVOLUCION_DE_TRANSFERENCIA);
		assertThat(devolucion.identificacion().operacionDevuelta()).hasValue(737284486L);
		MovimientoBanco original = uno(m -> m.numeroOperacion().filter(n -> n == 737284486L).isPresent());
		assertThat(original.importe()).isEqualByComparingTo("2065733.67");
		assertThat(original.fecha()).isEqualTo(LocalDate.of(2026, 11, 30));
	}

	@Test
	void pagosEnDolaresDesdeLaCajaDeAhorro() {
		assertThat(extracto.deTipo(TipoMovimiento.PAGO_A_PROVEEDOR))
				.filteredOn(m -> m.cuenta() == Cuenta.DOLARES)
				.extracting(MovimientoBanco::importe)
				.usingElementComparator(BigDecimal::compareTo)
				.containsExactlyInAnyOrder(new BigDecimal("1785.96"), new BigDecimal("1461.68"));
	}

	@Test
	void losMovimientosQueNoSonPagosAProveedoresSeClasificanAparte() {
		assertThat(uno(m -> m.concepto().equals("PAGO HABERES LOTE 11/2026")).tipo()).isEqualTo(TipoMovimiento.SUELDOS);
		assertThat(extracto.movimientos()).filteredOn(m -> m.concepto().startsWith("IMP. LEY"))
				.allMatch(m -> m.tipo() == TipoMovimiento.IMPUESTO);
		assertThat(extracto.movimientos()).filteredOn(m -> m.concepto().startsWith("TRANSF RECIBIDA"))
				.allMatch(m -> m.tipo() == TipoMovimiento.COBRO);
	}

	private static MovimientoBanco uno(Predicate<MovimientoBanco> condicion) {
		return extracto.movimientos().stream().filter(condicion).findFirst()
				.orElseThrow(() -> new AssertionError("No se encontró el movimiento"));
	}
}
