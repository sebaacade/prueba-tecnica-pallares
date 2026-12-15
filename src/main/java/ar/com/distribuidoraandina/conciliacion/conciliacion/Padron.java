package ar.com.distribuidoraandina.conciliacion.conciliacion;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import ar.com.distribuidoraandina.conciliacion.modelo.Cuit;
import ar.com.distribuidoraandina.conciliacion.modelo.Proveedor;

/**
 * Busca proveedores en el padrón por CUIT, alias o nombre (R03, R17).
 *
 * <p>El nombre se compara palabra por palabra, sin acentos ni puntuación, y cada palabra buscada
 * puede ser el comienzo de una palabra del padrón. Así "ALQUILERES IND. OE" (truncado por el banco)
 * encuentra "ALQUILERES INDUSTRIALES OESTE S.A.", y "Agencia Lumen" encuentra "AGENCIA CREATIVA LUMEN S.R.L.".
 */
public class Padron {

	private final List<Proveedor> proveedores;

	public Padron(List<Proveedor> proveedores) {
		this.proveedores = List.copyOf(proveedores);
	}

	public Optional<Proveedor> porCuit(Cuit cuit) {
		return proveedores.stream().filter(p -> p.cuit().equals(cuit)).findFirst();
	}

	public Optional<Proveedor> porAlias(String alias) {
		return proveedores.stream().filter(p -> p.aliasCbu().filter(alias::equalsIgnoreCase).isPresent()).findFirst();
	}

	/** Todos los proveedores cuyo nombre coincide. Si hay más de uno, quien llama decide (R99). */
	public List<Proveedor> porNombre(String nombre) {
		String[] buscado = palabras(nombre);
		if (buscado.length == 0) {
			return List.of();
		}
		return proveedores.stream().filter(p -> coincide(buscado, palabras(p.razonSocial()))).toList();
	}

	/** Identifica el proveedor de una factura del libro: por CUIT y, si no está en el padrón, por nombre. */
	public Optional<Proveedor> deFactura(Optional<Cuit> cuit, String nombre) {
		Optional<Proveedor> porCuit = cuit.flatMap(this::porCuit);
		if (porCuit.isPresent()) {
			return porCuit;
		}
		List<Proveedor> candidatos = porNombre(nombre);
		return candidatos.size() == 1 ? Optional.of(candidatos.getFirst()) : Optional.empty();
	}

	public List<Proveedor> todos() {
		return proveedores;
	}

	private static boolean coincide(String[] buscado, String[] candidato) {
		if (candidato.length == 0 || !candidato[0].startsWith(buscado[0])) {
			return false;
		}
		int j = 1;
		for (int i = 1; i < buscado.length; i++) {
			while (j < candidato.length && !candidato[j].startsWith(buscado[i])) {
				j++;
			}
			if (j == candidato.length) {
				return false;
			}
			j++;
		}
		return true;
	}

	static String[] palabras(String texto) {
		String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		String limpio = sinAcentos.toUpperCase(Locale.ROOT).replace(".", "").replaceAll("[^A-Z0-9 ]", " ").trim();
		return limpio.isEmpty() ? new String[0] : Arrays.stream(limpio.split("\\s+")).toArray(String[]::new);
	}
}
