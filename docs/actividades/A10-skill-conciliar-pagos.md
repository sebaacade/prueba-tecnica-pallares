# A10: Skill conciliar-pagos (pregunta 2) ✅

**Objetivo:** pregunta 2. Aplicar R03, R05 a R15 y R24 a R26 de `../06-REGLAS-DE-CONCILIACION.md`, en las dos direcciones (R01), y asignar el estado "¿Está pagada?" a cada factura de noviembre y cada saldo de octubre.

**Lee antes:** `../03-DATOS.md` § 6 (casi todos los casos verificados son de esta skill).

**Regla central:** `pagado + retenciones + NC aplicadas = total` (± tolerancia, P2).

**Estrategia de cruce (de más segura a menos segura):**
1. Referencia `FC <nro>` en el banco → factura exacta.
2. Proveedor identificado (CUIT / alias / nombre truncado) + monto exacto de una factura.
3. Mismo proveedor + monto igual a la **suma de varias facturas** (C06, C08) o a factura − NC (C07, C09) o a total − retenciones (C01 a C04).
4. Pagos parciales que suman el total (C05, C12).
5. Cheques sin nombre: monto exacto contra facturas pendientes (C17, C18) → "Con observación".
6. Sin match → "Movimientos sin factura".

**Casos que tiene que resolver:** C01 a C23. Además: transferencia rechazada (C15) que no cuenta como pago; pago duplicado (C14) → "Pago a revisar"; diferencias de centavos y de $100 (C19 a C21, según P2); pagos en USD (C23); retención sin número (C03).

**Pendiente:** investigar los movimientos de P6.

**Tests:** uno por caso C01 a C23.

**Terminada cuando:** tests verdes + `skills/conciliar-pagos/SKILL.md`.

**Resultado (2026-12-15):** `ConciliarPagosSkill` + `MotorDePagos` + `Padron`. De 87 movimientos: 79 asignados a facturas (incluye 2 cheques por monto exacto y 2 pagos en USD), 2 que no cuentan (transferencia rechazada y su devolución), 1 duplicado y 4 sin factura (P6, D27). La cuenta corriente de Ferretería da exacto la verificada a mano. Umbral pago de menos / parcial: D26.
