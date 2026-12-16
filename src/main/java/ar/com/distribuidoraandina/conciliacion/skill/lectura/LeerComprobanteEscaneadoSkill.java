package ar.com.distribuidoraandina.conciliacion.skill.lectura;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.Base64ImageSource;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.ImageBlockParam;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.TextBlock;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes.ArchivoSinLeer;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes.ArchivoSinLeer.Motivo;
import ar.com.distribuidoraandina.conciliacion.modelo.Cuit;
import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.TipoComprobante;
import ar.com.distribuidoraandina.conciliacion.skill.Skill;

/**
 * Skill leer-comprobante-escaneado: lee con IA (visión) los escaneos sin texto (D11).
 * Sin ANTHROPIC_API_KEY no hace nada y los escaneos quedan para revisión manual (D05).
 * Contrato y prompt en skills/leer-comprobante-escaneado/SKILL.md.
 */
@Component
public class LeerComprobanteEscaneadoSkill implements Skill<LeerComprobanteEscaneadoSkill.Entrada, Comprobantes> {

	private static final Logger log = LoggerFactory.getLogger(LeerComprobanteEscaneadoSkill.class);
	private static final Path PROMPT = Path.of("skills/leer-comprobante-escaneado/SKILL.md");
	private static final int LADO_MAXIMO = 1600;

	public record Entrada(Comprobantes comprobantes, Path carpeta) {
	}

	private final String modelo;

	public LeerComprobanteEscaneadoSkill(ConciliacionProperties propiedades) {
		this.modelo = propiedades.modeloIa();
	}

	@Override
	public String nombre() {
		return "leer-comprobante-escaneado";
	}

	@Override
	public Comprobantes ejecutar(Entrada entrada) {
		List<ArchivoSinLeer> escaneados = entrada.comprobantes().sinLeer().stream().filter(s -> s.motivo() == Motivo.ESCANEADO).toList();
		String clave = System.getenv("ANTHROPIC_API_KEY");
		if (escaneados.isEmpty() || clave == null || clave.isBlank()) {
			if (!escaneados.isEmpty()) {
				log.info("leer-comprobante-escaneado: sin ANTHROPIC_API_KEY; los {} escaneados quedan para revisión manual (D05)", escaneados.size());
			}
			return entrada.comprobantes();
		}
		String prompt = prompt();
		AnthropicClient cliente = AnthropicOkHttpClient.fromEnv();
		List<Comprobante> leidos = new ArrayList<>(entrada.comprobantes().leidos());
		List<ArchivoSinLeer> sinLeer = new ArrayList<>(entrada.comprobantes().sinLeer().stream().filter(s -> s.motivo() != Motivo.ESCANEADO).toList());
		for (ArchivoSinLeer escaneo : escaneados) {
			try {
				String json = consultar(cliente, prompt, imagen(entrada.carpeta().resolve(escaneo.archivo())));
				leidos.add(validar(escaneo.archivo(), json));
				log.info("leer-comprobante-escaneado: {} leído", escaneo.archivo());
			}
			catch (RuntimeException | IOException e) {
				// Regla R23: si la lectura no es confiable, queda para revisión manual. Nunca se adivina.
				sinLeer.add(new ArchivoSinLeer(escaneo.archivo(), Motivo.ESCANEADO, "es un escaneo y la lectura automática no fue confiable: " + e.getMessage()));
				log.warn("leer-comprobante-escaneado: {} no se pudo leer: {}", escaneo.archivo(), e.getMessage());
			}
		}
		return new Comprobantes(leidos, sinLeer);
	}

	private String consultar(AnthropicClient cliente, String prompt, byte[] png) {
		MessageCreateParams pedido = MessageCreateParams.builder()
				.model(modelo)
				.maxTokens(4000)
				.addUserMessageOfContentBlockParams(List.of(
						ContentBlockParam.ofImage(ImageBlockParam.builder().source(Base64ImageSource.builder()
								.mediaType(Base64ImageSource.MediaType.IMAGE_PNG)
								.data(Base64.getEncoder().encodeToString(png)).build()).build()),
						ContentBlockParam.ofText(prompt)))
				.build();
		Message respuesta = cliente.messages().create(pedido);
		if (respuesta.stopReason().filter(r -> r.equals(StopReason.REFUSAL) || r.equals(StopReason.MAX_TOKENS)).isPresent()) {
			throw new IllegalStateException("la IA no completó la respuesta (" + respuesta.stopReason().get() + ")");
		}
		return respuesta.content().stream().flatMap(b -> b.text().stream()).map(TextBlock::text)
				.reduce("", String::concat);
	}

	/** Regla R23: lo que devuelve la IA se acepta solo si está completo y los importes cierran. */
	static Comprobante validar(String archivo, String respuesta) {
		JsonNode json;
		try {
			String limpio = respuesta.substring(respuesta.indexOf('{'), respuesta.lastIndexOf('}') + 1);
			json = new ObjectMapper().readTree(limpio);
		}
		catch (IOException | RuntimeException e) {
			throw new IllegalArgumentException("la respuesta no es un JSON válido");
		}
		String tipo = texto(json, "tipo");
		if (tipo.equals("REMITO") || tipo.equals("OTRO")) {
			throw new IllegalArgumentException("no es un comprobante fiscal (" + tipo + ")");
		}
		BigDecimal neto = importe(json, "neto");
		BigDecimal iva = importe(json, "iva");
		BigDecimal otros = importe(json, "otros_tributos");
		BigDecimal total = importe(json, "total");
		TipoComprobante tipoComprobante = TipoComprobante.desde(tipo);
		if (tipoComprobante.letra() == 'A' && neto.add(iva).add(otros).subtract(total).abs().compareTo(BigDecimal.ONE) >= 0) {
			throw new IllegalArgumentException("los importes leídos no cierran: neto + IVA + otros ≠ total");
		}
		String receptor = json.path("cuit_receptor").isNull() ? null : json.path("cuit_receptor").asText();
		return new Comprobante(archivo, Optional.of(tipoComprobante),
				new NumeroComprobante(json.path("punto_de_venta").asInt(), json.path("numero").asLong()),
				LocalDate.parse(texto(json, "fecha")),
				Cuit.desde(texto(json, "cuit_emisor")).orElseThrow(),
				texto(json, "razon_social_emisor"),
				Cuit.desde(receptor),
				texto(json, "moneda"), Optional.empty(), neto, iva, otros, total, true,
				List.of("leído por IA de un escaneo (R23)"));
	}

	private static String texto(JsonNode json, String campo) {
		JsonNode valor = json.path(campo);
		if (valor.isMissingNode() || valor.isNull() || valor.asText().isBlank()) {
			throw new IllegalArgumentException("la IA no pudo leer el campo " + campo);
		}
		return valor.asText().trim();
	}

	private static BigDecimal importe(JsonNode json, String campo) {
		JsonNode valor = json.path(campo);
		if (valor.isMissingNode() || valor.isNull()) {
			throw new IllegalArgumentException("la IA no pudo leer el campo " + campo);
		}
		return new BigDecimal(valor.asText()).setScale(2, RoundingMode.HALF_UP);
	}

	/** Convierte el PDF escaneado (primera página) o la foto en un PNG de tamaño razonable. */
	private static byte[] imagen(Path archivo) throws IOException {
		BufferedImage imagen;
		if (archivo.toString().toLowerCase().endsWith(".pdf")) {
			try (PDDocument pdf = Loader.loadPDF(archivo.toFile())) {
				imagen = new PDFRenderer(pdf).renderImageWithDPI(0, 150);
			}
		}
		else {
			imagen = ImageIO.read(archivo.toFile());
		}
		double escala = Math.min(1.0, (double) LADO_MAXIMO / Math.max(imagen.getWidth(), imagen.getHeight()));
		if (escala < 1.0) {
			int ancho = (int) (imagen.getWidth() * escala);
			int alto = (int) (imagen.getHeight() * escala);
			BufferedImage chica = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = chica.createGraphics();
			g.drawImage(imagen, 0, 0, ancho, alto, null);
			g.dispose();
			imagen = chica;
		}
		ByteArrayOutputStream salida = new ByteArrayOutputStream();
		ImageIO.write(imagen, "png", salida);
		return salida.toByteArray();
	}

	/** El prompt es la sección "## Prompt" del SKILL.md (D10). */
	private static String prompt() {
		try {
			String skill = Files.readString(PROMPT);
			return skill.substring(skill.indexOf("## Prompt") + "## Prompt".length()).trim();
		}
		catch (IOException e) {
			throw new UncheckedIOException("No se encontró el prompt en " + PROMPT, e);
		}
	}
}
