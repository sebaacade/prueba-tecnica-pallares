package ar.com.distribuidoraandina.conciliacion.config;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.YearMonth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración de la conciliación, leída de {@code application.yml}.
 *
 * @param carpetaDatos  carpeta con los datos de entrada (D15)
 * @param carpetaSalida carpeta donde se escribe el Excel
 * @param mesDeCierre   mes que se cierra, formato "2026-11"
 * @param tolerancia    diferencia máxima que se considera redondeo (D21, R10)
 * @param cuitEmpresa   CUIT de la empresa: los comprobantes tienen que estar a su nombre
 */
@ConfigurationProperties(prefix = "conciliacion")
public record ConciliacionProperties(Path carpetaDatos, Path carpetaSalida, String mesDeCierre, BigDecimal tolerancia,
		String cuitEmpresa) {

	public YearMonth periodo() {
		return YearMonth.parse(mesDeCierre);
	}
}
