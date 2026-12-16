package ar.com.distribuidoraandina.conciliacion.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Path;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

class ConciliacionPropertiesTest {

	@Nested
	@SpringBootTest(properties = "conciliacion.ejecutar=false")
	class ValoresPorDefecto {

		@Autowired
		private ConciliacionProperties propiedades;

		@Test
		void usaLaCarpetaDataYSalidaPorDefecto() {
			assertThat(propiedades.carpetaDatos()).isEqualTo(Path.of("data"));
			assertThat(propiedades.carpetaSalida()).isEqualTo(Path.of("salida"));
		}

		@Test
		void laToleranciaEsUnPeso() {
			assertThat(propiedades.tolerancia()).isEqualByComparingTo(BigDecimal.ONE);
		}

		@Test
		void losArchivosYElModeloDeIaVienenDeLaConfiguracion() {
			assertThat(propiedades.archivos()).isEqualTo(ConciliacionProperties.ARCHIVOS_DEL_ENUNCIADO);
			assertThat(propiedades.libro()).isEqualTo(Path.of("data/libro_compras.xlsx"));
			assertThat(propiedades.modeloIa()).isEqualTo("claude-opus-5-5");
		}
	}

	@Nested
	@SpringBootTest(args = "--datos=/otra/carpeta", properties = "conciliacion.ejecutar=false")
	class ConArgumentoDatos {

		@Autowired
		private ConciliacionProperties propiedades;

		@Test
		void elArgumentoDatosCambiaLaCarpetaDeEntrada() {
			assertThat(propiedades.carpetaDatos()).isEqualTo(Path.of("/otra/carpeta"));
		}
	}
}
