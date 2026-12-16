package ar.com.distribuidoraandina.conciliacion.modelo;

/** Respuesta a "¿Coincide con el comprobante?" (D13, docs/04-ARQUITECTURA.md § Estados). */
public enum EstadoComprobante {
	COINCIDE("✅ Coincide"),
	COINCIDE_CON_ACLARACION("🟡 Coincide, con aclaración"),
	NO_COINCIDE("🔴 No coincide"),
	NO_ESTA_EN_EL_LIBRO("🔴 No está en el libro"),
	FALTA_COMPROBANTE("⚫ Falta el comprobante"),
	NO_SE_REGISTRA("— No se registra");

	private final String texto;

	EstadoComprobante(String texto) {
		this.texto = texto;
	}

	public String texto() {
		return texto;
	}
}
