package ar.com.distribuidoraandina.conciliacion.skill.conciliacion;

import static ar.com.distribuidoraandina.conciliacion.conciliacion.Formato.dia;
import static ar.com.distribuidoraandina.conciliacion.conciliacion.Formato.pesos;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ar.com.distribuidoraandina.conciliacion.conciliacion.MotorDePagos;
import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.ExtractoBancario;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaLibro;
import ar.com.distribuidoraandina.conciliacion.modelo.LibroCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.ResultadoPagos;
import ar.com.distribuidoraandina.conciliacion.modelo.Retencion;
import ar.com.distribuidoraandina.conciliacion.skill.Skill;

/**
 * Skill conciliar-pagos: responde la pregunta 2 (¿qué está pagado y cuánto se le debe a cada proveedor?).
 * Contrato en skills/conciliar-pagos/SKILL.md; reglas R03, R05 a R15 y R24 a R26.
 */
@Component
public class ConciliarPagosSkill implements Skill<ConciliarPagosSkill.Entrada, ResultadoPagos> {

	private static final Logger log = LoggerFactory.getLogger(ConciliarPagosSkill.class);

	/**
	 * @param comprobantesSinRegistrar comprobantes que llegaron pero no están en el libro (R21):
	 *                                 también pueden estar pagados
	 * @param comprobantes             todos los comprobantes leídos: si el libro tiene mal un total,
	 *                                 el pago coincide con el del comprobante (R04)
	 */
	public record Entrada(LibroCompras libro, ExtractoBancario extracto, List<Retencion> retenciones,
			List<FacturaLibro> comprobantesSinRegistrar, List<Comprobante> comprobantes) {
	}

	private final ConciliacionProperties propiedades;

	public ConciliarPagosSkill(ConciliacionProperties propiedades) {
		this.propiedades = propiedades;
	}

	@Override
	public String nombre() {
		return "conciliar-pagos";
	}

	@Override
	public ResultadoPagos ejecutar(Entrada entrada) {
		LocalDate cierre = propiedades.periodo().atEndOfMonth();
		ResultadoPagos resultado = new MotorDePagos(entrada.libro(), propiedades.tolerancia(), cierre, propiedades.nombreEmpresa())
				.conciliar(entrada.extracto(), entrada.retenciones(), entrada.comprobantesSinRegistrar(), entrada.comprobantes());
		BigDecimal deuda = resultado.cuentas().stream().map(c -> c.deudaAlCierre()).reduce(BigDecimal.ZERO, BigDecimal::add);
		log.info("conciliar-pagos: {} facturas, {} pagos, {} para revisar; deuda total al {}: {}",
				resultado.facturas().size(), resultado.pagos().size(), resultado.paraRevisar().size(), dia(cierre), pesos(deuda));
		return resultado;
	}
}
