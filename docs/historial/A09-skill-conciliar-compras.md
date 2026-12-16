# A09: Skill conciliar-compras (pregunta 1) ✅

**Objetivo:** pregunta 1. Aplicar R02, R04, R16 a R23 de `../06-REGLAS-DE-CONCILIACION.md`, **en las dos direcciones** (R01), y asignar el estado "¿Coincide con el comprobante?".

**Clave de cruce:** CUIT + tipo + punto de venta + número.

**Tiene que detectar:**
- Diferencias de neto, IVA o total (Seguridad Integral: dígitos invertidos, C11).
- CUIT mal tipeado (Laboratorio 30-60668276-0): no está en el padrón → sugerir el del padrón por nombre del proveedor (R17).
- Registro duplicado (Alquileres 21242, C22).
- Factura B computando IVA (Química 7535).
- Comprobante de octubre registrado en noviembre (Mant. Edilicio 1719).
- Comprobantes sin registrar en el libro (Limpieza Total 15880, C16).
- Libro sin comprobante (o comprobante ilegible).
- Moneda: verificar el TC usado contra la hoja Cotizaciones; si es EUR, informar que no se puede verificar.

**Tests:** un test por cada caso de arriba, con los datos reales.

**Terminada cuando:** tests verdes + `skills/conciliar-compras/SKILL.md`.

**Resultado (2026-12-15):** `ConciliarComprasSkill`. De 63 registros: 42 coinciden, 6 coinciden con aclaración, 7 no coinciden y 8 sin comprobante (los 7 escaneados y el PDF dañado). Hallazgo nuevo: Transportes del Litoral FA 19672 está en el libro con punto de venta 0003; el comprobante dice 0002. Con los comprobantes, 2 de los 4 pagos de P6 quedan explicados (Envases y Telecom); quedan 2 (CUIT 30628599205 y cheque 18022617).
