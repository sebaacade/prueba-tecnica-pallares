package ar.com.distribuidoraandina.conciliacion.config;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.YearMonth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

/**
 * Configuración de la conciliación, leída de {@code application.yml}. Nada de esto está fijo en el código.
 *
 * @param carpetaDatos  carpeta con los datos de entrada (D15)
 * @param carpetaSalida carpeta donde se escribe el Excel
 * @param mesDeCierre   mes que se cierra, formato "2026-11"
 * @param tolerancia    diferencia máxima que se considera redondeo (D21, R10)
 * @param cuitEmpresa   CUIT de la empresa: los comprobantes tienen que estar a su nombre
 * @param nombreEmpresa nombre de la empresa, para los textos del Excel
 * @param archivos      nombres de los archivos de entrada, relativos a la carpeta de datos
 * @param modeloIa      modelo de Claude que lee los comprobantes escaneados (D11)
 */
@ConfigurationProperties(prefix = "conciliacion")
public record ConciliacionProperties(Path carpetaDatos, Path carpetaSalida, String mesDeCierre, BigDecimal tolerancia,
		String cuitEmpresa, String nombreEmpresa, Archivos archivos, String modeloIa) {

	/** Los nombres de archivo que trae el enunciado. */
	public static final Archivos ARCHIVOS_DEL_ENUNCIADO = new Archivos("libro_compras.xlsx", "banco/extracto_bancario.xlsx",
			"retenciones_practicadas.csv", "facturas");

	public record Archivos(String libro, String banco, String retenciones, String comprobantes) {
	}

	@ConstructorBinding
	public ConciliacionProperties {
	}

	/** Atajo para los tests: los archivos del enunciado y el modelo por defecto. */
	public ConciliacionProperties(Path carpetaDatos, Path carpetaSalida, String mesDeCierre, BigDecimal tolerancia, String cuitEmpresa) {
		this(carpetaDatos, carpetaSalida, mesDeCierre, tolerancia, cuitEmpresa, "Distribuidora Andina S.A.", ARCHIVOS_DEL_ENUNCIADO, "claude-opus-5-5");
	}

	public YearMonth periodo() {
		return YearMonth.parse(mesDeCierre);
	}

	public Path libro() {
		return carpetaDatos.resolve(archivos.libro());
	}

	public Path banco() {
		return carpetaDatos.resolve(archivos.banco());
	}

	public Path retenciones() {
		return carpetaDatos.resolve(archivos.retenciones());
	}

	public Path comprobantes() {
		return carpetaDatos.resolve(archivos.comprobantes());
	}
}
