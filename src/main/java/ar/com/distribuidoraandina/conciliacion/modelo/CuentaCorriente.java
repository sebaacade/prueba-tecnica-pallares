package ar.com.distribuidoraandina.conciliacion.modelo;

import java.math.BigDecimal;

/**
 * Cuenta corriente de un proveedor (hoja "Por proveedor", D18).
 * deudaAlCierre = deudaAnterior + facturado − pagado − retenciones.
 * deudaAlMesSiguiente = deudaAlCierre − pagadoMesSiguiente (incluye las retenciones de ese mes).
 */
public record CuentaCorriente(
		String cuit,
		String proveedor,
		BigDecimal deudaAnterior,
		BigDecimal facturado,
		BigDecimal pagado,
		BigDecimal retenciones,
		BigDecimal deudaAlCierre,
		BigDecimal pagadoMesSiguiente,
		BigDecimal deudaAlMesSiguiente) {
}
