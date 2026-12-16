package ar.com.distribuidoraandina.conciliacion.orquestador;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.modelo.Comprobantes;
import ar.com.distribuidoraandina.conciliacion.modelo.ExtractoBancario;
import ar.com.distribuidoraandina.conciliacion.modelo.LibroCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.ResultadoCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.ResultadoPagos;
import ar.com.distribuidoraandina.conciliacion.modelo.Retencion;
import ar.com.distribuidoraandina.conciliacion.skill.conciliacion.ConciliarComprasSkill;
import ar.com.distribuidoraandina.conciliacion.skill.conciliacion.ConciliarPagosSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerBancoSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerComprobanteEscaneadoSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerComprobantesSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerLibroSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerRetencionesSkill;
import ar.com.distribuidoraandina.conciliacion.skill.salida.GenerarExcelSkill;

import java.util.List;

/**
 * Orquestador determinístico (D08): llama a las skills siempre en el mismo orden
 * y le pasa a cada una lo que devolvió la anterior. No tiene lógica de negocio.
 *
 * <pre>
 * leer-libro ─┐
 * leer-banco ─┤
 * leer-retenciones ─┤
 * leer-comprobantes → leer-comprobante-escaneado ─┤
 *                     conciliar-compras (pregunta 1) → conciliar-pagos (pregunta 2) → generar-excel
 * </pre>
 *
 * Se desactiva con {@code conciliacion.ejecutar=false} (lo usan los tests).
 */
@Component
@ConditionalOnProperty(name = "conciliacion.ejecutar", havingValue = "true", matchIfMissing = true)
public class Orquestador implements CommandLineRunner {

	private static final Logger log = LoggerFactory.getLogger(Orquestador.class);

	private final ConciliacionProperties propiedades;
	private final LeerLibroSkill leerLibro;
	private final LeerBancoSkill leerBanco;
	private final LeerRetencionesSkill leerRetenciones;
	private final LeerComprobantesSkill leerComprobantes;
	private final LeerComprobanteEscaneadoSkill leerEscaneados;
	private final ConciliarComprasSkill conciliarCompras;
	private final ConciliarPagosSkill conciliarPagos;
	private final GenerarExcelSkill generarExcel;

	public Orquestador(ConciliacionProperties propiedades, LeerLibroSkill leerLibro, LeerBancoSkill leerBanco,
			LeerRetencionesSkill leerRetenciones, LeerComprobantesSkill leerComprobantes,
			LeerComprobanteEscaneadoSkill leerEscaneados, ConciliarComprasSkill conciliarCompras,
			ConciliarPagosSkill conciliarPagos, GenerarExcelSkill generarExcel) {
		this.propiedades = propiedades;
		this.leerLibro = leerLibro;
		this.leerBanco = leerBanco;
		this.leerRetenciones = leerRetenciones;
		this.leerComprobantes = leerComprobantes;
		this.leerEscaneados = leerEscaneados;
		this.conciliarCompras = conciliarCompras;
		this.conciliarPagos = conciliarPagos;
		this.generarExcel = generarExcel;
	}

	@Override
	public void run(String... args) {
		Path datos = propiedades.carpetaDatos();
		log.info("Conciliación de compras y pagos ({})", propiedades.mesDeCierre());
		log.info("Datos de entrada: {}", datos.toAbsolutePath());

		LibroCompras libro = leerLibro.ejecutar(datos.resolve("libro_compras.xlsx"));
		ExtractoBancario extracto = leerBanco.ejecutar(datos.resolve("banco/extracto_bancario.xlsx"));
		List<Retencion> retenciones = leerRetenciones.ejecutar(datos.resolve("retenciones_practicadas.csv"));
		Comprobantes comprobantes = leerEscaneados.ejecutar(new LeerComprobanteEscaneadoSkill.Entrada(
				leerComprobantes.ejecutar(datos.resolve("facturas")), datos.resolve("facturas")));

		ResultadoCompras compras = conciliarCompras.ejecutar(new ConciliarComprasSkill.Entrada(libro, comprobantes));
		ResultadoPagos pagos = conciliarPagos.ejecutar(new ConciliarPagosSkill.Entrada(
				libro, extracto, retenciones, compras.paraConciliarPagos(), comprobantes.leidos()));

		Path excel = generarExcel.ejecutar(new GenerarExcelSkill.Entrada(compras, pagos));
		log.info("Listo. Excel generado en {}", excel.toAbsolutePath());
	}
}
