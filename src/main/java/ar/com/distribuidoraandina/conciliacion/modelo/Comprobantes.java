package ar.com.distribuidoraandina.conciliacion.modelo;

import java.util.List;

/**
 * Resultado de leer la carpeta de comprobantes.
 *
 * @param leidos    los que se pudieron leer
 * @param sinLeer   los que no: escaneados sin texto, imágenes o archivos dañados, con el motivo
 */
public record Comprobantes(List<Comprobante> leidos, List<ArchivoSinLeer> sinLeer) {

	public record ArchivoSinLeer(String archivo, Motivo motivo, String detalle) {
		public enum Motivo { ESCANEADO, DANADO, FORMATO_DESCONOCIDO }
	}

	public Comprobantes {
		leidos = List.copyOf(leidos);
		sinLeer = List.copyOf(sinLeer);
	}
}
