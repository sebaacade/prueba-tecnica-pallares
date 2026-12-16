package ar.com.distribuidoraandina.conciliacion.modelo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Todo lo que trae libro_compras.xlsx, ya normalizado.
 *
 * @param totalInformado el "TOTAL" que trae el propio libro, para control cruzado
 * @param problemas      filas que no se pudieron interpretar (no se descartan en silencio)
 */
public record LibroCompras(
		List<FacturaLibro> facturas,
		List<SaldoAnterior> saldosAnteriores,
		List<Proveedor> proveedores,
		List<Cotizacion> cotizaciones,
		BigDecimal totalInformado,
		List<String> problemas) {

	public LibroCompras {
		facturas = List.copyOf(facturas);
		saldosAnteriores = List.copyOf(saldosAnteriores);
		proveedores = List.copyOf(proveedores);
		cotizaciones = List.copyOf(cotizaciones);
		problemas = List.copyOf(problemas);
	}

	/** Suma de los totales leídos (las notas de crédito ya vienen en negativo). */
	public BigDecimal totalLeido() {
		return facturas.stream().map(FacturaLibro::total).reduce(BigDecimal.ZERO, BigDecimal::add);
	}
}
