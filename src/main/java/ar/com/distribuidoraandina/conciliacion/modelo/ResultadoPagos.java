package ar.com.distribuidoraandina.conciliacion.modelo;

import java.util.List;

/** Todo lo que produce conciliar-pagos (pregunta 2). */
public record ResultadoPagos(
		List<FacturaPagos> facturas,
		List<PagoConciliado> pagos,
		List<CuentaCorriente> cuentas,
		List<ItemRevision> paraRevisar) {

	public ResultadoPagos {
		facturas = List.copyOf(facturas);
		pagos = List.copyOf(pagos);
		cuentas = List.copyOf(cuentas);
		paraRevisar = List.copyOf(paraRevisar);
	}
}
