package ar.com.distribuidoraandina.conciliacion.modelo;

import java.util.List;

/**
 * Todo lo que produce conciliar-compras (pregunta 1).
 *
 * @param paraConciliarPagos comprobantes sin registrar que igual pueden estar pagados; los usa conciliar-pagos
 */
public record ResultadoCompras(
		List<FacturaCompras> facturas,
		List<ComprobanteSinRegistro> sinRegistro,
		List<FacturaLibro> paraConciliarPagos,
		List<ItemRevision> paraRevisar) {

	public ResultadoCompras {
		facturas = List.copyOf(facturas);
		sinRegistro = List.copyOf(sinRegistro);
		paraConciliarPagos = List.copyOf(paraConciliarPagos);
		paraRevisar = List.copyOf(paraRevisar);
	}
}
