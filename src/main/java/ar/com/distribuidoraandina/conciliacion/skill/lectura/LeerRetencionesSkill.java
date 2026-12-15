package ar.com.distribuidoraandina.conciliacion.skill.lectura;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ar.com.distribuidoraandina.conciliacion.lectura.Montos;
import ar.com.distribuidoraandina.conciliacion.modelo.Cuit;
import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.Retencion;
import ar.com.distribuidoraandina.conciliacion.modelo.TipoComprobante;
import ar.com.distribuidoraandina.conciliacion.skill.Skill;

/**
 * Skill leer-retenciones: lee retenciones_practicadas.csv (Latin-1, separado por ";", coma decimal).
 * Contrato en skills/leer-retenciones/SKILL.md.
 */
@Component
public class LeerRetencionesSkill implements Skill<Path, List<Retencion>> {

	private static final Logger log = LoggerFactory.getLogger(LeerRetencionesSkill.class);
	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

	@Override
	public String nombre() {
		return "leer-retenciones";
	}

	@Override
	public List<Retencion> ejecutar(Path archivo) {
		List<String> lineas;
		try {
			// El archivo NO está en UTF-8: leído como UTF-8, "Razón" aparece como "Raz�n".
			lineas = Files.readAllLines(archivo, StandardCharsets.ISO_8859_1);
		}
		catch (IOException e) {
			throw new UncheckedIOException("No se pudo leer el archivo de retenciones " + archivo, e);
		}
		List<Retencion> retenciones = new ArrayList<>();
		for (int i = 1; i < lineas.size(); i++) { // la línea 0 es el encabezado
			String linea = lineas.get(i);
			if (linea.isBlank()) {
				continue;
			}
			// -1: conserva la última columna aunque venga vacía (retenciones sin comprobante, R07)
			String[] c = linea.split(";", -1);
			Optional<String> comprobante = Optional.of(c[8].trim()).filter(s -> !s.isEmpty());
			retenciones.add(new Retencion(i + 1,
					LocalDate.parse(c[0].trim(), FECHA),
					c[1].trim(),
					Cuit.desde(c[2]).orElseThrow(),
					c[3].trim(),
					c[4].trim(),
					Montos.desdeTexto(c[5]),
					Montos.desdeTexto(c[6]),
					Montos.desdeTexto(c[7]),
					comprobante.map(s -> TipoComprobante.desde(s.split(" ")[0])),
					comprobante.map(s -> NumeroComprobante.desde(s.split(" ")[1]))));
		}
		log.info("leer-retenciones: {} retenciones, {} sin comprobante", retenciones.size(),
				retenciones.stream().filter(r -> r.comprobante().isEmpty()).count());
		return retenciones;
	}
}
