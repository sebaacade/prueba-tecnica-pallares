package ar.com.distribuidoraandina.conciliacion.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Factura del mes anterior que seguía impaga al cierre (hoja "Pendientes <mes>" del libro).
 * El saldo se calcula (total − pagado a cuenta): en el Excel es una fórmula sin valor guardado.
 */
public record SaldoAnterior(
		int fila,
		LocalDate fecha,
		TipoComprobante tipo,
		NumeroComprobante numero,
		Optional<Cuit> cuit,
		String proveedor,
		BigDecimal total,
		BigDecimal pagadoACuenta) {

	public BigDecimal saldo() {
		return total.subtract(pagadoACuenta);
	}
}
