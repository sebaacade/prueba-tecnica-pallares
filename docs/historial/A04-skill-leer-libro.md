# A04: Skill leer-libro ✅

**Objetivo:** leer `libro_compras.xlsx` y devolver datos limpios y normalizados.

**Lee antes:** `../03-DATOS.md` § 1.

**Entrada:** ruta del xlsx. **Salida:** comprobantes de noviembre, pendientes de octubre, padrón de proveedores, cotizaciones USD.

**Casos difíciles que tiene que cubrir:**
- Encabezado en la fila 5; ignorar títulos y filas de SUBTOTAL/TOTAL.
- Fechas: fecha real, texto `yyyy-mm-dd` y texto `dd/mm/yyyy` (`11/05/2026` → 5 de noviembre: el libro es de noviembre).
- Totales como texto: `$ 1.917.992,75`, `(537.611,37)` → negativo.
- Tipo: `FA`/`Factura A` → A; `NC A`; `ND A`; `FB`; `FC`.
- CUIT sin guiones → normalizado; CUIT vacío → se completa desde el padrón **solo si** el nombre identifica a un único proveedor, y se marca como deducido (nunca en silencio).
- Número corto `5-16795` → `00005-00016795`.
- **No** deduplicar acá: el duplicado de Alquileres lo reporta conciliar-compras.
- Montos en `BigDecimal`.
- Pendientes Octubre: la columna Saldo es una fórmula sin valor guardado → calcular Total − Pagado a cuenta.

**Tests:** normalización de cada formato de fecha, monto, tipo, CUIT y número con los ejemplos reales; cantidad de comprobantes leídos; que el total de "TOTAL NOVIEMBRE" coincida con la suma leída (control cruzado).

**Terminada cuando:** tests verdes + `skills/leer-libro/SKILL.md`.

**Resultado (2026-12-15):** `LeerLibroSkill` + modelo (`FacturaLibro`, `SaldoOctubre`, `Proveedor`, `Cotizacion`, `Cuit`, `TipoComprobante`, `NumeroComprobante`) + utilidades (`Montos`, `Fechas`, `CeldasExcel`). Lee 63 comprobantes, 32 saldos de octubre, 30 proveedores y 46 cotizaciones, sin problemas. La suma leída da exacto el TOTAL del libro (146.389.011,45).

**Cambio respecto del plan:**
- El CUIT vacío **no** se completa acá (la skill solo lee); lo resuelve `conciliar-compras` con el padrón.
- Se descartó validar el dígito verificador del CUIT (D25).
