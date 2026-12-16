# 05: Glosario

## Contable / fiscal (Argentina)

| Término | Qué es | Ejemplo en los datos |
|---|---|---|
| **Libro IVA Compras** | El registro de todas las facturas de compra del mes, con neto, IVA y total | Hoja "Noviembre" de `libro_compras.xlsx` |
| **Conciliar** | Comparar dos fuentes que deberían decir lo mismo y explicar cada diferencia | Libro vs. PDF; factura vs. banco |
| **Neto gravado** | El importe sin IVA | Química FA 6312: 1.985.330,04 |
| **IVA** | Impuesto al valor agregado. Alícuotas: 21 % (general), 10,5 %, 27 % | Química FA 6312: 416.919,31 (21 %) |
| **Factura A** | La que un Responsable Inscripto le emite a otro RI. Discrimina el IVA | La mayoría |
| **Factura B** | La que un RI le emite a un consumidor final o exento. **No discrimina IVA** | Química FB 7535 (error en los datos: se la emitió a un RI) |
| **Factura C** | La que emite un monotributista. Sin IVA | Ferraro Martín FC 16428 |
| **NC (nota de crédito)** | Comprobante que **resta**: anula o descuenta una factura | NC Gráfica Moderna 10047 anula la FA 12335 |
| **ND (nota de débito)** | Comprobante que **suma**: agrega un cargo a una factura | ND Seguridad Integral 12763 |
| **Responsable Inscripto (RI)** | Contribuyente que cobra y paga IVA | Distribuidora Andina |
| **Monotributo** | Régimen simplificado; no discrimina IVA | Ferraro Martín |
| **CUIT** | Identificador fiscal de 11 dígitos. El último es un dígito verificador que se calcula con los otros 10 (en estos datos ficticios casi nunca cierra: ver D25) | 30-63380612-9 |
| **CAE** | Código de autorización que da AFIP a cada factura electrónica | Aparece en los PDF |
| **Retención** | Parte del pago que el que paga se queda y deposita al fisco a cuenta de impuestos del proveedor. Por eso **el banco muestra menos que la factura** | Ferretería: 1.411.984,85 − 40.842,53 = 1.371.142,32 |
| **Certificado de retención** | El comprobante que se le da al proveedor por lo retenido | "Nro Certificado" en el CSV |
| **Base imponible** | El monto sobre el que se aplica el porcentaje. En estas retenciones es el neto | 1.166.929,63 × 2 % = 23.338,59 |
| **Ganancias RG 830** | Norma de AFIP para retener el impuesto a las ganancias | 2 % en los datos |
| **IIBB** | Ingresos Brutos: impuesto provincial | 1,5 % Bs. As. en los datos |
| **Percepción** | Lo inverso de la retención: el proveedor cobra de más a cuenta de impuestos tuyos | Combustibles FA 22007: 87.464,82 |
| **SIRCREB** | Percepción de IIBB que el banco hace sobre los créditos de la cuenta | Débitos "PERCEPCION IIBB SIRCREB" |
| **Ley 25413** | Impuesto a los débitos y créditos bancarios | "IMP. LEY 25413" |
| **TC BNA vendedor** | Tipo de cambio del Banco Nación al que se vende la divisa | Hoja "Cotizaciones" |
| **Pago a cuenta** | Pago parcial anticipado de una factura | Papelera Oct 7917: 645.013,50 |
| **Saldo con un proveedor** | Lo que la empresa le debe. Si es negativo, es a favor de la empresa (se le pagó de más) | Columna "Saldo al 30/11" |
| **Cuenta corriente del proveedor** | La cuenta del saldo: saldo al inicio + compras − pagos − retenciones = saldo al cierre | Hoja "Por proveedor" |
| **Remito** | Documento que acompaña la entrega de mercadería. No es una factura y no va al libro IVA | `FIR_23502.pdf` |
| **Débito / crédito bancario** | Débito = plata que **sale** de nuestra cuenta (pagos). Crédito = plata que **entra** (cobros de nuestros clientes) | Los pagos a proveedores son débitos |
| **Proveedor** | La empresa que le **vende** a Distribuidora Andina y le manda facturas. Nosotros le pagamos | Ferretería Industrial Rosario |
| **Cierre de mes** | Dejar el mes contable terminado: todo registrado, conciliado y explicado | Noviembre 2026 |

## Técnico

| Término | Qué es | Ejemplo |
|---|---|---|
| **Skill** | Una capacidad cerrada con entrada y salida claras | `LeerBancoSkill`: Excel → lista de movimientos |
| **Orquestador** | El que coordina: llama a las skills en orden y pasa datos entre ellas, sin hacer trabajo de negocio | Como un jefe de obra |
| **Determinístico** | Mismos datos de entrada → mismo resultado, siempre | El orquestador (D08) |
| **Batch (por lotes)** | Programa que se ejecuta, procesa todo y termina | Este sistema |
| **Inyección de dependencias** | Spring crea los objetos y se los pasa a quien los necesita, en vez de que cada clase haga `new` | El orquestador recibe las skills en el constructor |
| **Structured output** | Pedirle a la IA que responda sí o sí con un JSON de forma fija | Los campos de una factura escaneada |
| **OCR** | Reconocer texto en una imagen. Puede confundir caracteres | Alternativa descartada en D11 |
| **PDFBox** | Librería de Apache que extrae el texto que un PDF ya tiene guardado. No es OCR: no adivina caracteres | `LeerComprobantesSkill` |
| **API key** | Contraseña para usar un servicio pago desde un programa. Nunca se sube al repositorio | `ANTHROPIC_API_KEY` |
| **`enum` / `record`** | En Java: un `enum` es un conjunto fijo de valores (los estados); un `record` es una clase inmutable para datos | `EstadoPago`, `FacturaLibro` |
| **Docs as code** | Documentación que vive con el código y se controla con tests | `SkillsDocumentadasTest` (D10) |
| **Maven Wrapper (`mvnw`)** | Script que descarga Maven solo; permite compilar sin tenerlo instalado | `./mvnw spring-boot:run` |
| **Trazabilidad** | Poder seguir algo de punta a punta: fila del Excel → regla → código → test | "(R05)" en el Detalle |
| **Conciliación en dos direcciones** | Buscar de A en B **y** de B en A, para que no se escape nada | R01 |
| **Inyección de fórmulas** | Texto que empieza con `=` y que Excel ejecuta como fórmula al abrir el archivo | D24 |
| **LTS** | *Long Term Support*: versión con soporte de varios años | Java 21 |
| **`BigDecimal`** | Tipo de Java para decimales exactos. Obligatorio para dinero | Nunca `double` |
