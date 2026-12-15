package ar.com.distribuidoraandina.conciliacion.modelo;

import java.util.Locale;

/**
 * Tipo de comprobante: clase (factura, nota de crédito, nota de débito) + letra (A, B, C).
 * El libro escribe lo mismo de varias formas: "FA", "Factura A", "NC A", "ND A", "FB", "FC".
 */
public record TipoComprobante(Clase clase, char letra) {

	public enum Clase {
		FACTURA("Factura", "FA"), NOTA_DE_CREDITO("Nota de crédito", "NC"), NOTA_DE_DEBITO("Nota de débito", "ND");

		private final String nombre;
		private final String sigla;

		Clase(String nombre, String sigla) {
			this.nombre = nombre;
			this.sigla = sigla;
		}

		public String sigla() {
			return sigla;
		}
	}

	public TipoComprobante {
		if ("ABC".indexOf(letra) < 0) {
			throw new IllegalArgumentException("Letra de comprobante inválida: " + letra);
		}
	}

	public static TipoComprobante desde(String texto) {
		String t = texto.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
		char letra = t.charAt(t.length() - 1);
		if (t.startsWith("FACTURA") || t.length() == 2 && t.charAt(0) == 'F') {
			return new TipoComprobante(Clase.FACTURA, letra);
		}
		if (t.startsWith("NC") || t.startsWith("NOTADECREDITO")) {
			return new TipoComprobante(Clase.NOTA_DE_CREDITO, letra);
		}
		if (t.startsWith("ND") || t.startsWith("NOTADEDEBITO")) {
			return new TipoComprobante(Clase.NOTA_DE_DEBITO, letra);
		}
		throw new IllegalArgumentException("Tipo de comprobante desconocido: '" + texto + "'");
	}

	/** Las notas de crédito restan. */
	public boolean resta() {
		return clase == Clase.NOTA_DE_CREDITO;
	}

	/** Formato corto: "FA", "NC A", "FB". */
	@Override
	public String toString() {
		return clase == Clase.FACTURA ? "F" + letra : clase.sigla() + " " + letra;
	}
}
