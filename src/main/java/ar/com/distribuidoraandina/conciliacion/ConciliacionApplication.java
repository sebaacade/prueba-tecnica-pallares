package ar.com.distribuidoraandina.conciliacion;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Punto de entrada. Arranca Spring, que crea las skills y el orquestador,
 * y ejecuta la conciliación una vez (proceso batch, D14).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class ConciliacionApplication {

	public static void main(String[] args) {
		System.exit(SpringApplication.exit(SpringApplication.run(ConciliacionApplication.class, args)));
	}
}
