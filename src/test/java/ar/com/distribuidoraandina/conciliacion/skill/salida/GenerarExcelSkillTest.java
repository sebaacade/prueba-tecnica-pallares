package ar.com.distribuidoraandina.conciliacion.skill.salida;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ar.com.distribuidoraandina.conciliacion.config.ConciliacionProperties;
import ar.com.distribuidoraandina.conciliacion.skill.conciliacion.ConciliarComprasSkill;
import ar.com.distribuidoraandina.conciliacion.skill.conciliacion.ConciliarPagosSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerBancoSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerComprobantesSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerLibroSkill;
import ar.com.distribuidoraandina.conciliacion.skill.lectura.LeerRetencionesSkill;

/** Genera el Excel con los datos reales y revisa su estructura (D18) y su seguridad (D24). */
class GenerarExcelSkillTest {

	@TempDir
	static Path salida;
	private static Workbook excel;

	@BeforeAll
	static void generar() throws Exception {
		var p = new ConciliacionProperties(Path.of("data"), salida, "2026-11", BigDecimal.ONE, "30-63380612-9");
		var libro = new LeerLibroSkill(p).ejecutar(Path.of("data/libro_compras.xlsx"));
		var comprobantes = new LeerComprobantesSkill().ejecutar(Path.of("data/facturas"));
		var compras = new ConciliarComprasSkill(p).ejecutar(new ConciliarComprasSkill.Entrada(libro, comprobantes));
		var pagos = new ConciliarPagosSkill(p).ejecutar(new ConciliarPagosSkill.Entrada(libro,
				new LeerBancoSkill(p).ejecutar(Path.of("data/banco/extracto_bancario.xlsx")),
				new LeerRetencionesSkill().ejecutar(Path.of("data/retenciones_practicadas.csv")),
				compras.paraConciliarPagos(), comprobantes.leidos()));
		Path archivo = new GenerarExcelSkill(p).ejecutar(new GenerarExcelSkill.Entrada(compras, pagos));
		excel = WorkbookFactory.create(archivo.toFile());
	}

	@Test
	void tieneLasCincoHojasEnOrden() {
		assertThat(List.of(0, 1, 2, 3, 4)).extracting(i -> excel.getSheetName(i))
				.containsExactly("Resumen", "Por proveedor", "Facturas", "Pagos del banco", "Para revisar");
	}

	@Test
	void porProveedorFerreteriaCierraConLaCuentaHechaAMano() {
		Row ferreteria = buscar(excel.getSheet("Por proveedor"), "FERRETER");
		assertThat(ferreteria.getCell(5).getNumericCellValue()).isEqualTo(2731547.92);
		assertThat(ferreteria.getCell(7).getNumericCellValue()).isEqualTo(0.0);
	}

	@Test
	void paraRevisarTieneLaListaDesplegableDeDecision() {
		assertThat(excel.getSheet("Para revisar").getDataValidations()).isNotEmpty();
	}

	@Test
	void D24_ningunaCeldaEsUnaFormula() {
		for (Sheet hoja : excel) {
			for (Row fila : hoja) {
				for (Cell celda : fila) {
					assertThat(celda.getCellType()).isNotEqualTo(CellType.FORMULA);
				}
			}
		}
	}

	private static Row buscar(Sheet hoja, String inicio) {
		for (Row fila : hoja) {
			if (fila.getCell(0) != null && fila.getCell(0).getCellType() == CellType.STRING
					&& fila.getCell(0).getStringCellValue().startsWith(inicio)) {
				return fila;
			}
		}
		throw new AssertionError("No está " + inicio);
	}
}
