# 03: Los datos y sus casos difíciles

> Estudio de los datos de entrada, hecho **antes de programar**: qué trae cada archivo, en qué formato y qué errores o casos difíciles tiene. Todo lo que dice este documento se comprobó con un script.
> Sirve para entender por qué el código hace lo que hace, y para modificarlo sin romper nada: los casos de la sección 6 son tests automáticos.
> La sección 7 agrega lo que apareció después, al leer los comprobantes uno por uno.

## Inventario

```
data/
├── facturas/                      66 archivos: 65 PDF + 1 JPG
├── libro_compras.xlsx             4 hojas
├── banco/extracto_bancario.xlsx   2 hojas (nov + dic)
└── retenciones_practicadas.csv    8 retenciones
```

---

## 1. `libro_compras.xlsx`

### Hoja "Noviembre": el libro IVA Compras (~63 comprobantes)
- Las primeras 3 filas son títulos (celdas combinadas) y la 4 está vacía. **El encabezado está en la fila 5.**
- Columnas: Fecha, Tipo Cbte, Nro Comprobante, CUIT, Proveedor, Neto Gravado, No Gravado/Exento, IVA, Percepciones, Total, Moneda, Observaciones.
- Hay **filas de subtotal** ("SUBTOTAL 1RA QUINCENA", "TOTAL NOVIEMBRE") que hay que ignorar.

**Problemas de formato:**
| Caso | Ejemplo |
|---|---|
| Fechas mezcladas: fecha real, texto ISO, texto dd/mm | `2026-11-04`, `11/05/2026` (¿5 de noviembre o 11 de mayo? Por contexto, 05/11), `10/11/2026` |
| Total como texto | `$ 1.917.992,75`, `(537.611,37)` (paréntesis = negativo) |
| Tipo de comprobante con distintos nombres | `FA`, `Factura A`, `NC A`, `ND A`, `FB`, `FC` |
| CUIT sin guiones | `30648006923`, `30762856489` |
| CUIT vacío | Telecomunicaciones Pampa FA 0002-00011530 |
| Número de comprobante corto | `0001-15785`, `5-16795` → normalizar a `PPPPP-NNNNNNNN` |
| Nombres de proveedor distintos al padrón | "FERRETERIA IND. ROSARIO SA" vs. "FERRETERÍA INDUSTRIAL ROSARIO S.A." → **cruzar por CUIT, no por nombre** |
| Comprobante de fecha de octubre en el libro de noviembre | Mant. Edilicio Sur FA 0005-00001719 (28/10) |

**Problemas de contenido:**
| Caso | Detalle |
|---|---|
| **Registro duplicado** | Alquileres Ind. Oeste FA 0003-00021242 aparece 2 veces (13/11) |
| **Mismo número, distinto proveedor** | 0002-00024155 es de Plásticos Avellaneda (25/11) y de Textil Sudamericana (26/11). Son 2 facturas distintas y válidas → **la clave es CUIT + tipo + número**, no solo el número |
| **Total mal tipeado** | Seguridad Integral FA 0005-00023516: neto 1.137.831 + IVA 238.944,51 = **1.376.775,51**, pero el libro dice **1.736.775,51** (dígitos invertidos). El banco pagó 1.376.775,51 |
| **CUIT mal tipeado** | Laboratorio Calidad Austral FA 0004-00002744: `30-60668276-0`; en el padrón es `30-60368276-0` |
| **Factura B a un Responsable Inscripto** | Química del Plata FB 0004-00007535 (COD. 06): una B no discrimina IVA, pero el libro le computa IVA 165.095,23 → crédito fiscal mal tomado |
| IVA con varias alícuotas | Distrib. Eléctrica Norte FA 0004-00019317: IVA 27 % + 21 % + 10,5 %. Es correcto, no es error |
| IVA 10,5 % | Insumos Agro Pampa FA 0001-15785. Correcto |
| Moneda extranjera | Nubesoft (USD, 2 facturas) e Instrumental Europeo (EUR). Ver § Monedas |
| Notas de crédito | Maderera 0001-00003301, Logística 0004-00022251, Envases 0004-00010418, Gráfica Moderna 0001-00010047. **La NC 10047 anula exactamente la FA 0004-00012335** (1.547.224,63) |

### Hoja "Pendientes Octubre"
- 32 facturas de octubre impagas al 31/10. Columnas: Total, Pagado a cuenta, Saldo. **Saldo es una fórmula** (`=Total − Pagado a cuenta`) **sin el valor calculado guardado**: si se lee "el valor" de la celda, sale vacío. Hay que evaluar la fórmula con POI o calcular Total − Pagado a cuenta (más seguro).
- Dos con pago a cuenta: Imprenta Gráfica Norte 0003-00001890 (pagado 1.203.388,80) y Papelera del Sur 0001-00007917 (pagado 645.013,50).
- **Entran en la conciliación de pagos**: muchas se pagan en noviembre.

### Hoja "Cotizaciones"
- Dólar BNA tipo divisa (comprador / vendedor), del 26/10 al 31/12. **No hay cotización del euro.**

### Hoja "Proveedores": el padrón
- 30 proveedores: CUIT, razón social, condición de IVA, moneda habitual, alias CBU.
- Transportes del Litoral y Distrib. Eléctrica Norte **no tienen alias**.
- Ferraro Martín es **Monotributo** → emite Factura C (sin IVA).
- **Limpieza Total S.R.L. está en el padrón pero no tiene ningún comprobante en el libro.**

---

## 2. `facturas/` (comprobantes)

| Tipo | Cantidad | Cómo se lee |
|---|---|---|
| PDF con texto | 58 | PDFBox, sin IA. Uno de ellos trae 2 facturas, así que salen 59 comprobantes |
| PDF escaneado, sin texto (`scan_*.pdf`) | 6 | IA con visión (D11) |
| Foto JPG torcida (`IMG_20261125_112339.jpg`) | 1 | IA con visión (D11). Es Agencia Lumen FA 0001-00013361 |
| **PDF roto** (`Factura A 0004-00022981.pdf`, termina a la mitad) | 1 | No se puede leer → "⚫ Falta el comprobante" |

**Casos difíciles:**
- **Los nombres de archivo no son confiables.** `papelera_del_sur_FA_dic.pdf` en realidad es una factura de **Transportes del Litoral** (FA 0001-00001328). → **Identificar siempre por el contenido** (CUIT + número), nunca por el nombre del archivo.
- **3 formatos de PDF distintos**: el estándar de AFIP ("Punto de Venta… Comp. Nro…"), uno simple ("FACTURA A Nº 00001-00012396", fecha "2026/11/05") y uno moderno ("FACT. (A) N° A-0005-00016795", fecha "17-Nov-2026", montos en formato inglés). Los tres están en `LectorDeFactura` y cubiertos por tests.
- **Multipágina** con "Transporte" (subtotal que pasa a la hoja siguiente): Ferretería 0004-00016662 tiene 9 hojas. **El total está solo en la última.**
- **Comprobante sin registro en el libro**: `limpieza_total_11-2026.pdf` (FA 0001-00015880, 151.181,03, 30/11), que además está pagado en el banco el 14/12.
- Nubesoft FA 18283 trae **su propio tipo de cambio** (1.449,03), distinto del BNA.

---

## 3. `banco/extracto_bancario.xlsx`

### Hoja "Cuenta Corriente ARS" (~2.960 filas, 01/11 al 31/12)
- Encabezado en la fila 7, después de 6 filas de datos del banco. Primera fila de datos: "SALDO ANTERIOR".
- **La enorme mayoría son créditos (cobranzas a clientes)**, que no interesan. Los pagos a proveedores son unos 85 débitos.
- **Encabezados repetidos** en el medio (cambio de página) y filas **"SALDO TRANSPORTADO"** → ignorar.
- **Filas partidas**: el concepto sigue en la fila de abajo, sin fecha ni importes (por ejemplo, "TRANSF RECIBIDA INDUMENTARIA URBAN" + fila siguiente "A SA CUIT 30758014961"). Hay que unirlas a la fila anterior.

**Los débitos a proveedores aparecen en 5 formatos:**
| Formato | Cómo identificar al proveedor |
|---|---|
| `TRANSF. ENVIADA A <NOMBRE TRUNCADO>` | Nombre cortado → match difuso contra el padrón |
| `TRF INMEDIATA CUIT <11 dígitos>` | CUIT sin guiones → match exacto |
| `DEB. TRANSF <NOMBRE TRUNCADO> OP-<n>` | Nombre cortado |
| `PAGO PROVEEDORES <ALIAS CBU>` | Alias → padrón |
| `CHEQUE CLEARING N° <n>` | **No dice a quién.** Solo por monto exacto contra facturas pendientes |

- La columna **Referencia** a veces trae `FC <número>` (la factura que se paga), a veces `OP-<n>` (orden de pago interna) y a veces nada.
- Otros débitos que **no son proveedores**: impuestos (Ley 25413, IVA s/comisión, SIRCREB, AFIP VEP), comisiones, sueldos ("PAGO HABERES"), plazos fijos, débitos automáticos de servicios (Edenor, Telefónica).

### Hoja "Caja de Ahorro USD"
- **Otro formato**: fechas como texto `dd/mm/yy` e importe con signo en una sola columna.
- Ahí se pagaron las 2 facturas de **Nubesoft en dólares** (16/11). Cada una con comisión de USD 15.

---

## 4. `retenciones_practicadas.csv`

- **Codificación ISO-8859-1 (Latin-1)**, no UTF-8: "Razón" sale como "Raz�n" si se lee mal.
- Separador `;`, decimales con coma, miles con punto.
- 8 filas = 4 pagos × 2 impuestos (Ganancias RG 830 al 2 % e IIBB Bs. As. al 1,5 %), siempre sobre el **neto**.
- **Caso difícil:** las 2 retenciones de **Climatización Integral (27/11) no tienen número de comprobante**. Se deduce por la base: 1.002.018,95 = neto de la FA 0002-00020644.

---

## 5. Monedas

| Factura | Moneda | Libro | Observación |
|---|---|---|---|
| Nubesoft FA 0005-00009799 (08/11) | USD 1.785,96 | TC 1.406,25 | Es el BNA **vendedor del 06/11** (el 08/11 es domingo) |
| Nubesoft FA 0005-00018283 (09/11) | USD 1.461,68 | TC 1.449,03 "s/factura" | El BNA vendedor del 09/11 es 1.414,03. **Distinto criterio de TC en el mismo proveedor** |
| Instrumental Europeo FA 0003-00023154 | EUR 22.597,96 | TC 1.637,65 | **No hay cotización EUR en los datos** → no se puede verificar. Se pagó en pesos (37.007.549,19 el 04/12) |

---

## 6. Casos verificados

Cada caso se comprobó a mano con un script y después se convirtió en un **test automático** (`ConciliarPagosSkillTest`, con el ID del caso en el nombre del test: `C01_R05_pagoNetoDeRetenciones_Ferreteria`). Si un cambio en el código rompe alguno de estos resultados, el test falla. "Pagado" se refiere al débito en la cuenta en pesos (ARS), salvo que se indique otra cosa.

| # | Caso | Cuenta | Qué prueba |
|---|---|---|---|
| C01 | Ferretería FA 0001-00013556 | 1.411.984,85 − 23.338,59 − 17.503,94 = **1.371.142,32** (24/11) | Pago neto de retenciones |
| C02 | Combustibles FA 0002-00022007 | 1.851.338,64 − 29.154,94 − 21.866,20 = **1.800.317,50** (24/11) | Pago neto de retenciones |
| C03 | Climatización FA 0002-00020644 | 1.212.442,93 − 20.040,38 − 15.030,28 = **1.177.372,27** (27/11) | Retención sin número de comprobante |
| C04 | Maderera FA 0003-00010676 | 3.013.888,48 − 49.816,34 − 37.362,25 = **2.926.709,89** (04/12) | Retención + pago en diciembre |
| C05 | Química FA 0001-00006312 | 60 % = 1.441.349,61 (09/11) + 40 % = 960.899,74 (30/11) | Pago en cuotas |
| C06 | Papelera FA 16291 + 1505 + 10564 | 743.213,56 + 1.355.959,87 + 4.114.774,30 = **6.213.947,73** (16/11) | **Un pago para 3 facturas** |
| C07 | Logística FA 0004-00006998 − NC 0004-00022251 | 750.828,09 − 134.718,68 = **616.109,41** (24/11) | Pago neto de nota de crédito |
| C08 | Transportes Andinos FA 11285 + 6079 + 20220 | 937.971,37 + 1.028.381,29 + 323.363,92 = **2.289.716,58** (24/11) | Un pago para 3 facturas |
| C09 | Maderera Oct 0002-00004411 − NC 0001-00003301 | 2.456.293 − 142.004,39 = **2.314.288,61** (10/11) | Factura de octubre neta de NC de noviembre |
| C10 | Imprenta Gráfica Oct 0003-00001890 | 3.008.472 − 1.203.388,80 (a cuenta) = **1.805.083,20** (16/11) | Saldo de una factura de octubre pagada a cuenta |
| C11 | Seguridad Integral FA 0005-00023516 | Neto + IVA = 1.376.775,51 = pagado (11/12); el libro dice 1.736.775,51 | Error de tipeo en el libro |
| C12 | Distrib. Eléctrica Oct 0001-00010555 | 2.717.524 / 2 = **1.358.762** (16/11) | Pago parcial 50 %, queda saldo |
| C13 | Transportes Andinos FA 0002-00017671 | 19.141.355,78 pagado el **01/12** | Pendiente al 30/11, pagada en diciembre |
| C14 | Mant. Edilicio FA 0003-00009693 | 1.482.310,55 pagado el **15/12 y otra vez el 21/12** | **Pago duplicado** |
| C15 | Telecomunicaciones Pampa FA 0003-00014425 | 2.065.733,67 debitado el 30/11, **devuelto el 01/12** ("CBU inexistente"), repagado el 04/12 | Transferencia rechazada |
| C16 | Limpieza Total FA 0001-00015880 | 151.181,03 pagado el 14/12 | **Comprobante y pago sin registro en el libro** |
| C17 | Distrib. Eléctrica FA 0003-00015563 | Cheque 16/11 por 1.878.460,85 = total exacto | Cheque sin nombre, match por monto |
| C18 | Agro Pampa FA 0001-15785 | Cheque 04/12 por 1.917.992,75 = total exacto | Cheque sin nombre + total en texto |
| C19 | Serv. Informáticos FA 0001-00008951 | Factura 1.063.020,91, pagado **1.062.920,91** (07/12) | **Diferencia de $100** |
| C20 | Plásticos FA 0003-00023089 | Factura 2.833.251,30, pagado 2.833.251,00 (09/12) | Diferencia de centavos |
| C21 | Transportes del Litoral FA 0003-00019672 | Factura 952.400,66, pagado 952.400,00 (12/11) | Diferencia de centavos |
| C22 | Alquileres FA 0003-00021242 | Pagado **una** vez (560.046,06, 09/12), registrado **dos** veces | Duplicado en el libro, no en el pago |
| C23 | Nubesoft ×2 | Pagadas en USD desde la Caja de Ahorro USD (16/11) | Pago en otra cuenta y otra moneda |

---

## 7. Lo que apareció al leer los comprobantes

Estos casos no se veían en el libro ni en el banco: aparecieron al leer los PDF uno por uno. El resumen para el evaluador está en `../DECISIONES.md` § Qué se encontró en los datos.

| Caso | Qué pasa |
|---|---|
| Envases Litoral FA 0003-00012605 | El comprobante tiene una percepción de IIBB de 21.762,40 que el libro no registró. El total real (1.075.062,59) es el que se pagó el 09/12 |
| Telecomunicaciones Pampa FA 0003-00001597 | Factura de **diciembre** que está en la carpeta. Explica el pago del 16/12 (409.623,71) |
| Agencia Lumen FA 0002-00002674 | Está a nombre de **otra empresa** (Distribuidora Andes, CUIT 30-50193653-3) |
| `FIR_23502.pdf` | Es un **remito** de Ferretería, no una factura |
| `transportes_andinos_nov.pdf` | Trae **2 facturas** en el mismo archivo |
| `papelera_factura.pdf` | Es una **copia** de la FA 0004-00016291 de Papelera del Sur, que ya está en otro archivo. Se cuenta una sola vez |
| Servicios Informáticos FA 0001-00008951 | **El comprobante no suma**: neto + IVA = 1.062.920,91, pero el total impreso es 1.063.020,91. Se pagó 1.062.920,91: el pago es el correcto y el error es del proveedor |
| Transportes del Litoral FA 19672 | El libro dice punto de venta 0003 y el comprobante 0002 |
| Catering FA 5345 | 2 centavos de diferencia con el libro (redondeo) |

