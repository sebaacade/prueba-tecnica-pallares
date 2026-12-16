# Skill: conciliar-pagos

**Qué hace:** responde la **pregunta 2**: qué facturas están pagadas y cuánto se le debe a cada proveedor.

**Recibe:** el libro, el extracto, las retenciones y los comprobantes que llegaron pero no están en el libro (también pueden estar pagados).

**Devuelve:** `ResultadoPagos`:
- el estado "¿Está pagada?" de cada factura del mes y cada saldo del mes anterior, con el detalle;
- cada pago del banco con las facturas que cancela;
- la cuenta corriente de cada proveedor al cierre y al mes siguiente;
- los casos "Para revisar".

**Cómo cruza un pago (de lo más seguro a lo menos seguro):**
1. Identifica al proveedor (R03): CUIT → alias → nombre truncado. Un cheque no identifica a nadie (R11).
2. Si el banco indica la factura (`FC …` en Referencia), usa esa.
3. Busca la factura, o la **combinación** de facturas y notas de crédito, que suma exacto lo pagado (R05, R08), ± tolerancia (R10). Si hay más de una posible → Para revisar.
4. Total del libro mal tipeado: lo pagado es neto + IVA (R04).
5. Pago de una factura ya cancelada → probable duplicado (R13).
6. Casi el total (diferencia < 1 %) → "se pagó de menos" (R10). Con referencia y menos plata → pago parcial (R09).
7. Si nada coincide → "Pago sin factura" (R25). **Nunca adivina (R99).**

**Además:**
- Retenciones: verifica el cálculo (R06); si no dicen la factura, la asigna por la base (R07).
- Notas de crédito: si anulan exacto una factura, se aplican a esa factura.
- Transferencias rechazadas: el débito y la devolución no cuentan (R12).
- Pagos en dólares: se comparan en dólares (R24).
- Corte: el estado al cierre usa solo los pagos hasta el último día del mes; los posteriores se informan aparte (R14).
