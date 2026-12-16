# Decisiones

Conciliación de compras y pagos de Distribuidora Andina S.A., cierre de noviembre de 2026.

Este documento tiene cinco partes: cómo correrlo, cómo funciona, qué se encontró en los datos, qué se decidió y por qué, y cómo se usó IA para programar.

## En un minuto

- **Un comando** (`./mvnw spring-boot:run`) lee los 4 orígenes de datos y genera `salida/conciliacion_2026-11.xlsx` en unos segundos.
- **Pregunta 1: ¿el libro coincide con los comprobantes?** De 63 registros:
  - 42 coinciden;
  - 6 coinciden con una aclaración;
  - 7 no coinciden, cada uno con el campo que difiere;
  - 8 no tienen comprobante legible.

  Además aparecieron comprobantes que no están en el libro.
- **Pregunta 2: ¿qué se pagó y qué se debe?**
  - De los 86 pagos a proveedores del banco:
    - 82 quedaron asignados a sus facturas (algunos con una aclaración, y 2 para revisar: un pago duplicado y uno con $ 100 de menos);
    - 2 se anulan entre sí (una transferencia rechazada y su devolución);
    - 2 no tienen explicación y van a revisión.
  - Saldo con proveedores al 30/11: **$ 106.645.575,42**.
  - De ese saldo, se pagaron $ 98.319.476,18 en diciembre y quedan **$ 8.326.099,24 pendientes al 31/12**. Está abierto por proveedor y no incluye las compras de diciembre.
- **Lo que no se puede resolver con certeza no se adivina.** Va a la hoja "Para revisar" (25 casos), con la explicación y una sugerencia. El contador elige la decisión en una lista desplegable.
- **Trazabilidad:** cada explicación del Excel cita su regla (por ejemplo "(R05)"). Esa regla está en `docs/06-REGLAS-DE-CONCILIACION.md`, en un comentario del código y en el nombre de su test.
- **111 tests automáticos con los datos reales**, y controles cruzados que se ejecutan en cada corrida (ver "Calidad").

## Cómo correrlo

**Requisito:** Java 21 o superior. No hace falta instalar Maven: el repositorio trae el *wrapper* (`mvnw`), que lo descarga solo.

```bash
./mvnw spring-boot:run          # en Windows (PowerShell): .\mvnw.cmd spring-boot:run
```

Se corre desde la carpeta del proyecto. El resultado queda en **`salida/conciliacion_2026-11.xlsx`**. El Excel ya generado también está en el repositorio.

**Comprobantes escaneados (opcional).** De los 66 archivos de comprobantes, 7 son imágenes: 6 PDF escaneados y 1 foto. No tienen texto, así que para leerlos hace falta IA con visión (D11). La IA se usa si hay una clave de la API de Claude en una variable de entorno:

```bash
export ANTHROPIC_API_KEY=...    # la clave nunca se guarda en el repositorio
./mvnw spring-boot:run
```

Sin la clave el programa corre igual: esos 7 quedan como "⚫ Falta el comprobante" y van a "Para revisar" (D05).

**Otras opciones:**

```bash
# Otro mes u otra carpeta de datos (los nombres de archivo se configuran en application.yml):
./mvnw spring-boot:run -Dspring-boot.run.arguments="--datos=/ruta/a/datos --mes=2026-12"

# Los tests:
./mvnw test
```

La consola muestra, skill por skill, cuántos registros leyó, los controles de saldo del banco y cuántos casos quedaron para revisar.

## Cómo funciona

Es un **sistema de agentes**: un **orquestador** que coordina 8 **skills**. Cada skill hace una sola cosa y tiene un contrato escrito (`skills/<nombre>/SKILL.md`). El código está en `src/main/java/ar/com/distribuidoraandina/conciliacion/`.

```
Orquestador (siempre el mismo orden, D08)
 ├─ leer-libro                  libro de compras, saldos del mes anterior, padrón de proveedores, cotizaciones
 ├─ leer-banco                  extracto en pesos y en dólares; separa los pagos a proveedores del resto
 ├─ leer-retenciones            el CSV de retenciones practicadas
 ├─ leer-comprobantes           los PDF con texto
 ├─ leer-comprobante-escaneado  los escaneos, con IA (solo con clave)
 ├─ conciliar-compras           pregunta 1: libro ↔ comprobantes
 ├─ conciliar-pagos             pregunta 2: facturas ↔ banco, y saldo por proveedor
 └─ generar-excel               el Excel para el contador
```

**Cómo se leen los comprobantes.** 58 de los 66 archivos son PDF generados por un sistema: el texto ya está guardado adentro del archivo. El código lo extrae con **PDFBox**, una librería de Apache.

- **No es OCR ni IA:** no reconoce caracteres en una imagen ni adivina, sino que copia el texto que el PDF ya trae.
- **El riesgo real es interpretar mal el formato.** Por ejemplo, tomar el subtotal en lugar del total. Hay 3 formatos de PDF distintos, cada uno cubierto por tests. Además, cada comprobante leído tiene que cerrar (neto + IVA + otros tributos = total) y después se compara campo por campo con el libro.
- **Si algo se leyó mal, aparece como diferencia y nunca pasa en silencio.**

Los otros 8 archivos son los 7 escaneos y 1 PDF roto. El PDF roto no se puede leer y queda como "⚫ Falta el comprobante".

**El Excel** tiene 5 hojas:

| Hoja | Qué tiene |
|---|---|
| Resumen | Cómo leerlo, los saldos totales, cuántos casos hay para revisar y el conteo de cada estado |
| Por proveedor | La cuenta corriente: saldo al inicio + compras − pagos − retenciones = saldo al cierre, y los pagos posteriores |
| Facturas | Una fila por factura, con "¿Coincide con el comprobante?", "¿Está pagada?" y el detalle |
| Pagos del banco | Cada pago a proveedores y qué factura paga |
| Para revisar | Los casos que decide el contador, con una sugerencia y una lista desplegable |

El detalle técnico está en `docs/04-ARQUITECTURA.md`.

## Qué se encontró en los datos

Los datos tienen errores y casos difíciles a propósito. Estos son los que detecta la solución y cómo los muestra.

**Libro vs. comprobantes (pregunta 1)**

| Hallazgo | En el Excel |
|---|---|
| Seguridad Integral FA 23516: el libro dice $ 1.736.775,51 y el comprobante $ 1.376.775,51 (dígitos invertidos) | 🔴 No coincide, y se sugiere corregir el libro. El banco pagó el importe del comprobante |
| Laboratorio Calidad Austral FA 2744: CUIT mal tipeado en el libro | 🔴 No coincide; el CUIT correcto sale del comprobante y del padrón |
| Química del Plata FB 7535: es una Factura B (no discrimina IVA), pero el libro computó $ 165.095,23 de IVA | 🔴 No coincide: crédito fiscal mal tomado |
| Alquileres Ind. Oeste FA 21242: registrada dos veces | 🔴 No coincide: registro duplicado, y se indica qué fila borrar |
| Envases Litoral FA 12605: el comprobante tiene una percepción de IIBB de $ 21.762,40 que el libro no registró | 🔴 No coincide. Esto además explica el pago del 09/12, que no cerraba contra el libro |
| Transportes del Litoral FA 19672: el libro tiene mal el punto de venta (0003 en vez de 0002) | 🔴 No coincide |
| Telecomunicaciones Pampa FA 11530: sin CUIT en el libro | 🔴 No coincide; el CUIT sale del comprobante |
| Servicios Informáticos FA 8951: **el comprobante del proveedor no suma** (neto + IVA da $ 100 menos que el total impreso) | 🟡 y "Para revisar": pedir la nota de crédito por $ 100 |
| Limpieza Total FA 15880: llegó el comprobante y se pagó el 14/12, pero no está en el libro | 🔴 No está en el libro |
| Agencia Lumen FA 0002-2674: está **a nombre de otra empresa** (otro CUIT receptor) | No se registra; se sugiere devolverla |
| Un archivo es un **remito**, otro es una **copia**, otro trae **2 facturas**, y `papelera_del_sur_FA_dic.pdf` en realidad es de Transportes del Litoral | Cada comprobante se identifica por su contenido (CUIT + número), nunca por el nombre del archivo |
| Mant. Edilicio FA 1719: es de octubre y está en el libro de noviembre | 🟡 Coincide, con aclaración |
| Moneda extranjera: Nubesoft (USD) usa dos criterios de tipo de cambio; Instrumental Europeo (EUR) no tiene cotización en los datos | 🟡 Con aclaración: el tipo de cambio se verifica contra el BNA o se informa que no se puede verificar |

**Facturas vs. banco (pregunta 2)**

| Hallazgo | En el Excel |
|---|---|
| Pagos netos de retenciones (Ferretería, Combustibles, Climatización, Maderera), uno con retención sin número | ✅ Pagada: pago + retenciones = total |
| Un pago que cubre varias facturas (Papelera, Transportes Andinos), pagos en cuotas (Química), pago parcial del 50 % (Distrib. Eléctrica) | ✅ o 🟠 Pagada en parte, con el saldo |
| Pagos netos de notas de crédito (Logística, Maderera) | ✅ Nota de crédito aplicada |
| Cheques que no dicen a quién se pagaron | Se asignan solo si el importe coincide con **una única** factura pendiente, y se pide confirmarlo |
| Transferencia rechazada ("CBU inexistente") y vuelta a pagar (Telecom) | El débito y su devolución se cancelan; vale el segundo pago |
| Pago duplicado (Mant. Edilicio, 15/12 y 21/12) | 🔴 "Para revisar": pedir la devolución |
| Diferencias de centavos (Plásticos, Transportes del Litoral) | Se aceptan como pagadas y el Detalle aclara el redondeo |
| Pagos en dólares desde la caja de ahorro en USD (Nubesoft) | Se concilian en dólares |
| Un pago de Telecom corresponde a una factura de **diciembre** | Se explica con ese comprobante, que está en la carpeta |
| Dos débitos sin explicación: una transferencia a un CUIT que no está en el padrón y un cheque sin factura de ese importe | 🔴 "Para revisar": no se fuerza una asignación (D27) |

## Decisiones

Cada decisión tiene un ID que el código y los documentos citan. Por eso **los IDs no se renumeran**. Los que faltan se fusionaron: D16 y D17 (forma de trabajo) en "Uso de IA para programar", D22 en D02 y D29 en "Qué se encontró en los datos".

### Datos

**D01. Los datos se tratan como datos reales de un cliente**, aunque son ficticios.
*Por qué:* es lo que pasaría en producción. Por eso solo salen del equipo las imágenes de los 7 escaneos, y solo si hay clave (D11). También por eso el sistema nunca completa un dato faltante: lo marca.

**D06. Los movimientos de diciembre se usan para seguir lo pendiente del cierre, no para cambiarlo.**
El estado al 30/11 usa solo pagos hasta el 30/11. Lo que se pagó después se informa como "🟡 Pagada después del cierre" y en la columna "Pagos de diciembre".
*Por qué:* el cierre es al 30/11, pero el contador necesita saber qué deuda ya se pagó, para no pagarla dos veces.

**D15. La carpeta de datos, el mes, la tolerancia, los nombres de archivo y el modelo de IA se configuran** en `application.yml` o con argumentos. Nada de eso está fijo en el código de la aplicación (los tests usan un atajo con los valores del enunciado).
*Por qué:* el mismo programa sirve para el cierre del mes siguiente.

**D23. `data/` está incluido en el repositorio.**
*Por qué:* sin los datos, el evaluador no puede correr el comando. Además, ya son públicos en el repositorio del enunciado.

### Tecnología

**D02. Java 21 (versión LTS) con Maven Wrapper.** *(Incluye la antigua D22.)*
*Por qué:* es el stack de quien desarrolla y quien lo tiene que defender. Java 21 es LTS (soporte de largo plazo), así que es la versión más probable en cualquier máquina, y el wrapper evita instalar Maven.
*Descartado:* Python. Tiene más librerías de datos, pero no es el stack propio.

**D03. Spring Boot.**
*Por qué:*
- Da inyección de dependencias: Spring crea las skills y se las pasa al orquestador, que no hace `new`.
- Da configuración externa (`application.yml`).
- Da el arranque con un solo comando.

**D07. Una aplicación propia, sin herramientas visuales de flujos** (n8n o similares).
*Por qué:* se puede testear, versionar y correr con un comando. Con n8n habría que levantar Docker e importar el flujo.

### Arquitectura

**D08. Orquestador determinístico: es código, no IA.** Llama a las skills siempre en el mismo orden.
*Por qué:*
- Con los mismos datos sale siempre el mismo resultado (solo cambia la fecha de generación), y un cierre contable no puede dar distinto en cada corrida.
- No se gastan tokens en decidir un orden que ya se conoce.

*Descartado:* un LLM que elige qué skill llamar. Es más "agéntico", pero impredecible y caro para un flujo fijo.

**D09. Una skill es una clase Java con un contrato común:** la interfaz `Skill<E, S>`, con `S ejecutar(E entrada)` y `nombre()` (el de su carpeta en `skills/`).
*Por qué:* cada skill se puede testear sola y reemplazar sin tocar el resto.
*Aclaración:* "skill" también se usa para archivos que una IA lee y ejecuta. Acá es código, porque lo contable tiene que ser exacto (D04). D10 cubre la otra mitad.

**D10. Cada skill tiene su `skills/<nombre>/SKILL.md`, y un test lo controla.**
- El `SKILL.md` es el contrato: qué recibe, qué devuelve y qué reglas aplica.
- En la skill de IA es además el prompt que se envía, así que el prompt se versiona con el código.
- `SkillsDocumentadasTest` falla si una skill no tiene su `SKILL.md`.

*Por qué:* cualquier persona o agente entiende las skills sin leer el código.

**D14. Proceso batch, sin interfaz web: la interfaz del contador es el Excel.**
*Por qué:* el enunciado pide un comando y un Excel. Una web suma riesgo sin sumar a lo que se evalúa.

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
*Por qué:* el enunciado prohíbe subir credenciales, y el evaluador tiene que poder correrlo sin cuenta.

**D11. Los 7 comprobantes sin texto se leen con IA con visión (Claude).**
- La IA devuelve un JSON con campos fijos y el código lo valida (R23): campos completos, y neto + IVA + otros = total.
- Si no pasa, el comprobante queda para revisión manual. Si pasa, se compara con el libro como cualquier otro, y el Detalle aclara que lo leyó la IA.

*Por qué:* la foto está torcida, y un OCR común confunde dígitos. En contabilidad, un dígito mal es una conciliación mal. El costo son centavos.
*Descartado:* OCR local (Tesseract). Es gratis y no manda datos afuera, pero es menos preciso y hay que instalarlo aparte, lo que rompe el "un solo comando".

**D28. Modelo y datos enviados.**
- Se usa `claude-opus-5-5`, configurable, a través del SDK oficial de Anthropic para Java.
- Se envía solo la imagen del comprobante y el prompt. Ningún otro dato de la empresa (D01).
- *Limitación conocida:* no se pudo probar contra la API real porque no había clave disponible. La validación de la respuesta sí está cubierta con tests que no llaman a la API.

### Resultado para el contador

**D12. El sistema resuelve lo seguro y explica lo dudoso; nunca adivina.** Los casos dudosos van a "Para revisar", con la columna "Dónde está el problema" ("Libro vs. comprobante", "Banco" o "Retención") y una sugerencia. El contador elige "Aceptar la sugerencia", "Rechazar" u "Otra" y deja un comentario.
*Por qué:* automatizar no es sacar al contador del medio. Es ahorrarle el trabajo repetitivo y señalarle con precisión lo que necesita su criterio.

**D13. Dos estados por factura, uno por cada pregunta del enunciado,** en la misma fila: "¿Coincide con el comprobante?" y "¿Está pagada?".
*Por qué:* el contador ve todo lo de una factura en un solo lugar.

**D18. Un Excel de 5 hojas, pensado para alguien no técnico.**
- Pocas columnas, con nombres contables, y los rangos de fechas en los encabezados (por ejemplo "Pagos (01/11 al 30/11)"), calculados a partir del mes.
- El estado se distingue por el **color de la celda**, solo en las columnas de estado. En los documentos se usan emojis (✅ 🟡 🟠 🔴 ⚫) como notación, pero en el Excel no se escriben, porque varios programas (ONLYOFFICE, por ejemplo) los muestran sin color y todos se ven iguales.
- Encabezado fijo y filtros.
- Montos como números con formato `$`, para que se puedan sumar.

"Por proveedor" es una cuenta corriente que se lee de izquierda a derecha. Incluye los saldos del mes anterior, porque en noviembre se pagaron facturas de octubre: sin ellos, esos pagos parecerían pagos sin factura.
*Descartado:* 8 hojas. Había hojas aparte para octubre, para los movimientos sin factura y para las instrucciones. Se fusionaron porque eran más cosas para leer y no más información.

**D21. Tolerancia de $ 1.** Una diferencia menor es redondeo (🟡, con aclaración). Desde $ 1 se revisa (🔴). Es configurable.
*Por qué:* en los datos hay diferencias de centavos ($ 0,30 o $ 0,66), que son redondeo, y una de $ 100, que es plata que hay que explicar.

**D24. Protección contra inyección de fórmulas.** El Excel no tiene ninguna fórmula: todos los valores se escriben como datos. Además, un texto que viene de los datos y empieza con `=`, `+`, `-` o `@` se marca como texto.
*Por qué:* si un concepto bancario manipulado se grabara como fórmula, Excel lo ejecutaría al abrir el archivo (CSV/formula injection). Un test verifica que no haya fórmulas.

**D25. El CUIT se valida contra el padrón de proveedores, no con el dígito verificador.**
*Por qué:* se implementó el dígito verificador y se probó, pero solo 2 de los 32 CUITs de los datos lo cumplen, porque son ficticios. Con datos reales se agregaría.

**D26. Pago de menos o pago parcial: umbral del 1 %.**
- Si lo que falta es menos del 1 % de la factura, se trata como pago de menos: 🔴, porque es un error o un descuento sin nota de crédito.
- Si es más, es un pago parcial: 🟠, y queda saldo.

*Por qué:* nadie paga una cuota del 99,99 %.

**D27. Los pagos que no se pueden explicar se informan, no se fuerzan.**
- Van a "Para revisar" con las facturas pendientes del proveedor como pista.
- Sí se descuentan del saldo del proveedor, porque la plata salió.

*Por qué:* forzar una asignación esconde un error. Al principio eran 4. Leyendo los comprobantes se explicaron 2 (Envases y Telecom). Quedan 2.

## Calidad: cómo se controla que el resultado sea correcto

- **Tests con los datos reales:** 111 tests JUnit. Cada caso que se verificó a mano al estudiar los datos (C01 a C23, en `docs/03-DATOS.md`) es un test, y su nombre lleva el caso y la regla que prueba (por ejemplo `C01_R05_pagoNetoDeRetenciones_Ferreteria`).
- **Controles cruzados en cada corrida:**
  - la suma de lo leído del libro tiene que dar el TOTAL que trae el propio libro;
  - el saldo de las 2 cuentas del banco, recalculado movimiento por movimiento, tiene que coincidir al centavo con el informado.

  Si se pierde o se duplica una fila, salta.
- **Dinero con `BigDecimal`, nunca con `double`.** En `double`, `0.1 + 0.2` da `0.30000000000000004`, y sobre miles de movimientos esos errores se acumulan.
- **Ningún dato se inventa:** un dato faltante se marca como faltante.
- **Un error no frena todo:** un archivo ilegible se informa y el proceso sigue con el resto.
- **Seguridad:** no hay claves en el repositorio y el Excel no tiene fórmulas (D24). Antes de empezar se revisó el repositorio del enunciado: sin macros, sin JavaScript en los PDF y sin hooks de git.
- **Probado desde cero:** antes de entregar, se clonó el repositorio público en una carpeta vacía y se corrió el comando.

## Uso de IA para programar

**Herramienta:** Claude Code (Claude Opus 5.5), un asistente que trabaja en la terminal.

**Forma de trabajo.** El trabajo se dividió en 13 actividades: relevar los datos, diseñar, una por cada skill, el orquestador y la entrega. Cada una tiene su ficha en `docs/historial/`, y se subió al repositorio recién con sus tests en verde. La IA propuso opciones con una recomendación, y las decisiones las tomó el desarrollador.

**Decisiones del desarrollador** (la IA propuso y él decidió o corrigió):
- El orquestador determinístico, también por costo de tokens (D08).
- Preguntó para qué sirve un `SKILL.md` en una skill que es código. Eso llevó a definirlo como contrato y a controlarlo con un test (D10).
- Notó que un solo estado por factura no alcanzaba para las dos preguntas del enunciado (D13).
- La hoja "Por proveedor" salió de releer la pregunta 2 ("qué se pagó a cada proveedor") (D18).
- Señaló que "pagado 12 millones con facturado 9 millones" confundía. De ahí la cuenta corriente leída de izquierda a derecha.
- Pidió "menos es más": de 8 hojas se bajó a 5.
- Pidió nombres contables en las columnas, y que nada dependa de un mes fijo.
- Pidió revisar que el repositorio del enunciado no tuviera contenido malicioso antes de trabajar (D24).

**Errores de la IA que se detectaron y corrigieron:**
- Afirmó que las 32 facturas pendientes de octubre "se pagaron en noviembre". Era falso: eso es justamente lo que hay que averiguar.
- Dijo que una columna del libro venía vacía. En realidad es una fórmula sin valor guardado.
- Propuso validar CUITs con el dígito verificador. Al probarlo con un script, casi ningún CUIT de los datos lo cumplía (D25).
- Escribió en la documentación que los tests usaban *mocks* (objetos falsos), y no era cierto. También dejó fijo en el código el nombre del modelo de IA. Las dos cosas se encontraron en una revisión final que comparó la documentación con el código, y se corrigieron.
- Dos tests propios estaban mal: uno buscaba un proveedor por el comienzo del nombre, y otro probaba una diferencia que entraba en la tolerancia. Los tests lo mostraron y se corrigieron sin tocar la lógica.

**Revisión en frío con un segundo agente.** Al terminar, se le pidió a un agente nuevo, sin el contexto de la conversación, que revisara el repositorio como lo haría un evaluador y que comparara la documentación con el código. Encontró unas 20 inconsistencias, y se corrigieron todas. Por ejemplo:
- una columna "Saldo al 31/12" que en realidad era lo pendiente de pago de la deuda de noviembre;
- un estado documentado que no existía en el código;
- una regla (R06) sin test.

**Cómo se evitó que la IA inventara:**
- Antes de programar cada parte, la IA miró los datos reales con scripts, en vez de suponer formatos.
- Cada afirmación sobre los datos se verificó con un script antes de documentarla.

Así aparecieron casos que no estaban en el primer relevamiento: un impuesto de $ 0 en la columna equivocada del banco, 3 formatos de PDF, un PDF con 2 facturas, un comprobante de otra empresa, un remito, una percepción no registrada y un punto de venta mal tipeado.

**Documentación pensada para retomar el trabajo:**
- `CLAUDE.md` es el punto de entrada para un agente de IA.
- `docs/` tiene el contexto, los datos, la arquitectura y las reglas.

Cualquier persona o agente puede seguir el proyecto sin depender de esta conversación.

## Limitaciones y mejoras futuras

- **Escaneos con IA:** probar contra la API real (D28).
- **Recordar las decisiones del contador:** que la próxima corrida lea lo que se eligió en "Para revisar" y no vuelva a preguntar lo mismo.
- **Cotización del euro:** no está en los datos, así que la factura en EUR no se puede verificar.
- **Código:** `MotorDePagos` (unas 600 líneas) se podría dividir por estrategia de asignación, y los estados de la hoja "Pagos del banco" podrían ser un `enum` como los de "Facturas".
- **Conectores reales** (export del sistema contable, API del banco, mail de proveedores): solo cambiarían las skills `leer-*` (D20).
