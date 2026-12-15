package ar.com.distribuidoraandina.conciliacion.modelo;

import java.util.Optional;

/** Un proveedor del padrón (hoja "Proveedores"). */
public record Proveedor(Cuit cuit, String razonSocial, String condicionIva, String monedaHabitual, Optional<String> aliasCbu) {
}
