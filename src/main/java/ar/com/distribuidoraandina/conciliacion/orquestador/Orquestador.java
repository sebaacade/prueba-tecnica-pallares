package ar.com.distribuidoraandina.conciliacion.orquestador;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;

/**
 * Orquestador determinístico (D08): llama a las skills siempre en el mismo orden
 * y le pasa a cada una lo que devolvió la anterior. No tiene lógica de negocio.
 *
 * <p>Las skills se van conectando acá a medida que se construyen (A04 a A11).
 */
@Component
public class Orquestador implements CommandLineRunner {

	private static final Logger log = LoggerFactory.getLogger(Orquestador.class);

	private final ConciliacionProperties propiedades;

	public Orquestador(ConciliacionProperties propiedades) {
		this.propiedades = propiedades;
	}

	@Override
	public void run(String... args) {
		log.info("Conciliación de compras y pagos");
		log.info("Datos de entrada: {}", propiedades.carpetaDatos().toAbsolutePath());
		log.info("Salida:           {}", propiedades.carpetaSalida().toAbsolutePath());
		// Las skills se agregan en las actividades A04 a A12.
		log.info("Fin.");
	}
}
