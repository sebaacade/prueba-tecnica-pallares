package ar.com.distribuidoraandina.conciliacion.modelo;

import java.util.List;

/**
 * Todos los movimientos del extracto (cuenta en pesos y en dólares), clasificados.
 *
 * @param controles resultado del control de saldos por cuenta: saldo inicial + créditos − débitos = saldo final
 * @param problemas filas que no se pudieron interpretar
 */
public record ExtractoBancario(List<MovimientoBanco> movimientos, List<String> controles, List<String> problemas) {

	public ExtractoBancario {
		movimientos = List.copyOf(movimientos);
		controles = List.copyOf(controles);
		problemas = List.copyOf(problemas);
	}

	public List<MovimientoBanco> deTipo(TipoMovimiento tipo) {
		return movimientos.stream().filter(m -> m.tipo() == tipo).toList();
	}
}
