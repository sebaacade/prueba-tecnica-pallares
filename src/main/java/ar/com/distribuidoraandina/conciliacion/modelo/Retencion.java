package ar.com.distribuidoraandina.conciliacion.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Una retención practicada a un proveedor (retenciones_practicadas.csv).
 *
 * @param alicuota    porcentaje: 2.00 significa 2 %
 * @param comprobante la factura sobre la que se retuvo; vacío si el archivo no lo informa
 */
public record Retencion(
		int fila,
		LocalDate fecha,
		String certificado,
		Cuit cuit,
		String razonSocial,
		String impuesto,
		BigDecimal baseImponible,
		BigDecimal alicuota,
		BigDecimal importe,
		Optional<TipoComprobante> tipoComprobante,
		Optional<NumeroComprobante> comprobante) {
}
