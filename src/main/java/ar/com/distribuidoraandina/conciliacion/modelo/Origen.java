package ar.com.distribuidoraandina.conciliacion.modelo;

/** De dónde sale cada deuda que se concilia contra el banco. */
public enum Origen {
	/** Factura del mes anterior que seguía impaga al empezar el mes (hoja "Pendientes ..." del libro). */
	MES_ANTERIOR,
	/** Factura registrada en el libro del mes que se cierra. */
	LIBRO,
	/** Comprobante del mes que llegó pero no está en el libro (R21). */
	SIN_REGISTRAR,
	/** Comprobante posterior al cierre: puede explicar un pago, pero no es deuda del mes. */
	MES_SIGUIENTE
}
