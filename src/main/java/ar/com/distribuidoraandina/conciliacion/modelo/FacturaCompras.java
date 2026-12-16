package ar.com.distribuidoraandina.conciliacion.modelo;

/**
 * Resultado de la pregunta 1 para un registro del libro.
 *
 * @param fila    fila del libro (une este resultado con el de conciliar-pagos)
 * @param archivo archivo del comprobante encontrado, o vacío
 */
public record FacturaCompras(int fila, EstadoComprobante estado, String detalle, String archivo) {
}
