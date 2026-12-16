# Decisiones

Conciliación de compras y pagos de Distribuidora Andina S.A., cierre de noviembre de 2026.

## En un minuto

- **Pregunta 1: ¿el libro coincide con los comprobantes?** De 63 registros, 48 coinciden (6 con una aclaración), 7 no coinciden y 8 no tienen comprobante legible. Además apareció 1 comprobante que no está en el libro, y otros que no corresponde registrar (un remito, uno de otra empresa y uno de diciembre).
- **Pregunta 2: ¿qué se pagó y qué se debe?** Los 86 movimientos con proveedores del banco quedaron asignados a sus facturas o explicados, salvo 2 que no corresponden a ninguna. El saldo con proveedores al 30/11 es **$ 106.645.575,42**; en diciembre se pagaron $ 98.319.476,18 y quedan **$ 8.326.099,24** pendientes, abiertos por proveedor.
- **Lo dudoso no se adivina:** 25 casos van a la hoja "Para revisar", con la explicación y una sugerencia, y el contador decide.
- Cada explicación del Excel cita su regla (por ejemplo "(R05)"), y hay **111 tests** con los datos reales.

## Cómo correrlo

Requisito: **Java 21** o superior (se comprueba con `java -version`). Maven no hace falta: viene el *wrapper* (`mvnw`). Si no está Java, se instala con un comando:

| Sistema | Instalar Java 21 |
|---|---|
| Windows | `winget install Microsoft.OpenJDK.21` |
| macOS | `brew install openjdk@21` |
| Ubuntu / Debian | `sudo apt install openjdk-21-jdk` |

Desde la carpeta del proyecto:

```bash
./mvnw spring-boot:run          # en Windows (PowerShell): .\mvnw.cmd spring-boot:run
```

Genera **`salida/conciliacion_2026-11.xlsx`**. El Excel ya generado también está en el repositorio.

**Opcional: leer los escaneos con IA.** 7 de los 66 comprobantes son imágenes, y leerlos requiere una clave de la API de Claude (D11):

```bash
export ANTHROPIC_API_KEY=...    # nunca se guarda en el repositorio
./mvnw spring-boot:run
```

Sin la clave corre igual: esos 7 quedan como "Falta el comprobante", para revisión manual (D05).

Otras opciones: `./mvnw test` corre los tests, y `-Dspring-boot.run.arguments="--datos=/ruta --mes=2026-12"` procesa otra carpeta u otro mes.

## Cómo funciona

Un **orquestador** coordina 8 **skills**. Cada una hace una sola cosa y tiene su contrato en `skills/<nombre>/SKILL.md`.

```
Orquestador (siempre el mismo orden, D08)
 ├─ leer-libro                  libro de compras, saldos del mes anterior, padrón, cotizaciones
 ├─ leer-banco                  extracto en pesos y dólares; separa los pagos a proveedores
 ├─ leer-retenciones            retenciones practicadas
 ├─ leer-comprobantes           PDF con texto (PDFBox, sin IA)
 ├─ leer-comprobante-escaneado  escaneos, con IA (solo con clave)
 ├─ conciliar-compras           pregunta 1: libro ↔ comprobantes
 ├─ conciliar-pagos             pregunta 2: facturas ↔ banco, y saldo por proveedor
 └─ generar-excel               el Excel: Resumen, Por proveedor, Facturas, Pagos del banco, Para revisar
```

Los PDF con texto se leen con **PDFBox**, que copia el texto que el PDF ya trae: no es OCR y no adivina. Si algo se interpretara mal, aparecería como diferencia, porque cada comprobante tiene que sumar bien y se compara campo por campo con el libro. El detalle está en `docs/04-ARQUITECTURA.md`.

## Qué se encontró en los datos

Los casos más relevantes que detecta la solución. La lista completa, con las cuentas, está en `docs/03-DATOS.md`, y cada caso se ve en el Excel con su explicación.

| Caso | Qué muestra el Excel |
|---|---|
| **Seguridad Integral FA 23516:** el libro dice $ 1.736.775,51 y el comprobante $ 1.376.775,51 (dígitos invertidos) | No coincide. Sugiere corregir el libro: el banco pagó el importe del comprobante |
| **Envases Litoral FA 12605:** el comprobante tiene una percepción de IIBB de $ 21.762,40 que el libro no registró | No coincide. Con eso se explica un pago de diciembre que no cerraba contra el libro |
| **Agencia Lumen FA 0002-2674:** está a nombre de otra empresa | No se registra; sugiere devolverla |
| **Servicios Informáticos FA 8951:** el comprobante del proveedor suma mal ($ 100) | A revisar: pedir una nota de crédito |
| **Química del Plata FB 7535:** Factura B con IVA computado como crédito fiscal | No coincide: el crédito fiscal está mal tomado |
| **Otros errores del libro:** un registro duplicado, un CUIT mal tipeado, uno vacío, un punto de venta equivocado y un comprobante que llegó y no se registró | Cada uno con el campo que difiere y la corrección sugerida |
| **Pagos difíciles de asignar:** netos de retenciones y de notas de crédito, un pago para varias facturas, cuotas, pagos parciales, cheques sin destinatario, pagos en dólares | Asignados a sus facturas, con la cuenta en el Detalle |
| **Pagos con problemas:** un pago duplicado, una transferencia rechazada y vuelta a pagar, y 2 débitos que no corresponden a ninguna factura | El rechazo se compensa con su devolución; el resto va a revisión, sin forzar una asignación (D27) |
| **Archivos engañosos:** un remito, una copia, un PDF con 2 facturas, uno con el nombre de otro proveedor y uno dañado | Cada comprobante se identifica por su contenido (CUIT + número), no por el nombre del archivo |

## Decisiones

Cada decisión tiene un ID que el código y los documentos citan. Por eso **los IDs no se renumeran**. Los que faltan se fusionaron: D16 y D17 (forma de trabajo) en "Uso de IA para programar", D22 en D02 y D29 en "Qué se encontró en los datos".

### Datos

**D01. Los datos se tratan como datos reales de un cliente**, aunque son ficticios.
*Por qué:* es lo que pasaría en producción. Por eso solo salen del equipo las imágenes de los 7 escaneos, y solo si hay clave (D11). También por eso el sistema nunca completa un dato faltante: lo marca.

**D06. Los movimientos de diciembre se usan para seguir lo pendiente del cierre, no para cambiarlo.**
El estado al 30/11 usa solo pagos hasta el 30/11. Lo que se pagó después se informa como "🟡 Pagada después del cierre" y en la columna "Pagos (01/12 al 31/12)" de la hoja "Por proveedor".
*Por qué:* el cierre es al 30/11, pero el contador necesita saber qué deuda ya se pagó, para no pagarla dos veces.

**D15. La carpeta de datos, el mes, la tolerancia, los nombres de archivo, los datos de la empresa (CUIT y nombre) y el modelo de IA se configuran** en `application.yml` o con argumentos. Nada de eso está fijo en el código de la aplicación (los tests usan un atajo con los valores del enunciado).
*Por qué:* el mismo programa sirve para el cierre del mes siguiente.

**D23. `data/` está incluido en el repositorio.**
*Por qué:* el comando tiene que funcionar apenas se clona el repositorio. Los datos ya son públicos en el repositorio original.

### Tecnología

**D02. Java 21 (versión LTS) con Maven Wrapper.** *(Incluye la antigua D22.)*
*Por qué:* es mi stack principal, y es el que puedo defender en detalle. Java 21 es LTS (soporte de largo plazo), así que es la versión más probable en cualquier máquina, y el wrapper evita instalar Maven.
*Descartado:* Python. Tiene más librerías de datos, pero no es el stack propio.

**D03. Spring Boot.**
*Por qué:* da inyección de dependencias (Spring crea las skills y se las pasa al orquestador), configuración externa (`application.yml`) y el arranque con un solo comando.

**D07. Una aplicación propia, sin herramientas visuales de flujos** (n8n o similares).
*Por qué:* se puede testear, versionar y correr con un comando. Con n8n habría que levantar Docker e importar el flujo.

### Arquitectura

**D08. Orquestador determinístico: es código, no IA.** Llama a las skills siempre en el mismo orden.
*Por qué:* con los mismos datos sale siempre el mismo resultado, y un cierre contable no puede dar distinto en cada corrida. Además, no se gastan tokens en decidir un orden que ya se conoce.
*Descartado:* un LLM que elige qué skill llamar. Es más "agéntico", pero impredecible y caro para un flujo fijo.

**D09. Una skill es una clase Java con un contrato común:** la interfaz `Skill<E, S>`, con `S ejecutar(E entrada)` y `nombre()` (el de su carpeta en `skills/`).
*Por qué:* cada skill se puede testear sola y reemplazar sin tocar el resto.
*Aclaración:* "skill" también se usa para instrucciones que una IA lee y ejecuta. Acá es código, porque lo contable tiene que ser exacto (D04).

**D10. Cada skill tiene su `skills/<nombre>/SKILL.md`:** el contrato (qué recibe, qué devuelve y qué reglas aplica). En la skill de IA es además el prompt, así que el prompt se versiona con el código. Un test falla si a una skill le falta el suyo.
*Por qué:* cualquier persona o agente entiende las skills sin leer el código.

**D14. Proceso batch, sin interfaz web: la interfaz del contador es el Excel.**
*Por qué:* el contador ya trabaja con Excel. Ahí puede filtrar, sumar y anotar sus decisiones sin aprender una herramienta nueva, y no hay un servidor que instalar ni mantener.
*Descartado:* una aplicación web para subir archivos y ver los resultados. Queda como mejora futura.

**D19. Catálogo de reglas con ID (R00 a R99) y trazabilidad de punta a punta.** Cada regla está en `docs/06-REGLAS-DE-CONCILIACION.md`, en el código (`// Regla R05`) y en el Detalle del Excel, y los tests de cada caso llevan en el nombre la regla que prueban. Dos reglas lo sostienen:
- **R01 (dos direcciones):** se busca del libro al comprobante y del comprobante al libro, y de la factura al banco y del banco a la factura. Así aparecen las compras sin registrar y los pagos sin factura.
- **R99 (red de seguridad):** lo que no se reconoce con certeza va a revisión. Un caso imprevisto nunca se concilia mal.

**D20. Capas:** modelo · lectura · conciliación · salida · orquestador.
*Por qué:* la conciliación no sabe de archivos. Si mañana los datos llegan por una API, solo cambian las skills `leer-*`.
*Descartado:* controller/service/repository, porque no hay web ni base de datos.

### IA dentro de la solución

**D04. La IA solo lee documentos.** Los cruces, los montos, las retenciones y las cotizaciones los calcula el código.
*Por qué:* lo contable tiene que ser exacto, explicable y testeable. Un modelo de lenguaje puede equivocarse en una suma sin avisar.

**D05. La clave de la API va en una variable de entorno (`ANTHROPIC_API_KEY`), y la solución funciona sin ella.**
*Por qué:* una credencial nunca va en el código ni en el repositorio: si se publica, cualquiera puede usarla. Y como la IA solo se usa para 7 de los 66 comprobantes, el resto del sistema no tiene por qué depender de tener una cuenta.

**D11. Los 7 comprobantes sin texto se leen con IA con visión (Claude).** La IA devuelve un JSON con campos fijos, y el código lo valida (R23): tiene que venir completo y sumar bien. Si no pasa, queda para revisión manual. Si pasa, se compara con el libro como cualquier otro comprobante.
*Por qué:* la foto está torcida, y un OCR común confunde dígitos. En contabilidad, un dígito mal es una conciliación mal. El costo son centavos.
*Descartado:* OCR local (Tesseract). Es gratis y no manda datos afuera, pero es menos preciso y hay que instalarlo aparte, lo que rompe el "un solo comando".

**D28. Modelo y datos enviados.** `claude-opus-5-5` (configurable), con el SDK oficial de Anthropic para Java. Se envía solo la imagen del comprobante y el prompt, ningún otro dato de la empresa (D01).
*Limitación:* no se pudo probar contra la API real porque no había una clave disponible. La validación de la respuesta sí está cubierta con tests.

### Resultado para el contador

**D12. El sistema resuelve lo seguro y explica lo dudoso; nunca adivina.** Los casos dudosos van a "Para revisar", con la columna "Tipo de control" ("Libro vs. comprobante", "Banco" o "Retención") y una sugerencia. El contador elige "Aceptar la sugerencia", "Rechazar" u "Otra" y deja un comentario.
*Por qué:* automatizar no es sacar al contador del medio. Es ahorrarle el trabajo repetitivo y señalarle con precisión lo que necesita su criterio.

**D13. Dos estados por factura, uno por cada pregunta del enunciado,** en la misma fila: "¿Coincide con el comprobante?" y "¿Está pagada?".
*Por qué:* el contador ve todo lo de una factura en un solo lugar.

**D18. Un Excel de 5 hojas, pensado para alguien no técnico.** Tiene pocas columnas, con nombres contables y los rangos de fechas en los encabezados. Los montos son números (se pueden sumar), y hay encabezado fijo y filtros. El estado se muestra con el **color de la celda**. En este documento los emojis (✅ 🟡 🟠 🔴 ⚫) son solo notación: en el Excel no se usan, porque varios programas los muestran sin color.
Las hojas van de lo general a lo particular:
- **Resumen:** los totales y cómo leer el Excel.
- **Por proveedor:** cuánto se le debe a cada proveedor (pregunta 2).
- **Facturas:** una fila por factura, con las dos preguntas: "¿Coincide con el comprobante?" (pregunta 1) y "¿Está pagada?" (pregunta 2).
- **Pagos del banco:** cada pago del extracto y a qué factura corresponde. Es la búsqueda en la otra dirección (R01): un pago sin factura solo aparece acá.
- **Para revisar:** lo que decide el contador.

"Por proveedor" es una cuenta corriente que se lee de izquierda a derecha. Incluye los saldos del mes anterior, porque en noviembre se pagaron facturas de octubre: sin ellos, esos pagos parecerían pagos sin factura.
*Descartado:* una primera versión de 8 hojas, con hojas aparte para octubre, para los pagos sin factura y para las instrucciones. Eran más cosas para leer, no más información.

**D21. Tolerancia de $ 1.** Una diferencia menor es redondeo (🟡, con aclaración). Desde $ 1 se revisa (🔴). Es configurable.
*Por qué:* en los datos hay diferencias de centavos ($ 0,30 o $ 0,66), que son redondeo, y una de $ 100, que es plata que hay que explicar.

**D24. Protección contra inyección de fórmulas.** El Excel no tiene ninguna fórmula: todos los valores se escriben como datos. Además, un texto que viene de los datos y empieza con `=`, `+`, `-` o `@` se marca como texto.
*Por qué:* si un concepto bancario manipulado se grabara como fórmula, Excel lo ejecutaría al abrir el archivo (CSV/formula injection). Un test verifica que no haya fórmulas.

**D25. El CUIT se valida contra el padrón de proveedores, no con el dígito verificador.**
*Por qué:* se implementó el dígito verificador y se probó, pero solo 2 de los 32 CUITs de los datos lo cumplen, porque son ficticios. Con datos reales se agregaría.

**D26. Pago de menos o pago parcial: umbral del 1 %.** Si falta menos del 1 % de la factura, es un pago de menos (🔴: un error o un descuento sin nota de crédito). Si falta más, es un pago parcial (🟠, queda saldo).
*Por qué:* nadie paga una cuota del 99,99 %.

**D27. Los pagos que no se pueden explicar se informan, no se fuerzan.** Van a "Para revisar" con las facturas pendientes del proveedor como pista, y sí se descuentan del saldo, porque la plata salió.
*Por qué:* forzar una asignación esconde un error. Eran 4; leyendo los comprobantes se explicaron 2.

## Calidad

- **111 tests JUnit con los datos reales.** Cada caso verificado a mano (C01 a C23, en `docs/03-DATOS.md`) es un test.
- **Controles en cada corrida:** lo leído del libro tiene que sumar el TOTAL del propio libro, y el saldo de cada cuenta del banco tiene que cerrar al centavo.
- **Dinero con `BigDecimal`**, nunca con `double`, que acumula errores de redondeo.
- **Sin claves en el repositorio, y el Excel no tiene fórmulas** (D24).

## Uso de IA para programar

**Herramienta:** Claude Code (Claude Opus 5.5), un asistente de programación que trabaja en la terminal.

**Cómo trabajé.** Dividí el trabajo en 13 actividades (`docs/historial/`) y no subía ninguna hasta tener sus tests en verde. En el diseño, le pedía a la IA opciones con una recomendación, y yo decidía. La IA escribió la mayor parte del código bajo esas decisiones, y yo revisé los resultados. En la etapa final, por el plazo, le delegué decisiones menores de implementación (por ejemplo D26, D27 y la forma de mostrar los estados en el Excel), que después revisé y aprobé. `CLAUDE.md` y `docs/` dejan el contexto para que otra persona o agente pueda retomar el proyecto.

**Decisiones y correcciones mías:**
- Elegí el orquestador determinístico, también por el costo en tokens (D08).
- Decidí tratar los datos ficticios como reales (D01). Eso definió qué se puede mandar a la IA y qué no.
- Cuestioné para qué sirve un `SKILL.md` en una skill que es código. Eso llevó a definirlo como contrato y a controlarlo con un test (D10).
- Vi que un solo estado por factura no alcanzaba para las dos preguntas (D13).
- La hoja "Por proveedor" salió de releer la pregunta 2 ("qué se pagó a cada proveedor") (D18).
- La cuenta corriente propuesta ("pagado 12 millones con facturado 9 millones") confundía. De ahí salió leerla de izquierda a derecha.
- Pedí "menos es más": de 8 hojas a 5, con nombres contables y los rangos de fechas en los encabezados.
- Revisé el Excel en un programa real (ONLYOFFICE). Ahí se vio que los emojis no se distinguían, y se reemplazaron por el color de la celda.
- Al final, pedí una revisión "como si fuera alguien leyendo todo de cero", y saqué de la documentación lo que no aportaba.

**Cómo controlé a la IA.** Cada afirmación sobre los datos se verificaba con un script antes de usarla, y la IA miraba los datos reales antes de programar cada parte, en vez de suponer formatos. Así se detectaron errores suyos:
- afirmó que las facturas pendientes de octubre "se pagaron en noviembre", que es justamente lo que había que averiguar;
- propuso validar CUITs con el dígito verificador, y casi ningún CUIT de los datos lo cumplía (D25);
- escribió en la documentación cosas que el código no hacía.

Al final, le pedí a **un segundo agente, sin el contexto de la conversación**, que revisara el repositorio como un evaluador y comparara la documentación con el código. Encontró unas 20 inconsistencias, entre ellas una columna mal nombrada en el Excel y una regla sin test, y las corregimos todas.

## Limitaciones y mejoras futuras

- **Escaneos con IA:** probar contra la API real (D28).
- **Recordar las decisiones del contador:** que la próxima corrida lea lo que se eligió en "Para revisar" y no vuelva a preguntar lo mismo.
- **Cotización del euro:** no está en los datos, así que la factura en EUR no se puede verificar.
- **Código:** `MotorDePagos` (unas 600 líneas) se podría dividir por estrategia de asignación, y los estados de la hoja "Pagos del banco" podrían ser un `enum` como los de "Facturas".
- **Conectores reales** (export del sistema contable, API del banco, mail de proveedores): solo cambiarían las skills `leer-*` (D20).
