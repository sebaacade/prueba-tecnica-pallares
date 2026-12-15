package ar.com.distribuidoraandina.conciliacion.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Cotización del dólar BNA tipo divisa de un día. */
public record Cotizacion(LocalDate fecha, BigDecimal comprador, BigDecimal vendedor) {
}
