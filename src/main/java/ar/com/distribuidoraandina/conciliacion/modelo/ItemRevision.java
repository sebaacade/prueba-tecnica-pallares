package ar.com.distribuidoraandina.conciliacion.modelo;

/**
 * Un caso que el sistema no puede resolver con certeza y decide el contador (R99, D12).
 * Va a la hoja "Para revisar".
 */
public record ItemRevision(String tema, String proveedor, String quePasa, String sugerencia) {

	/** El problema está entre el libro y el comprobante del proveedor (pregunta 1). */
	public static final String LIBRO_VS_COMPROBANTE = "Libro vs. comprobante";
	/** El problema está en un movimiento del banco (pregunta 2). */
	public static final String BANCO = "Banco";
	/** El problema está en una retención: cálculo o asignación (R06, R07). */
	public static final String RETENCION = "Retención";
}
