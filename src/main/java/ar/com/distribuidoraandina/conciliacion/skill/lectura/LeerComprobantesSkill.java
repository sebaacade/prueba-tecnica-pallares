package ar.com.distribuidoraandina.conciliacion.skill.lectura;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ar.com.distribuidoraandina.conciliacion.lectura.LectorDeFactura;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes.ArchivoSinLeer;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes.ArchivoSinLeer.Motivo;
import ar.com.distribuidoraandina.conciliacion.skill.Skill;

/**
 * Skill leer-comprobantes: lee los PDF con texto de la carpeta facturas/ (sin IA).
 * Los escaneados y las imágenes se devuelven aparte para leer-comprobante-escaneado (D11).
 * Contrato en skills/leer-comprobantes/SKILL.md.
 */
@Component
public class LeerComprobantesSkill implements Skill<Path, Comprobantes> {

	private static final Logger log = LoggerFactory.getLogger(LeerComprobantesSkill.class);

	@Override
	public String nombre() {
		return "leer-comprobantes";
	}

	@Override
	public Comprobantes ejecutar(Path carpeta) {
		List<Comprobante> leidos = new ArrayList<>();
		List<ArchivoSinLeer> sinLeer = new ArrayList<>();
		try (Stream<Path> archivos = Files.list(carpeta)) {
			for (Path archivo : archivos.sorted().toList()) {
				String nombre = archivo.getFileName().toString();
				String extension = nombre.substring(nombre.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
				switch (extension) {
					case "pdf" -> leerPdf(archivo, leidos, sinLeer);
					case "jpg", "jpeg", "png" -> sinLeer.add(new ArchivoSinLeer(nombre, Motivo.ESCANEADO, "es una imagen"));
					default -> log.warn("leer-comprobantes: se ignora {} (no es PDF ni imagen)", nombre);
				}
			}
		}
		catch (IOException e) {
			throw new UncheckedIOException("No se pudo leer la carpeta de comprobantes " + carpeta, e);
		}
		log.info("leer-comprobantes: {} leídos, {} escaneados para la IA, {} ilegibles", leidos.size(),
				sinLeer.stream().filter(s -> s.motivo() == Motivo.ESCANEADO).count(),
				sinLeer.stream().filter(s -> s.motivo() != Motivo.ESCANEADO).count());
		return new Comprobantes(leidos, sinLeer);
	}

	private static boolean tieneImagen(PDDocument pdf) throws IOException {
		for (PDPage pagina : pdf.getPages()) {
			for (COSName nombre : pagina.getResources().getXObjectNames()) {
				if (pagina.getResources().isImageXObject(nombre)) {
					return true;
				}
			}
		}
		return false;
	}

	private static void leerPdf(Path archivo, List<Comprobante> leidos, List<ArchivoSinLeer> sinLeer) {
		String nombre = archivo.getFileName().toString();
		List<String> paginas = new ArrayList<>();
		boolean tieneImagen;
		try (PDDocument pdf = Loader.loadPDF(archivo.toFile())) {
			PDFTextStripper extractor = new PDFTextStripper();
			extractor.setSortByPosition(true);
			for (int i = 1; i <= pdf.getNumberOfPages(); i++) {
				extractor.setStartPage(i);
				extractor.setEndPage(i);
				paginas.add(extractor.getText(pdf).replaceAll("[ \\t]+", " "));
			}
			tieneImagen = tieneImagen(pdf);
		}
		catch (IOException e) {
			// Regla R20: un archivo roto no se adivina.
			sinLeer.add(new ArchivoSinLeer(nombre, Motivo.DANADO, "el archivo está dañado y no se puede abrir"));
			return;
		}
		boolean sinTexto = paginas.stream().allMatch(String::isBlank);
		if (sinTexto && !tieneImagen) {
			// PDFBox "repara" algunos archivos cortados y los abre vacíos: sin texto ni imagen, está dañado (R20).
			sinLeer.add(new ArchivoSinLeer(nombre, Motivo.DANADO, "el archivo está incompleto o dañado: no tiene contenido"));
			return;
		}
		if (sinTexto) {
			sinLeer.add(new ArchivoSinLeer(nombre, Motivo.ESCANEADO, "es un escaneo: no tiene texto"));
			return;
		}
		// Un archivo puede traer varias hojas de un mismo comprobante, o varios comprobantes: se agrupan por número.
		List<StringBuilder> comprobantes = new ArrayList<>();
		String numeroAnterior = null;
		for (String pagina : paginas) {
			String numero = LectorDeFactura.numeroEnPagina(pagina).orElse(numeroAnterior);
			if (comprobantes.isEmpty() || numero == null || !numero.equals(numeroAnterior)) {
				comprobantes.add(new StringBuilder());
			}
			comprobantes.getLast().append(pagina).append('\n');
			numeroAnterior = numero;
		}
		for (StringBuilder texto : comprobantes) {
			try {
				Comprobante leido = LectorDeFactura.leer(nombre, texto.toString());
				if (comprobantes.size() > 1) {
					List<String> avisos = new ArrayList<>(leido.avisos());
					avisos.add("el archivo trae " + comprobantes.size() + " comprobantes distintos");
					leido = new Comprobante(leido.archivo(), leido.tipo(), leido.numero(), leido.fecha(), leido.emisor(),
							leido.razonSocialEmisor(), leido.receptor(), leido.moneda(), leido.tipoDeCambio(), leido.neto(),
							leido.iva(), leido.otrosTributos(), leido.total(), leido.leidoPorIa(), avisos);
				}
				leidos.add(leido);
			}
			catch (RuntimeException e) {
				sinLeer.add(new ArchivoSinLeer(nombre, Motivo.FORMATO_DESCONOCIDO, "no se reconoce el formato: " + e.getMessage()));
			}
		}
	}
}
