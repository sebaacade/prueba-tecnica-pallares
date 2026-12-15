package ar.com.distribuidoraandina.conciliacion.modelo;

/** Clasificación de un movimiento bancario (R26: solo los pagos a proveedores entran en la conciliación). */
public enum TipoMovimiento {
	/** Transferencia, débito o cheque que puede ser un pago a un proveedor. */
	PAGO_A_PROVEEDOR,
	/** Devolución de una transferencia rechazada (R12). */
	DEVOLUCION_DE_TRANSFERENCIA,
	IMPUESTO,
	COMISION,
	SUELDOS,
	PLAZO_FIJO,
	SERVICIO,
	/** Cobros de clientes: no son parte del problema. */
	COBRO,
	OTRO
}
