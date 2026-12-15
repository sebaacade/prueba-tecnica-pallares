package ar.com.distribuidoraandina.conciliacion.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Un movimiento del extracto bancario, ya limpio y clasificado.
 *
 * @param importe        siempre positivo; el sentido lo da {@code esDebito}
 * @param identificacion lo que el concepto y la referencia dicen sobre a quién se pagó (R03)
 */
public record MovimientoBanco(
		Cuenta cuenta,
		int fila,
		LocalDate fecha,
		String concepto,
		Optional<String> referencia,
		Optional<Long> numeroOperacion,
		boolean esDebito,
		BigDecimal importe,
		TipoMovimiento tipo,
		Identificacion identificacion) {

	public enum Cuenta {
		PESOS("ARS"), DOLARES("USD");

		private final String moneda;

		Cuenta(String moneda) {
			this.moneda = moneda;
		}

		public String moneda() {
			return moneda;
		}
	}

	/**
	 * Datos para identificar al proveedor y la factura, extraídos del concepto y la referencia.
	 * Cada campo está presente solo si el banco lo informa.
	 */
	public record Identificacion(
			Optional<Cuit> cuit,
			Optional<String> alias,
			Optional<String> nombre,
			Optional<String> cheque,
			Optional<NumeroComprobante> facturaReferida,
			Optional<String> ordenDePago,
			Optional<Long> operacionDevuelta) {

		public static Identificacion vacia() {
			return new Identificacion(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
					Optional.empty(), Optional.empty(), Optional.empty());
		}
	}
}
