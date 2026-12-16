# Decisiones

## Cómo correrlo

**Requisito:** Java 21 o superior. No hace falta instalar Maven: el repositorio trae el wrapper (`mvnw`).

```bash
./mvnw spring-boot:run
```

En Windows: `mvnw.cmd spring-boot:run`.

En unos segundos escribe **`salida/conciliacion_2026-11.xlsx`**. El Excel ya generado está incluido en el repositorio.

**Opciones:**

```bash
# Otra carpeta de datos (por ejemplo, el cierre del mes que viene):
./mvnw spring-boot:run -Dspring-boot.run.arguments="--datos=/ruta/a/datos --mes=2026-12"

# Leer también los 7 comprobantes escaneados con IA (opcional, D05/D11):
export ANTHROPIC_API_KEY=...      # nunca se guarda en el repositorio
./mvnw spring-boot:run

# Correr los tests (105, con los casos reales):
./mvnw test
```

**Sin la clave, todo funciona igual**: los escaneados aparecen como "⚫ Falta el comprobante" y van a "Para revisar".

**Qué muestra la consola:** cada skill informa lo que hizo, en orden: cuántas filas leyó, los controles de saldo del banco, cuántas facturas coinciden y cuántos casos quedaron para revisar.

## Decisiones

Cada decisión tiene un ID para poder referenciarla desde el código y la documentación.
Formato: **qué** se decidió · **por qué** · **qué se descartó**.

### Datos

**D01. Los datos se tratan como reales.**
Aunque son ficticios, la solución se diseña como si fueran datos contables reales de un cliente.
- *Por qué:* es lo que pasaría en producción. Condiciona qué se manda a servicios externos (ver D11) y obliga a no inventar valores faltantes.

**D06. Diciembre se usa solo para seguir facturas de noviembre (y saldos de octubre).**
El extracto trae noviembre y diciembre. Los pagos de diciembre no cambian el estado al cierre: una factura pagada el 01/12 figura como "Pendiente al 30/11, pagada el 01/12".
- *Por qué:* el cierre es al 30/11, pero el contador necesita saber qué ya se resolvió después.

**D15. La carpeta de datos es un parámetro** (por defecto `data/`).
- *Por qué:* el mismo programa sirve para cualquier mes, y no hay rutas fijas en el código.

### Tecnología

**D02. Java.**
- *Por qué:* es el stack principal de quien desarrolla y la tiene que poder defender.
- *Descartado:* Python (más librerías de datos, pero no es el stack propio).

**D03. Spring Boot.**
- *Por qué:* da inyección de dependencias (las skills se conectan solas al orquestador y en los tests se reemplazan por mocks), configuración externa (`application.yml`) y un arranque estándar con un solo comando.

**D07. Una aplicación propia, sin herramientas visuales de flujos (n8n o similares).**
- *Por qué:* en Java se puede testear con JUnit, versionar y correr con un comando. Con n8n habría que levantar Docker e importar el flujo, y no es el stack propio.

### Arquitectura

**D08. Orquestador determinístico** (código, no IA).
El orquestador llama a las skills siempre en el mismo orden.
- *Por qué:* (1) **reproducibilidad**: con los mismos datos sale siempre el mismo Excel, y un cierre contable no puede dar distinto en cada corrida; (2) **costo**: no se gastan tokens en decidir un orden que ya se conoce.
- *Descartado:* un orquestador LLM que elige qué skill llamar. Es más "agéntico", pero es impredecible y caro para un flujo fijo.

**D09. Skill = clase Java con un contrato común.**
Todas implementan `Skill<E, S>` con un único método `S ejecutar(E entrada)`, son `@Component` y el orquestador las recibe por inyección.
- *Por qué:* cada skill hace una cosa, se testea sola y se puede reemplazar sin tocar el resto.
- *Aclaración:* "skill" también se usa para archivos `SKILL.md` que una IA lee y ejecuta. Lo interpretamos como componente de código porque los cálculos contables tienen que ser exactos (D04). D10 cubre la otra interpretación.

**D10. Cada skill tiene su `skills/<nombre>/SKILL.md`, controlado por un test.**
- En las skills de código, el `SKILL.md` es el **contrato**: qué recibe, qué devuelve y qué reglas aplica.
- En la skill de IA (`leer-comprobante-escaneado`), el `SKILL.md` es además **el prompt** que se le envía al modelo.
- Un test JUnit (`SkillsDocumentadasTest`) **falla si alguna skill no tiene su `SKILL.md`**.
- *Por qué:* las skills quedan visibles y entendibles sin leer código, para personas y para agentes.
- *Riesgo y mitigación:* que el `.md` y el código se desincronicen. Se mitiga porque el `.md` describe el *qué* (que cambia poco) y no el *cómo*, con el test, y con la regla de actualizarlo en el mismo commit.
- *Descartado:* un único `docs/SKILLS.md`, porque hace menos visibles las skills.

### IA dentro de la solución

**D04. La IA solo lee documentos. Los cruces, montos, retenciones y cotizaciones los calcula el código.**
- *Por qué:* lo contable tiene que ser exacto, explicable y testeable. Un LLM puede equivocarse en una suma sin avisar.

**D05. La API key va por variable de entorno (`ANTHROPIC_API_KEY`), y la solución anda sin ella.**
Sin key, los comprobantes que necesitan IA quedan como "revisión manual". Todo lo demás funciona igual.
- *Por qué:* no se suben credenciales (regla del enunciado), y el evaluador puede correrlo sin cuenta.

**D11. Los 7 comprobantes sin texto (6 escaneos + 1 foto) se leen con IA con visión (Claude).**
- El modelo devuelve un JSON con campos fijos, y **el código lo valida**: neto + IVA = total, CUIT existente en el padrón, coincidencia con el libro. Si algo no cierra → "A revisar", nunca se acepta a ciegas.
- Solo se envían esos 7 archivos (los otros 58 se leen localmente con PDFBox) y solo si hay key (D05).
- *Por qué:* la foto está torcida; un OCR común confunde dígitos, y en contabilidad un dígito mal es una conciliación mal. El costo son centavos.
- *Descartado:* OCR local (Tesseract): gratis y sin enviar datos afuera, pero menos preciso y requiere instalar un programa aparte, lo que complica el "un solo comando". También se descartó dejarlos sin leer (7 de 66 sin conciliar).
- *Consideración de datos (D01):* es el único punto donde datos salen del equipo. Queda acotado y documentado.

### Resultado para el contador

**D12. El sistema resuelve lo seguro y explica lo dudoso; nunca adivina.**
Los casos dudosos van a la hoja "Para revisar" con una **sugerencia** del sistema. El contador elige en una lista desplegable (Aceptar / Rechazar / Corregir) y deja un comentario.
- *Por qué:* automatizar no es sacar al contador del medio. Es ahorrarle el 90 % del trabajo y señalarle con precisión el 10 % que necesita su criterio.

**D13. Dos estados por factura: "¿Coincide con el comprobante?" y "¿Está pagada?".**
El enunciado hace dos preguntas distintas, así que cada factura tiene un estado para cada una, en la misma fila. Valores posibles en `docs/04-ARQUITECTURA.md` § Estados.
- *Por qué una sola fila con los dos:* el contador ve todo de una factura en un lugar. Separarlas en dos hojas lo obligaría a buscar la misma factura dos veces.

**D14. Proceso batch sin frontend: el Excel es la interfaz.**
- *Por qué:* el enunciado pide un comando y un Excel; un frontend agrega riesgo sin sumar a lo que se evalúa.

**D18. Excel de 5 hojas, pensado para que lo lea alguien no técnico.**
Resumen · Por proveedor · Facturas · Pagos del banco · Para revisar. Detalle en `docs/04-ARQUITECTURA.md` § El Excel.
- **"Por proveedor" responde la pregunta 2** ("qué se les pagó y qué queda pendiente") y **"Facturas" responde la pregunta 1**.
- "Por proveedor" es una **cuenta corriente** que se lee de izquierda a derecha: Deuda de octubre · Facturado en noviembre · Pagado en noviembre · Retenciones · **Deuda al 30/11** · Pagado en diciembre · **Deuda al 31/12**. Encabezados en palabras simples. Se probaron signos (+/−/=) y "Más/Menos", y se descartaron porque se leían raro.
- Se incluyen los **saldos de octubre** porque en noviembre se pagaron deudas de octubre. Sin ellos, esos pagos aparecerían como "pagos sin factura".
- Se muestra **diciembre** porque el extracto lo trae: el contador sabe qué deuda del 30/11 ya se pagó y no la paga dos veces. La deuda final se informa "al 31/12" (no "actual"), porque el banco llega solo hasta esa fecha.
- **Legibilidad**: palabras simples, color solo en los estados, pocas columnas. Menos es más.
- *Descartado:* 8 hojas (había hojas separadas para octubre, movimientos sin factura y una de instrucciones). Se fusionaron: eran más cosas para leer y no más información.

**D19. Catálogo de reglas con ID y trazabilidad de punta a punta.**
Las reglas de conciliación están en `docs/06-REGLAS-DE-CONCILIACION.md` (R00 a R99). Cada ID aparece en el documento, en el código, en el test y **en la explicación de cada fila del Excel**.
- *Por qué:* el contador ve *por qué* el sistema concluye algo; el evaluador puede seguir cualquier fila hasta su regla, su código y su test; un agente sabe qué tocar cuando algo cambia.
- Incluye la **regla de doble dirección (R01)**: libro → comprobante y comprobante → libro; factura → banco y banco → factura. Así aparecen las compras sin registrar y los pagos sin factura.
- Incluye la **red de seguridad (R99)**: lo que no se reconoce con certeza va a revisión. Por eso no hace falta prever todos los casos posibles.

**D20. Arquitectura en capas adaptada a un proceso batch.**
Modelo · Lectura · Conciliación · Salida · Orquestador. El orquestador organiza el flujo; las capas, el código.
- *Por qué:* las skills de conciliación no saben de archivos. Si mañana los datos llegan por API, solo cambian las skills `leer-*`.
- *Descartado:* controller/service/repository, porque no hay web ni base de datos.

**D21. Tolerancia de diferencias: menos de $1 es redondeo (🟡, con aclaración); desde $1 se revisa (🔴).**
- *Por qué:* hay pagos con diferencias de centavos ($0,30; $0,66), que son redondeo, y uno de $100, que es plata que hay que explicar. Es configurable en `application.yml`.

**D22. Java 21 (LTS) con Maven Wrapper.**
- *Por qué:* LTS = versión con soporte largo, la más probable en la máquina del evaluador. El wrapper descarga Maven solo, así que no hay que instalarlo.

**D23. `data/` se incluye en el repo de entrega.**
- *Por qué:* sin los datos, el evaluador no puede correr el comando único. Además ya son públicos en el repo del enunciado.

**D25. El CUIT se valida contra el padrón, no con el dígito verificador.**
El dígito verificador (último dígito del CUIT, calculado con los otros 10) es el control habitual para detectar CUITs mal tipeados. Se implementó y se probó: el algoritmo es correcto (con el CUIT real de AFIP da válido), pero **solo 2 de los 32 CUITs de los datos lo cumplen**, porque son ficticios. Aplicarlo marcaría a casi todos los proveedores como inválidos.
- *Decisión:* un CUIT es correcto si existe en el padrón de proveedores (R17).
- *Con datos reales:* se agregaría el control del dígito verificador.

**D26. Pago de menos vs. pago parcial: umbral del 1 %.**
Si un pago no llega al total de la factura, hay dos lecturas posibles: un **pago parcial** (se paga el resto después, como Distrib. Eléctrica, 50 %) o un **error / descuento no documentado** (Serv. Informáticos: faltan $100 de $1.063.020,91).
- *Decisión:* si lo que falta es menos del 1 % de la factura → 🔴 "se pagó de menos" a revisar (R10). Si es más → 🟠 pago parcial con saldo (R09).
- *Por qué:* nadie paga una cuota del 99,99 %; una diferencia chica es casi siempre un error o un descuento que necesita nota de crédito.

**D27. Movimientos sin explicación (P6): se informan, no se fuerzan.**
4 débitos a proveedores no coinciden con ninguna factura: CUIT 30628599205 (17/11, $696.406, no está en el padrón), cheque 18022617 (04/12, $258.676), Envases Litoral (09/12, $1.075.062,59) y Telecomunicaciones Pampa (16/12, $409.623,71). Se probaron todas las combinaciones de facturas, notas de crédito y retenciones del proveedor, y ninguna da el importe.
- *Decisión:* van a "Para revisar" como "Pago sin factura" (R25) con las facturas pendientes del proveedor como pista. Sí se descuentan de la cuenta corriente, porque la plata salió.
- *Actualización (A07/A09):* leyendo los comprobantes se explicaron 2. Envases pagó el total del comprobante FA 12605, que incluye una percepción que el libro no registró; Telecom pagó la FA 0003-00001597, que es de diciembre. Quedan 2 sin explicar: el CUIT desconocido y el cheque.

**D28. Modelo de IA para los escaneos y qué se le manda.**
- *Modelo:* `claude-opus-5-5` (visión), a través del SDK oficial de Anthropic para Java.
- *Qué se envía:* solo la imagen del comprobante (el PDF escaneado convertido a PNG, o la foto) y el prompt, que es la sección "Prompt" de `skills/leer-comprobante-escaneado/SKILL.md`. Ningún otro dato de la empresa (D01).
- *Validación (R23):* la respuesta tiene que ser un JSON completo, y neto + IVA + otros tributos tiene que ser igual al total. Si no, el escaneo queda para revisión manual. Después se compara con el libro como cualquier otro comprobante.
- *Límite conocido:* no se pudo probar con la API real durante el desarrollo, porque no había clave disponible. La validación sí está probada con tests que no llaman a la API.

**D29. Hallazgos al leer los comprobantes.**
Leer los PDF mostró casos que no se veían en el libro ni en el banco: un comprobante a nombre de otra empresa, un remito, una factura de diciembre, un archivo con 2 facturas, una copia y un punto de venta mal tipeado en el libro. Cada uno tiene su estado en el Excel (ver A07).

**D24. La salida se protege contra inyección de fórmulas.**
Si un texto que viene de los datos empieza con `=`, `+`, `-` o `@`, se escribe como texto en el Excel y no como fórmula.
- *Por qué:* buena práctica de seguridad: un concepto bancario o un nombre manipulado podría ejecutarse como fórmula al abrir el Excel. Los datos actuales se revisaron y están limpios (sin macros, sin JavaScript en los PDF, sin hooks de git).

### Forma de trabajo

**D16. El uso de IA para programar se documenta con evidencia** (sección siguiente): qué se le pidió, qué propuso y qué se corrigió o rechazó.

**D17. Desarrollo por actividades, con tests JUnit por skill usando casos reales de los datos** (`docs/03-DATOS.md` § Casos verificados).

### Mejoras futuras (pensadas y dejadas fuera por el plazo)

- Que la siguiente corrida lea las decisiones del contador en "Para revisar" y no le vuelva a preguntar lo mismo.
- Conectores reales: export del sistema contable, API del banco, bandeja de mail de proveedores. Solo cambiarían las skills `leer-*` (separación de responsabilidades).
- Un frontend web para subir archivos y ver resultados.
- Cotización del euro (no está en los datos) para verificar facturas en EUR.

## Uso de IA para programar

**Herramienta:** Claude Code (Claude Opus 5.5), como asistente en la terminal.

**Cómo se usó:**
- **Relevamiento de datos:** la IA leyó los archivos de `data/` y armó el inventario de trampas (`docs/03-DATOS.md`). Las cuentas de los casos clave se **verificaron con un script**, no se tomaron de memoria.
- **Diseño:** la IA propuso opciones con una recomendación y las decisiones las tomó el desarrollador. Ejemplos de criterio propio:
  - Se eligió el orquestador determinístico, también por costo de tokens (D08).
  - Se cuestionó para qué sirve un `SKILL.md` en una skill que es código. Eso llevó a definirlo como contrato y a agregar un test que lo controle (D10).
  - Se detectó que un único estado por factura no alcanzaba para las dos preguntas del enunciado (D13).
  - La hoja "Por proveedor" surgió de releer la pregunta 2 ("qué se pagó **a cada proveedor**") (D18).
  - Al revisar el Excel propuesto, el desarrollador señaló que "pagado 12 millones con facturado 9 millones" confundía. Eso llevó a la cuenta corriente leída de izquierda a derecha. También rechazó los signos y el "Más/Menos" en los encabezados por poco claros (D18).
  - Se pidió "menos es más": se bajó de 8 a 5 hojas (D18).
  - Se pidió revisar que el repo no tuviera contenido malicioso antes de trabajar (D24).
- **Errores de la IA que se corrigieron:** la IA afirmó que las 32 facturas pendientes de octubre "se pagaron en noviembre" (falso: es lo que hay que averiguar). También dijo que la columna Saldo venía vacía, cuando en realidad es una fórmula sin valor guardado. Por eso cada afirmación sobre los datos se verifica con un script antes de documentarla.
  También propuso validar CUITs con el dígito verificador; al probarlo con un script resultó que solo 2 de 32 CUITs de los datos lo cumplen, y se reemplazó por la validación contra el padrón (D25).
- **Documentación para agentes:** `CLAUDE.md` + `docs/` permiten que cualquier agente o persona retome el trabajo con todo el contexto.
- **Código:** la IA escribió el código y los tests, una actividad a la vez (`docs/actividades/`), con un commit por actividad. Cómo se controló que fuera correcto:
  - **Tests con los datos reales:** 105 tests JUnit. Cada caso verificado a mano (C01 a C23 de `docs/03-DATOS.md`) es un test, y cada regla aparece en el nombre del test (D19).
  - **Controles cruzados** dentro del propio programa: la suma de lo leído del libro tiene que dar el TOTAL que trae el libro, y el saldo de las 2 cuentas del banco tiene que cerrar al centavo. Si se pierde o se duplica una fila, salta.
  - **Antes de escribir cada parte, la IA miró los datos reales** con scripts, en lugar de suponer formatos. Así aparecieron cosas que no estaban en el relevamiento inicial: un impuesto de $0 en la columna equivocada del banco, 3 formatos de PDF distintos, un PDF con 2 facturas, un comprobante a nombre de otra empresa, un remito, una percepción no registrada y un punto de venta mal tipeado (D29).
  - **Errores de la IA detectados por los tests:** al cambiar un texto quedó un test desactualizado, y dos tests propios estaban mal (buscaban un proveedor por el comienzo del nombre, y probaban una diferencia que entraba en la tolerancia). Se corrigieron sin tocar la lógica.
  - **Revisión del resultado:** cada hoja del Excel se revisó con los datos generados. Por ejemplo, se encontraron casos repetidos en "Para revisar" y una nota de crédito sin aplicar que no se informaba, y se corrigieron.
  - **Prueba desde cero:** antes de entregar, se clonó el repositorio público en una carpeta vacía y se corrió el comando único.
