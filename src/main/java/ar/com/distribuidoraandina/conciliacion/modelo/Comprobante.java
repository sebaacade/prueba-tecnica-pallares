package ar.com.distribuidoraandina.conciliacion.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Un comprobante tal como lo emitió el proveedor (leído del PDF o, si es un escaneo, por IA).
 *
 * @param archivo     nombre del archivo (solo para encontrarlo; nunca se usa para identificarlo, R02)
 * @param tipo        vacío si no es un comprobante fiscal (por ejemplo, un remito)
 * @param receptor    CUIT del cliente al que está dirigido (tiene que ser Distribuidora Andina)
 * @param moneda      "ARS", "USD" o "EUR"; los importes están en esa moneda
 * @param neto        cero en Factura B y C, que no discriminan IVA
 * @param leidoPorIa  true si lo leyó el modelo de visión (R23)
 * @param avisos      lo que el lector notó (remito, documento no válido, comprobante asociado…)
 */
public record Comprobante(
		String archivo,
		Optional<TipoComprobante> tipo,
		NumeroComprobante numero,
		LocalDate fecha,
		Cuit emisor,
		String razonSocialEmisor,
		Optional<Cuit> receptor,
		String moneda,
		Optional<BigDecimal> tipoDeCambio,
		BigDecimal neto,
		BigDecimal iva,
		BigDecimal otrosTributos,
		BigDecimal total,
		boolean leidoPorIa,
		List<String> avisos) {

	public Comprobante {
		avisos = List.copyOf(avisos);
	}

	public boolean esComprobanteFiscal() {
		return tipo.isPresent();
	}
}
