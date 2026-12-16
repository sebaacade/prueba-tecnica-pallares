package ar.com.distribuidoraandina.conciliacion.skill.lectura;

import static ar.com.distribuidoraandina.conciliacion.lectura.CeldasExcel.columnas;
import static ar.com.distribuidoraandina.conciliacion.lectura.CeldasExcel.filaDeEncabezado;
import static ar.com.distribuidoraandina.conciliacion.lectura.CeldasExcel.texto;
import static ar.com.distribuidoraandina.conciliacion.lectura.CeldasExcel.valor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.lectura.Fechas;
import ar.com.distribuidoraandina.conciliacion.lectura.Montos;
import ar.com.distribuidoraandina.conciliacion.modelo.Cotizacion;
import ar.com.distribuidoraandina.conciliacion.modelo.Cuit;
import ar.com.distribuidoraandina.conciliacion.modelo.FacturaLibro;
import ar.com.distribuidoraandina.conciliacion.modelo.LibroCompras;
import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.Proveedor;
import ar.com.distribuidoraandina.conciliacion.modelo.SaldoAnterior;
import ar.com.distribuidoraandina.conciliacion.modelo.TipoComprobante;
import ar.com.distribuidoraandina.conciliacion.skill.Skill;

/**
 * Skill leer-libro: lee libro_compras.xlsx y devuelve sus 4 hojas normalizadas.
 * Contrato en skills/leer-libro/SKILL.md.
 */
@Component
public class LeerLibroSkill implements Skill<Path, LibroCompras> {

	private static final Logger log = LoggerFactory.getLogger(LeerLibroSkill.class);
	private static final Locale ES = Locale.forLanguageTag("es-AR");

	private final YearMonth periodo;

	public LeerLibroSkill(ConciliacionProperties propiedades) {
		this.periodo = propiedades.periodo();
	}

	@Override
	public String nombre() {
		return "leer-libro";
	}

	@Override
	public LibroCompras ejecutar(Path archivo) {
		try (Workbook libro = WorkbookFactory.create(archivo.toFile(), null, true)) {
			List<String> problemas = new ArrayList<>();
			List<FacturaLibro> facturas = new ArrayList<>();
			BigDecimal totalInformado = leerFacturas(hoja(libro, nombreMes(periodo)), facturas, problemas);
			List<SaldoAnterior> saldos = leerSaldosAnteriores(hoja(libro, "Pendientes " + nombreMes(periodo.minusMonths(1))), problemas);
			List<Proveedor> proveedores = leerProveedores(hoja(libro, "Proveedores"), problemas);
			List<Cotizacion> cotizaciones = leerCotizaciones(hoja(libro, "Cotizaciones"), problemas);
			log.info("leer-libro: {} comprobantes, {} saldos anteriores, {} proveedores, {} cotizaciones, {} problemas",
					facturas.size(), saldos.size(), proveedores.size(), cotizaciones.size(), problemas.size());
			return new LibroCompras(facturas, saldos, proveedores, cotizaciones, totalInformado, problemas);
		}
		catch (IOException e) {
			throw new UncheckedIOException("No se pudo leer el libro de compras " + archivo, e);
		}
	}

	/** Lee la hoja del mes. Devuelve el "TOTAL" que informa el propio libro (para control). */
	private BigDecimal leerFacturas(Sheet hoja, List<FacturaLibro> facturas, List<String> problemas) {
		int encabezado = filaDeEncabezado(hoja, "Fecha");
		Map<String, Integer> col = columnas(hoja.getRow(encabezado));
		BigDecimal totalInformado = null;
		for (int i = encabezado + 1; i <= hoja.getLastRowNum(); i++) {
			Row fila = hoja.getRow(i);
			String proveedor = texto(fila, col.get("proveedor"));
			if (valor(fila, col.get("fecha")) == null) {
				// Filas sin fecha: subtotales, total o vacías. Se guarda el total para el control cruzado.
				if (proveedor != null && proveedor.toUpperCase(ES).startsWith("TOTAL")) {
					totalInformado = Montos.desde(valor(fila, col.get("total")));
				}
				continue;
			}
			try {
				List<String> avisos = new ArrayList<>();
				Fechas.FechaLeida fecha = Fechas.desde(valor(fila, col.get("fecha")), periodo);
				fecha.aviso().ifPresent(avisos::add);
				String textoCuit = texto(fila, col.get("cuit"));
				Optional<Cuit> cuit = Cuit.desde(textoCuit);
				if (cuit.isEmpty()) {
					avisos.add("el libro no tiene CUIT");
				}
				else if (!textoCuit.contains("-")) {
					avisos.add("el CUIT venía sin guiones");
				}
				Object total = valor(fila, col.get("total"));
				if (total instanceof String) {
					avisos.add("el total venía como texto ('" + total + "')");
				}
				facturas.add(new FacturaLibro(i + 1, fecha.fecha(),
						TipoComprobante.desde(texto(fila, col.get("tipo cbte"))),
						NumeroComprobante.desde(texto(fila, col.get("nro comprobante"))),
						cuit, proveedor,
						Montos.desde(valor(fila, col.get("neto gravado"))),
						Montos.desde(valor(fila, col.get("no gravado / exento"))),
						Montos.desde(valor(fila, col.get("iva"))),
						Montos.desde(valor(fila, col.get("percepciones"))),
						Montos.desde(total),
						Optional.ofNullable(texto(fila, col.get("moneda"))).orElse("ARS"),
						texto(fila, col.get("observaciones")),
						avisos));
			}
			catch (RuntimeException e) {
				problemas.add("Hoja " + hoja.getSheetName() + ", fila " + (i + 1) + ": " + e.getMessage());
			}
		}
		return totalInformado;
	}

	private List<SaldoAnterior> leerSaldosAnteriores(Sheet hoja, List<String> problemas) {
		int encabezado = filaDeEncabezado(hoja, "Fecha");
		Map<String, Integer> col = columnas(hoja.getRow(encabezado));
		List<SaldoAnterior> saldos = new ArrayList<>();
		for (int i = encabezado + 1; i <= hoja.getLastRowNum(); i++) {
			Row fila = hoja.getRow(i);
			if (valor(fila, col.get("fecha")) == null) {
				continue;
			}
			try {
				// La columna "Saldo" es una fórmula sin valor guardado: se calcula (SaldoAnterior.saldo()).
				saldos.add(new SaldoAnterior(i + 1,
						Fechas.desde(valor(fila, col.get("fecha")), periodo.minusMonths(1)).fecha(),
						TipoComprobante.desde(texto(fila, col.get("tipo"))),
						NumeroComprobante.desde(texto(fila, col.get("nro comprobante"))),
						Cuit.desde(texto(fila, col.get("cuit"))),
						texto(fila, col.get("proveedor")),
						Montos.desde(valor(fila, col.get("total"))),
						Montos.desde(valor(fila, col.get("pagado a cuenta")))));
			}
			catch (RuntimeException e) {
				problemas.add("Hoja " + hoja.getSheetName() + ", fila " + (i + 1) + ": " + e.getMessage());
			}
		}
		return saldos;
	}

	private List<Proveedor> leerProveedores(Sheet hoja, List<String> problemas) {
		int encabezado = filaDeEncabezado(hoja, "CUIT");
		Map<String, Integer> col = columnas(hoja.getRow(encabezado));
		List<Proveedor> proveedores = new ArrayList<>();
		for (int i = encabezado + 1; i <= hoja.getLastRowNum(); i++) {
			Row fila = hoja.getRow(i);
			Optional<Cuit> cuit = Cuit.desde(texto(fila, col.get("cuit")));
			if (cuit.isEmpty()) {
				continue;
			}
			proveedores.add(new Proveedor(cuit.get(),
					texto(fila, col.get("razón social")),
					texto(fila, col.get("condición iva")),
					texto(fila, col.get("moneda habitual")),
					Optional.ofNullable(texto(fila, col.get("alias cbu")))));
		}
		return proveedores;
	}

	private List<Cotizacion> leerCotizaciones(Sheet hoja, List<String> problemas) {
		int encabezado = filaDeEncabezado(hoja, "Fecha");
		Map<String, Integer> col = columnas(hoja.getRow(encabezado));
		List<Cotizacion> cotizaciones = new ArrayList<>();
		for (int i = encabezado + 1; i <= hoja.getLastRowNum(); i++) {
			Row fila = hoja.getRow(i);
			Object fecha = valor(fila, col.get("fecha"));
			if (fecha == null) {
				continue;
			}
			LocalDate dia = Fechas.desde(fecha, periodo).fecha();
			cotizaciones.add(new Cotizacion(dia,
					Montos.desde(valor(fila, col.get("comprador"))),
					Montos.desde(valor(fila, col.get("vendedor")))));
		}
		return cotizaciones;
	}

	private static Sheet hoja(Workbook libro, String nombre) {
		for (Sheet hoja : libro) {
			if (hoja.getSheetName().equalsIgnoreCase(nombre)) {
				return hoja;
			}
		}
		throw new IllegalStateException("El libro de compras no tiene la hoja '" + nombre + "'");
	}

	/** "Noviembre" para 2026-11. */
	private static String nombreMes(YearMonth mes) {
		String nombre = mes.getMonth().getDisplayName(TextStyle.FULL, ES);
		return nombre.substring(0, 1).toUpperCase(ES) + nombre.substring(1);
	}
}
