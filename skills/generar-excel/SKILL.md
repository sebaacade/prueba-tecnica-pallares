# Skill: generar-excel

**Qué hace:** escribe `salida/conciliacion_<mes>.xlsx`, el Excel para el contador (D18).

**Recibe:** los resultados de `conciliar-compras` y `conciliar-pagos`.

**Devuelve:** la ruta del archivo generado.

**Las 5 hojas:**
1. **Resumen**: cómo leer el Excel, el saldo con proveedores al cierre, lo pagado después y lo que queda pendiente, cuántos casos hay para revisar y el conteo de estados.
2. **Por proveedor**: la cuenta corriente de cada proveedor (saldo al inicio + compras − pagos − retenciones = saldo al cierre, y los pagos posteriores), con una fila de total. Las fechas de los encabezados se calculan a partir del mes.
3. **Facturas**: una fila por factura, con "¿Coincide con el comprobante?", "¿Está pagada?" y el detalle.
4. **Pagos del banco**: cada pago a proveedores y qué factura paga (R01).
5. **Para revisar**: los casos que decide el contador, con "Dónde está el problema" (Libro vs. comprobante / Banco / Retención), la sugerencia y una lista desplegable para la decisión (D12).

**Reglas que aplica:**
- Color solo en las columnas de estado. Encabezado fijo y filtros. Montos como números con formato `$`, para que se puedan sumar.
- **Ninguna celda es una fórmula**, y los textos que empiezan con `=`, `+`, `-` o `@` se marcan como texto (D24).
