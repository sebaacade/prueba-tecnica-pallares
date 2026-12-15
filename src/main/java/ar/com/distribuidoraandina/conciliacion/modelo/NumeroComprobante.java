package ar.com.distribuidoraandina.conciliacion.modelo;

/**
 * Punto de venta + número. Normaliza "5-16795", "0001-15785" y "00005-00016795" al mismo valor.
 */
public record NumeroComprobante(int puntoDeVenta, long numero) {

	public NumeroComprobante {
		if (puntoDeVenta < 0 || numero < 0) {
			throw new IllegalArgumentException("Punto de venta y número no pueden ser negativos");
		}
	}

	public static NumeroComprobante desde(String texto) {
		String[] partes = texto.trim().split("-");
		if (partes.length != 2) {
			throw new IllegalArgumentException("Número de comprobante con formato desconocido: '" + texto + "'");
		}
		return new NumeroComprobante(Integer.parseInt(partes[0].trim()), Long.parseLong(partes[1].trim()));
	}

	/** Formato estándar AFIP: 00005-00016795. */
	@Override
	public String toString() {
		return "%05d-%08d".formatted(puntoDeVenta, numero);
	}
}
