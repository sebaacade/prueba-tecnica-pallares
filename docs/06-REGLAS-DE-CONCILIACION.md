# 06: Reglas de conciliación

> **Catálogo único de reglas.** Cada regla tiene un ID que aparece en cuatro lugares:
> 1. acá (qué verifica y por qué),
> 2. en el código (`// Regla R05` en el método que la aplica),
> 3. en el test JUnit (`void C01_R05_pagoNetoDeRetenciones_Ferreteria()`),
> 4. **en el Excel**, en la columna "Detalle" ("… (R05)").
>
> Así cualquier fila del Excel se puede seguir hasta su regla, su código y su test (**trazabilidad**, D19).
> Si se agrega o cambia una regla: actualizar este archivo, el `SKILL.md` de la skill que la aplica y su test, en el mismo commit.

## Principios

| ID | Regla |
|---|---|
| **R00** | **Conciliar = comparar dos fuentes que deberían decir lo mismo y explicar cada diferencia.** Ninguna diferencia queda sin explicación: o la explica el sistema, o va a "Para revisar". |
| **R01** | **Toda conciliación es en las dos direcciones.** Libro → comprobante (¿está respaldado?) y comprobante → libro (¿está registrado?). Factura → banco (¿se pagó?) y banco → factura (¿a qué corresponde este pago?). |
| **R99** | **Red de seguridad: lo que no se reconoce con certeza va a "Para revisar". Nunca se adivina.** Un caso imprevisto nunca se concilia mal; como mucho, lo decide el contador. |

## Identificación

| ID | Regla | Ejemplo |
|---|---|---|
| **R02** | Un comprobante se identifica por **CUIT emisor + tipo + punto de venta + número**, normalizados. Nunca por el nombre del archivo ni solo por el número. | 0002-00024155 es de Plásticos y de Textil: son dos facturas distintas. `papelera_del_sur_FA_dic.pdf` es de Transportes del Litoral. |
| **R03** | El proveedor de un pago del banco se identifica, en este orden: **CUIT** en el concepto → **alias CBU** → **nombre truncado** (contra el padrón; si coincide con más de un proveedor → R99) → **cheque**: sin proveedor, ver R11. | "TRF INMEDIATA CUIT 30539970005" → Papelera del Sur. |
| **R17** | **CUIT conocido**: el CUIT tiene que existir en el padrón de proveedores. Si no existe, se busca el proveedor por nombre y se sugiere el CUIT del padrón. (No se usa el dígito verificador: ver D25.) | Laboratorio: 30-60668276-0 en el libro; el padrón dice 30-60368276-0. |

## Pregunta 1: libro vs. comprobantes

| ID | Regla | Si cumple | Si no cumple | Ejemplo |
|---|---|---|---|---|
| **R04** | Libro y comprobante coinciden en CUIT, tipo, número, fecha, neto, IVA y total. | ✅ Coincide | 🔴 No coincide (el Detalle dice qué campo) | Seguridad Integral: libro 1.736.775,51 vs. comprobante 1.376.775,51 |
| **R18** | El tipo de comprobante corresponde a la condición del proveedor. Una **Factura B a un Responsable Inscripto no da derecho a computar IVA**. | ✅ | 🔴 No coincide | Química FB 7535: el libro computa IVA 165.095,23 |
| **R19** | Un comprobante se registra **una sola vez**. | ✅ | 🔴 No coincide: registro duplicado | Alquileres FA 21242, dos veces |
| **R20** | Todo registro del libro tiene su comprobante legible. | ✅ | ⚫ Falta el comprobante / ilegible | `Factura A 0004-00022981.pdf` está roto |
| **R21** | Todo comprobante recibido está en el libro (R01, dirección inversa). | ✅ | 🔴 No está en el libro | Limpieza Total FA 15880 |
| **R22** | El comprobante corresponde al período que se cierra. | ✅ | 🟡 Coincide, con aclaración: "es de octubre, no de noviembre" | Mant. Edilicio FA 1719 (28/10) |
| **R16** | **Moneda extranjera**: el tipo de cambio usado es el BNA vendedor del día (o del día hábil anterior) o el que indica la factura. Si no hay cotización disponible, no se puede verificar. | ✅ / 🟡 con aclaración | 🔴 si el TC no corresponde | Instrumental Europeo (EUR): sin cotización → 🟡 "TC no verificable" |
| **R23** | Lo que lee la IA de un escaneo se acepta solo si vino completo y neto + IVA + otros = total. Después se compara con el libro como cualquier comprobante (R04, R17), y el Detalle aclara que lo leyó la IA. | 🟡 Coincide, con aclaración | ⚫ Falta el comprobante (queda para revisión manual) | Los 7 escaneos |

## Pregunta 2: pagos

| ID | Regla | Si cumple | Si no cumple | Ejemplo |
|---|---|---|---|---|
| **R05** | Una factura está pagada cuando **pagos + retenciones + notas de crédito aplicadas = total** (± R10). | ✅ Pagada | ver R09 | Ferretería 13556: 1.371.142,32 + 40.842,53 = 1.411.984,85 |
| **R06** | **La retención está bien calculada**: retenido = base × alícuota, y la base = neto de la factura indicada. | ✅ (se usa en R05) | 🔴 Revisar pago | 1.166.929,63 × 2 % = 23.338,59 ✓ (las 8 filas cierran) |
| **R07** | Una retención **sin número de comprobante** se asigna si su base coincide con el neto de **una única** factura de ese proveedor. | 🟡 con aclaración | R99 | Climatización: base 1.002.018,95 = neto de la FA 20644 |
| **R08** | Un pago puede cubrir **varias facturas** del mismo proveedor, si el monto es la suma exacta de facturas pendientes. Si hay más de una combinación posible → R99. | ✅ | R99 | Papelera 16/11: 6.213.947,73 = 3 facturas |
| **R09** | Los **pagos parciales** se acumulan. Si no llegan al total, la factura queda 🟠 Pagada en parte, con su saldo. | ✅ si completan | 🟠 Pagada en parte | Química 6312: 60 % + 40 % |
| **R10** | **Tolerancia**: diferencia menor a $1 → 🟡 "con aclaración: redondeo". Desde $1 → 🔴 Revisar pago. | 🟡 | 🔴 | Plásticos: dif. $0,30 → 🟡. Serv. Informáticos: dif. $100 → 🔴 |
| **R11** | **Cheque sin destinatario**: se asigna por monto exacto solo si hay **una única** factura pendiente con ese monto. | 🟡 "confirmar: el cheque no dice a quién" | R99 | Cheque 16/11 1.878.460,85 → Distrib. Eléctrica FA 15563 |
| **R12** | **Transferencia rechazada**: el débito y su devolución se cancelan entre sí; no cuentan como pago. | (se ignoran ambos) | — | Telecom 30/11, devuelta el 01/12 |
| **R13** | **Pago duplicado**: un pago que coincide con una factura **ya cancelada** del mismo proveedor. | — | 🔴 Revisar pago: "probable duplicado" | Mant. Edilicio: 1.482.310,55 el 15/12 y el 21/12 |
| **R14** | **Corte al cierre (30/11)**: el estado al cierre usa solo pagos hasta el 30/11. Los posteriores se informan aparte (D06). | 🟡 Pagada después del cierre | ⬜ Sin pagar | Transportes Andinos 17671: pagada el 01/12 |
| **R15** | **Saldos del mes anterior**: los pagos se buscan contra las facturas del mes **y** contra los saldos pendientes del mes anterior (Total − Pagado a cuenta). | según R05/R09 | | Ferretería: pagos del 03/11 y 10/11 cancelan octubre |
| **R24** | **Pagos en otra moneda**: se concilian en esa moneda, contra la cuenta en esa moneda. | ✅ | R99 | Nubesoft: USD 1.785,96 y 1.461,68 desde la Caja de Ahorro USD |
| **R25** | **Débito a proveedor sin factura**: todo débito identificado como pago a proveedor tiene que terminar asignado a alguna factura (R01, dirección inversa). | ✅ | 🔴 "Pago sin factura" | CUIT 30628599205, 17/11, 696.406 |
| **R26** | Los débitos que **no son pagos a proveedores** (impuestos, comisiones, sueldos, plazo fijo, servicios) se excluyen y se cuentan en el log, sin mostrarse en el Excel. | | | "IMP. LEY 25413", "PAGO HABERES" |
