package ar.com.distribuidoraandina.conciliacion.conciliacion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ar.com.distribuidoraandina.conciliacion.modelo.NumeroComprobante;
import ar.com.distribuidoraandina.conciliacion.modelo.Origen;
import ar.com.distribuidoraandina.conciliacion.modelo.Proveedor;
import ar.com.distribuidoraandina.conciliacion.modelo.TipoComprobante;

/**
 * Una factura (o nota de crédito, o saldo de octubre) mientras se le van aplicando pagos,
 * retenciones y notas de crédito. Es interna a conciliar-pagos; afuera se publica como FacturaPagos.
 */
class Deuda {

	/** Algo que cancela (o, en una NC, consume) parte de la deuda. */
	record Aplicacion(LocalDate fecha, Clase clase, BigDecimal importe, String descripcion) {
		enum Clase { PAGO, RETENCION, NOTA_DE_CREDITO }
	}

	final Origen origen;
	final int fila;
	final LocalDate fecha;
	final TipoComprobante tipo;
	final NumeroComprobante numero;
	final Optional<Proveedor> proveedor;
	final String nombreEnLibro;
	final BigDecimal importe;
	final BigDecimal neto;
	/** Neto + no gravado + IVA + percepciones: sirve para detectar un total mal tipeado (R04). */
	final BigDecimal sumaDeComponentes;
	/** Importe en dólares, si la factura es en USD (R24). */
	final Optional<BigDecimal> importeEnDolares;
	/** Total según el comprobante del proveedor, si se encontró y difiere del libro (R04). */
	Optional<BigDecimal> totalSegunComprobante = Optional.empty();
	final List<Aplicacion> aplicaciones = new ArrayList<>();
	final List<String> aclaraciones = new ArrayList<>();
	final List<String> problemas = new ArrayList<>();
	boolean esDuplicado;

	Deuda(Origen origen, int fila, LocalDate fecha, TipoComprobante tipo, NumeroComprobante numero,
			Optional<Proveedor> proveedor, String nombreEnLibro, BigDecimal importe, BigDecimal neto,
			BigDecimal sumaDeComponentes, Optional<BigDecimal> importeEnDolares) {
		this.origen = origen;
		this.fila = fila;
		this.fecha = fecha;
		this.tipo = tipo;
		this.numero = numero;
		this.proveedor = proveedor;
		this.nombreEnLibro = nombreEnLibro;
		this.importe = importe;
		this.neto = neto;
		this.sumaDeComponentes = sumaDeComponentes;
		this.importeEnDolares = importeEnDolares;
	}

	BigDecimal saldo() {
		return saldoHasta(LocalDate.MAX);
	}

	BigDecimal saldoHasta(LocalDate fecha) {
		BigDecimal aplicado = aplicaciones.stream().filter(a -> !a.fecha().isAfter(fecha))
				.map(Aplicacion::importe).reduce(BigDecimal.ZERO, BigDecimal::add);
		return importe.subtract(aplicado);
	}

	boolean esNotaDeCredito() {
		return tipo.resta();
	}

	boolean esDe(Proveedor otro) {
		return proveedor.filter(p -> p.cuit().equals(otro.cuit())).isPresent();
	}

	String nombre() {
		return proveedor.map(Proveedor::razonSocial).orElse(nombreEnLibro);
	}

	/** "FA 00001-00013556". */
	String etiqueta() {
		return tipo + " " + numero;
	}

	/** "FA 13556": forma corta para los textos del Excel. */
	String etiquetaCorta() {
		return tipo + " " + numero.numero();
	}
}
