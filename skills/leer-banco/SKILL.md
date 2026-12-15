# Skill: leer-banco

**Qué hace:** lee `banco/extracto_bancario.xlsx` (cuenta corriente en pesos y caja de ahorro en dólares), arregla sus problemas de formato y clasifica cada movimiento.

**Recibe:** la ruta del archivo.

**Devuelve:** `ExtractoBancario` con todos los movimientos clasificados, el resultado del control de saldos de cada cuenta y las filas que no se pudieron interpretar.

**Reglas que aplica:**
- **Filas partidas:** una fila sin fecha ni importes continúa el concepto de la fila anterior, y se une tal cual (sin agregar ni quitar espacios).
- Ignora los encabezados repetidos y las filas "SALDO ANTERIOR" / "SALDO TRANSPORTADO" (no son movimientos).
- **Clasifica (R26):** pago a proveedor, devolución de transferencia, impuesto, comisión, sueldos, plazo fijo, servicio, cobro. Solo los pagos a proveedores y las devoluciones siguen a la conciliación.
- **Identifica (R03)** lo que el banco dice de cada pago: CUIT (`TRF INMEDIATA CUIT …`), alias (`PAGO PROVEEDORES …`), nombre truncado (`TRANSF. ENVIADA A …`, `DEB. TRANSF … OP-n`), número de cheque, factura referida (`FC 0001-…` en Referencia), orden de pago y operación devuelta.
- **No decide a qué factura corresponde un pago**: eso lo hace `conciliar-pagos`.

**Control de calidad:** en cada cuenta, saldo inicial + créditos − débitos = saldo final del extracto.
