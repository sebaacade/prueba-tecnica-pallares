package ar.com.distribuidoraandina.conciliacion.modelo;

/** Respuesta a "¿Está pagada?" para cada factura (D13, docs/04-ARQUITECTURA.md § Estados). */
public enum EstadoPago {
	PAGADA("✅ Pagada"),
	PAGADA_CON_ACLARACION("🟡 Pagada, con aclaración"),
	PAGADA_DESPUES_DEL_CIERRE("🟡 Pagada después del cierre"),
	PAGADA_EN_PARTE("🟠 Pagada en parte"),
	SIN_PAGAR("⬜ Sin pagar"),
	REVISAR("🔴 Revisar pago"),
	NC_APLICADA("✅ Nota de crédito aplicada"),
	NC_SIN_APLICAR("⬜ Nota de crédito sin aplicar");

	private final String texto;

	EstadoPago(String texto) {
		this.texto = texto;
	}

	public String texto() {
		return texto;
	}
}
