package ar.com.distribuidoraandina.conciliacion.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Un comprobante tal como está registrado en el libro de compras, ya normalizado.
 *
 * @param fila    fila del Excel (para que el contador la encuentre)
 * @param cuit    vacío si el libro no lo trae
 * @param avisos  lo que hubo que normalizar o interpretar al leerlo (se muestra en el Detalle)
 */
public record FacturaLibro(
		int fila,
		LocalDate fecha,
		TipoComprobante tipo,
		NumeroComprobante numero,
		Optional<Cuit> cuit,
		String proveedor,
		BigDecimal neto,
		BigDecimal noGravado,
		BigDecimal iva,
		BigDecimal percepciones,
		BigDecimal total,
		String moneda,
		String observaciones,
		List<String> avisos) {

	public FacturaLibro {
		avisos = List.copyOf(avisos);
	}
}
