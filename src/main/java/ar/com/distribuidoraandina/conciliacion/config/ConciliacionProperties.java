package ar.com.distribuidoraandina.conciliacion.config;

import java.math.BigDecimal;
import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración de la conciliación, leída de {@code application.yml}.
 *
 * @param carpetaDatos  carpeta con los datos de entrada (D15)
 * @param carpetaSalida carpeta donde se escribe el Excel
 * @param tolerancia    diferencia máxima que se considera redondeo (D21, R10)
 */
@ConfigurationProperties(prefix = "conciliacion")
public record ConciliacionProperties(Path carpetaDatos, Path carpetaSalida, BigDecimal tolerancia) {
}
