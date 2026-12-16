# A07: Skill leer-comprobantes (PDF con texto) ✅

**Objetivo:** extraer de cada PDF con texto: emisor (CUIT, razón social), tipo y código, punto de venta, número, fecha, neto, IVA (por alícuota), otros tributos, total, moneda y tipo de cambio.

**Lee antes:** `../03-DATOS.md` § 2.

**Casos difíciles:**
- Dos formatos de PDF: AFIP estándar y uno simple (montos sin separador de miles: `728148,07`).
- **El CUIT del emisor es el primero; el segundo es el de Distribuidora Andina** (receptor).
- Multipágina: el total está en la última hoja; ignorar las líneas "Transporte".
- Varias alícuotas de IVA (FA 19317).
- Factura B: no hay IVA discriminado.
- Moneda USD y "Tipo de cambio" en la factura.
- **Identificar por contenido, nunca por nombre de archivo** (`papelera_del_sur_FA_dic.pdf` es de Transportes del Litoral).
- PDF sin texto → derivar a A08. PDF roto → registrar "ilegible" y seguir.

**Tests:** un caso por formato; multipágina (Ferretería 16662); multi-alícuota; USD; el archivo con nombre engañoso; el PDF roto no corta el proceso.

**Terminada cuando:** tests verdes + `skills/leer-comprobantes/SKILL.md`.

**Resultado (2026-12-15):** `LeerComprobantesSkill` + `LectorDeFactura`. 59 comprobantes leídos (un archivo trae 2), 7 escaneados para la IA y 1 dañado.

**Hallazgos nuevos (no estaban en el relevamiento A01):**
- **Envases FA 0003-00012605**: el comprobante tiene percepción IIBB Santa Fe $21.762,40 que el libro no registró. Total real 1.075.062,59 = pago del 09/12 (explica un movimiento de P6).
- **Telecomunicaciones Pampa FA 0003-00001597** del **01/12** por 409.623,71 = pago del 16/12 (explica otro de P6). Es de diciembre: no va en el libro de noviembre.
- **Agencia Lumen FA 0002-00002674** está a nombre de **otra empresa** (Distribuidora Andes S.R.L., CUIT 30-50193653-3).
- **FIR_23502.pdf** es un **remito** ("documento no válido como factura"), no una factura.
- **transportes_andinos_nov.pdf** trae 2 facturas (11285 y 20220).
- **papelera_factura.pdf** es una copia de la FA 0004-00016291.
- **Servicios Informáticos FA 8951**: la propia factura no suma (neto + IVA = 1.062.920,91; total impreso 1.063.020,91). Lo pagado coincide con neto + IVA.
- **Catering Oeste FA 5345**: comprobante 845.994,75 vs. libro 845.994,73 (2 centavos).
