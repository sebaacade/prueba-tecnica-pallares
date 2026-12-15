package ar.com.distribuidoraandina.conciliacion.modelo;

/**
 * Un caso que el sistema no puede resolver con certeza y decide el contador (R99, D12).
 * Va a la hoja "Para revisar".
 */
public record ItemRevision(String tema, String proveedor, String quePasa, String sugerencia) {
}
