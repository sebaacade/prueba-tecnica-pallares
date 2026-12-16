# 04: Arquitectura

> Acá está el *cómo*. El *por qué* de cada decisión está en `../DECISIONES.md`, y las reglas que aplica cada skill, en `06-REGLAS-DE-CONCILIACION.md`.

## Vista general

Es un **proceso por lotes (batch)**: se ejecuta, procesa todo de una vez y termina. No hay interfaz web: **la interfaz del contador es el Excel** (D14).

```
./mvnw spring-boot:run   [--datos=/ruta] [--mes=AAAA-MM]
        │
        ▼
   Orquestador  (determinístico: siempre el mismo orden, D08)
        │
        ├─ 1. leer-libro                  → facturas del mes, saldos del mes anterior, padrón, cotizaciones
        ├─ 2. leer-banco                  → movimientos limpios (ARS y USD); solo los pagos a proveedores siguen
        ├─ 3. leer-retenciones            → retenciones practicadas
        ├─ 4. leer-comprobantes           → PDF con texto (PDFBox)
        ├─ 5. leer-comprobante-escaneado  → escaneos y fotos (IA con visión, D11); sin clave no hace nada
        ├─ 6. conciliar-compras           → pregunta 1: libro ↔ comprobantes (R02, R04, R16-R23)
        ├─ 7. conciliar-pagos             → pregunta 2: facturas ↔ banco y saldo por proveedor (R03, R05-R15, R24-R26)
        └─ 8. generar-excel               → salida/conciliacion_<mes>.xlsx
```

`conciliar-compras` va antes que `conciliar-pagos` porque le pasa los comprobantes que no están en el libro. Así, un pago del banco se puede explicar con un comprobante sin registrar (como el de Limpieza Total).

## Mapa del código

Todo está bajo `src/main/java/ar/com/distribuidoraandina/conciliacion/`.

| Paquete | Qué tiene | Archivos principales |
|---|---|---|
| `orquestador` | Coordina las skills. No tiene lógica de negocio | `Orquestador` |
| `skill` | La interfaz común `Skill<E, S>` | `Skill` |
| `skill.lectura` | Las skills `leer-*`: las únicas que saben de archivos | `LeerLibroSkill`, `LeerBancoSkill`, `LeerRetencionesSkill`, `LeerComprobantesSkill`, `LeerComprobanteEscaneadoSkill` |
| `skill.conciliacion` | Las skills que aplican las reglas | `ConciliarComprasSkill`, `ConciliarPagosSkill` |
| `skill.salida` | El Excel | `GenerarExcelSkill` |
| `conciliacion` | El motor de pagos y sus piezas | `MotorDePagos` (asignación de pagos), `Deuda` (una factura mientras se le aplican pagos), `Padron` (búsqueda de proveedores), `Formato` |
| `lectura` | Utilidades para interpretar los datos | `Montos` (formato argentino), `Fechas` (formatos mezclados), `CeldasExcel`, `LectorDeFactura` (los 3 formatos de PDF) |
| `modelo` | Los datos del dominio, como `record` inmutables, y los estados como `enum` | `FacturaLibro`, `Comprobante`, `MovimientoBanco`, `Retencion`, `Proveedor`, `Cuit`, `EstadoComprobante`, `EstadoPago`, `Origen` |
| `config` | La configuración de `application.yml` | `ConciliacionProperties` |

Los tests están en `src/test/java/...` con la misma estructura: un test por skill, más los de las utilidades.

## Qué es cada pieza

- **Skill:** una clase que implementa `Skill<E, S>`, con `S ejecutar(E entrada)` y `nombre()`, y está anotada con `@Component`. Hace una sola cosa. Tiene su test y su `skills/<nombre>/SKILL.md` (D09, D10).
- **Orquestador:** recibe las skills por inyección de dependencias (Spring las crea y se las pasa) y las llama en orden. Se puede desactivar con `conciliacion.ejecutar=false`: lo usan los tests que levantan Spring, para no correr todo el proceso.
- **`SKILL.md`:** el contrato de la skill. En `leer-comprobante-escaneado` es además el prompt que se envía a la IA.

## Estados (D13)

Cada factura tiene **dos estados**, uno por cada pregunta del enunciado.

**¿Coincide con el comprobante?** (pregunta 1; `EstadoComprobante`)

| Valor | Cuándo |
|---|---|
| ✅ Coincide | Libro y comprobante coinciden en todos los campos (R04) |
| 🟡 Coincide, con aclaración | Coincide, pero algo merece una aclaración: redondeo, moneda extranjera, otro período, leído por IA (R10, R16, R22, R23) |
| 🔴 No coincide | Hay una diferencia en algún campo, y el Detalle dice cuál (R04, R17, R18, R19) |
| 🔴 No está en el libro | Hay comprobante pero no hay registro (R21) |
| ⚫ Falta el comprobante | No hay archivo, o es ilegible o un escaneo sin leer (R20) |
| — No se registra | Remito, copia o comprobante a nombre de otra empresa |
| No aplica: factura de octubre | Saldo pendiente del mes anterior: su comprobante no se pide. No es un valor del `enum`: lo escribe el Excel, con el nombre del mes |

**¿Está pagada?** (pregunta 2, al cierre; `EstadoPago`)

| Valor | Cuándo |
|---|---|
| ✅ Pagada | Pagos + retenciones + notas de crédito = total, hasta el cierre (R05) |
| 🟡 Pagada, con aclaración | Pagada, pero con algo para mirar: redondeo, cheque asignado por importe (R10, R11) |
| 🟡 Pagada después del cierre | Impaga al cierre y pagada después (R14) |
| 🟠 Pagada en parte | Queda saldo (R09) |
| ⬜ Sin pagar | Sin pagos |
| 🔴 Revisar pago | Diferencia de $ 1 o más, pago duplicado, total del libro mal, o cualquier caso dudoso (R10, R13, R99) |
| ✅ Nota de crédito aplicada | La NC se descontó de un pago |
| ⬜ Nota de crédito sin aplicar | La NC todavía no se usó: es saldo a favor de Distribuidora Andina (el proveedor se lo debe) |

## El Excel de salida (D18)

| Hoja | Columnas |
|---|---|
| **Resumen** | Saldo con proveedores al cierre · pagos posteriores · pendiente de pago al final del mes siguiente · casos para revisar · conteo de cada estado · cómo leer el Excel |
| **Por proveedor** | Proveedor · Saldo al inicio · Compras · Pagos · Retenciones (las tres con el rango de fechas del mes) · Saldo al cierre · Pagos del mes siguiente (con su rango) · Pendiente al final del mes siguiente (no incluye compras de ese mes). Con una fila de TOTAL. Las fechas y los meses de los encabezados se calculan a partir del mes que se cierra |
| **Facturas** | Fecha · Proveedor · Factura · Importe · ¿Coincide con el comprobante? · ¿Está pagada? · Detalle |
| **Pagos del banco** | Fecha · Concepto bancario · Importe · Proveedor · Factura que cancela · Estado · Detalle |
| **Para revisar** | N° · Tipo de control (Libro vs. comprobante / Banco / Retención) · Proveedor · Problema detectado · Sugerencia del sistema · Decisión (lista desplegable) · Comentario |

Formato:
- encabezado fijo, filtros y anchos ajustados;
- el estado se muestra con el color de la celda, sin el emoji (algunos programas los muestran sin color); en este documento los emojis son solo notación;
- montos como números con formato `$`;
- ninguna fórmula (D24).

## Tecnologías

| Para qué | Qué |
|---|---|
| Lenguaje y framework | Java 21 + Spring Boot (D02, D03) |
| Build y comando único | Maven Wrapper (`mvnw`): no hace falta tener Maven instalado |
| Excel (leer y escribir) | Apache POI |
| PDF con texto | Apache PDFBox |
| CSV en Latin-1 | `java.nio` con ISO-8859-1 |
| IA con visión | SDK oficial de Anthropic para Java (D28) |
| Tests | JUnit 5 + AssertJ, con los datos reales |
