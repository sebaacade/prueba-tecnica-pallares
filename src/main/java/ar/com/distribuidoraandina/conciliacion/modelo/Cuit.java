package ar.com.distribuidoraandina.conciliacion.modelo;

import java.util.Objects;
import java.util.Optional;

/**
 * CUIT normalizado: siempre 11 dígitos, sin guiones.
 * Acepta "30-63380612-9" o "30633806129".
 *
 * <p>No se valida el dígito verificador: los CUITs de los datos son ficticios y casi ninguno
 * lo cumple (2 de 32). Ver D25 en DECISIONES.md.
 */
public record Cuit(String digitos) {

	public Cuit {
		Objects.requireNonNull(digitos, "digitos");
		if (!digitos.matches("\\d{11}")) {
			throw new IllegalArgumentException("Un CUIT tiene 11 dígitos: '" + digitos + "'");
		}
	}

	/** Crea un CUIT desde un texto con o sin guiones. Vacío si el texto es nulo o está en blanco. */
	public static Optional<Cuit> desde(String texto) {
		if (texto == null || texto.isBlank()) {
			return Optional.empty();
		}
		return Optional.of(new Cuit(texto.replaceAll("[^0-9]", "")));
	}

	/** Formato con guiones: 30-63380612-9. */
	@Override
	public String toString() {
		return digitos.substring(0, 2) + "-" + digitos.substring(2, 10) + "-" + digitos.substring(10);
	}
}
