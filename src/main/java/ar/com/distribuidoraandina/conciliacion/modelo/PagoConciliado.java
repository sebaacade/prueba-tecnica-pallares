package ar.com.distribuidoraandina.conciliacion.modelo;

/**
 * Un movimiento del banco y a qué factura(s) se asignó (dirección banco → factura, R01).
 *
 * @param proveedor nombre del padrón, o vacío si no se identificó
 * @param paga      comprobantes que cancela, por ejemplo "FA 00004-00016291, FA 00004-00001505"
 * @param estado    texto corto con emoji: "✅", "🟡 …", "🔴 …", "— No cuenta"
 */
public record PagoConciliado(MovimientoBanco movimiento, String proveedor, String paga, String estado, String detalle) {
}
