package ar.com.distribuidoraandina.conciliacion.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Resultado de la pregunta 2 para una factura (o saldo de octubre).
 *
 * @param origen      "Noviembre", "Octubre" o "Sin registrar"
 * @param cuitProveedor CUIT del padrón; vacío si no se pudo identificar
 * @param fila        fila en el libro (0 si no está en el libro)
 * @param importe     total de la factura, o saldo pendiente si es de octubre
 */
public record FacturaPagos(
		String origen,
		int fila,
		LocalDate fecha,
		TipoComprobante tipo,
		NumeroComprobante numero,
		String cuitProveedor,
		String proveedor,
		BigDecimal importe,
		BigDecimal saldoAlCierre,
		BigDecimal saldoAlMesSiguiente,
		EstadoPago estado,
		String detalle) {
}
