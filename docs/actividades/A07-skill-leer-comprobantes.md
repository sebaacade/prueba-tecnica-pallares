# A07: Skill leer-comprobantes (PDF con texto) ⬜

**Objetivo:** extraer de cada PDF con texto: emisor (CUIT, razón social), tipo y código, punto de venta, número, fecha, neto, IVA (por alícuota), otros tributos, total, moneda y tipo de cambio.

**Lee antes:** `../03-DATOS.md` § 2.

**Trampas:**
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
