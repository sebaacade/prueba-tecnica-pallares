# Skill: generar-excel

**Qué hace:** escribe `salida/conciliacion_<mes>.xlsx`, el Excel para el contador (D18).

**Recibe:** los resultados de `conciliar-compras` y `conciliar-pagos`.

**Devuelve:** la ruta del archivo generado.

**Las 5 hojas:**
1. **Resumen**: cómo leer el Excel, cuánto se debe al cierre y al mes siguiente, cuántos casos hay para revisar y el conteo de estados.
2. **Por proveedor** (pregunta 2): la cuenta corriente de cada proveedor, con una fila de total.
3. **Facturas** (pregunta 1 y estado de pago): una fila por factura, con "¿Coincide con el comprobante?", "¿Está pagada?" y el detalle.
4. **Pagos del banco**: cada débito a proveedores y qué factura paga (dirección inversa, R01).
5. **Para revisar**: la lista de tareas del contador, con una lista desplegable para la decisión.

**Reglas que aplica:**
- Color solo en las columnas de estado. Encabezado fijo y filtros. Montos como números con formato `$`, para que se puedan sumar.
- **Ninguna celda es una fórmula**, y los textos que empiezan con `=`, `+`, `-` o `@` se marcan como texto (D24).
