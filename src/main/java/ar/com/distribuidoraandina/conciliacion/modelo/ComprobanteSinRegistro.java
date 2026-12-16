package ar.com.distribuidoraandina.conciliacion.modelo;

/**
 * Un comprobante recibido que no corresponde a ningún registro del libro (R21, dirección inversa).
 * Puede faltar registrarlo, o no corresponder (remito, otra empresa, otro mes, copia).
 */
public record ComprobanteSinRegistro(Comprobante comprobante, String proveedor, EstadoComprobante estado, String detalle) {
}
