# 04: Arquitectura

> Las decisiones detrás de este diseño están en `../DECISIONES.md`. Las reglas que aplica cada skill están en `06-REGLAS-DE-CONCILIACION.md`. Acá está el *cómo*.

## Vista general

Es un **proceso por lotes (batch)**: se ejecuta, procesa todo de una vez y termina. No hay frontend: **la interfaz del contador es el Excel** (D14).

```
./mvnw spring-boot:run   (opcional: --datos=/ruta/a/carpeta, por defecto data/)
        │
        ▼
   Orquestador  (determinístico: siempre el mismo orden, D08)
        │
        ├─ 1. leer-libro                  → facturas nov + saldos oct + padrón + cotizaciones
        ├─ 2. leer-banco                  → movimientos limpios (ARS + USD)
        ├─ 3. leer-retenciones            → retenciones
        ├─ 4. leer-comprobantes           → PDF con texto (PDFBox)
        ├─ 5. leer-comprobante-escaneado  → escaneos/JPG (IA con visión, D11); sin key → revisión manual
        ├─ 6. conciliar-compras           → pregunta 1 (R02, R04, R16-R23)
        ├─ 7. conciliar-pagos             → pregunta 2 (R03, R05-R15, R24-R26)
        └─ 8. generar-excel               → salida/conciliacion_2026-11.xlsx
```

## Capas (D20)

El orquestador organiza el **flujo**; las capas organizan el **código**. No se usa controller/service/repository porque no hay web ni base de datos.

| Capa | Paquete | Qué tiene |
|---|---|---|
| Modelo (dominio) | `modelo` | `Factura`, `Comprobante`, `MovimientoBanco`, `Retencion`, `Proveedor`, estados |
| Lectura (entrada) | `skill.lectura` | Las skills `leer-*`: son las únicas que saben de archivos |
| Conciliación (lógica) | `skill.conciliacion` | Las reglas R*. No saben de archivos ni de Excel |
| Salida | `skill.salida` | `generar-excel` |
| Aplicación | `orquestador` | Coordina; sin lógica de negocio |

## Qué es cada pieza

- **Skill**: clase Java que implementa `Skill<E, S>` (método `S ejecutar(E entrada)`), anotada con `@Component`. Hace una sola cosa. Tiene su test JUnit y su `skills/<nombre>/SKILL.md` (D09, D10).
- **Orquestador**: recibe las skills por inyección de dependencias y las llama en orden. Solo coordina, registra logs y maneja errores.
- **`SKILL.md`**: el contrato de la skill. En `leer-comprobante-escaneado` es además **el prompt**.

## Estados (D13)

Cada factura tiene **dos estados**, uno por cada pregunta del enunciado.

**¿Coincide con el comprobante?** (pregunta 1)
| Valor | Cuándo |
|---|---|
| ✅ Coincide | R04 se cumple |
| 🟡 Coincide, con aclaración | Coincide, pero hubo que deducir o aclarar algo (R16, R22) |
| 🔴 No coincide | Diferencia en algún campo (R04, R18, R19, R23) |
| 🔴 No está en el libro | Hay comprobante pero no registro (R21) |
| ⚫ Falta el comprobante | No hay archivo o es ilegible (R20) |
| — Mes anterior | Saldos de octubre (no se pide su comprobante) |

**¿Está pagada?** (pregunta 2)
| Valor | Cuándo |
|---|---|
| ✅ Pagada | R05 hasta el 30/11 |
| 🟡 Pagada en diciembre | Impaga al 30/11, pagada después (R14) |
| 🟠 Pagada en parte | Queda saldo (R09) |
| ⬜ Sin pagar | Sin pagos |
| 🔴 Revisar pago | R10 (≥ $1), R13, o cualquier R99 |

## El Excel de salida (D18)

**Principios de legibilidad** (lo va a leer un contador, no un programador):
- **5 hojas**, como máximo ~7-8 columnas cada una. Menos es más.
- **Palabras simples**, sin términos técnicos. El "Detalle" se escribe como lo diría una persona.
- **Color solo en las columnas de estado**: el ojo va directo ahí.
- Encabezado fijo, filtros activados, ancho de columnas ajustado, texto largo con ajuste de línea.
- Montos en formato argentino: `$ 1.411.984,85`.
- Toda explicación termina con su regla: "(R05)".

### Hoja 1: Resumen
Arriba, 3 líneas de "Cómo leer este Excel". Debajo:
| | Importe |
|---|---|
| Le debíamos a proveedores al 30/11 | $ … |
| De eso, pagado en diciembre | $ … |
| **Le debemos al 31/12** | **$ …** |
| **Casos para revisar** | **N** → hoja "Para revisar" |

### Hoja 2: Por proveedor (responde la pregunta 2)
Es la **cuenta corriente del proveedor**: se lee de izquierda a derecha como una cuenta. Los signos del encabezado dicen si la columna **suma (+)**, **resta (−)** o es **el resultado (=)**.

| Proveedor | (+) Le debíamos de octubre | (+) Nos facturó en noviembre | (−) Le pagamos en noviembre | (−) Retenciones | **(=) Le debemos al 30/11** | (−) Le pagamos en diciembre | **(=) Le debemos al 31/12** |
|---|---|---|---|---|---|---|---|
| Ferretería Ind. Rosario | 5.627.302,00 | 9.974.772,51 | 12.829.684,06 | 40.842,53 | **2.731.547,92** | 2.731.547,92 | **0,00** |

(Ejemplo calculado a mano con los datos reales.)

### Hoja 3: Facturas (responde la pregunta 1, con el detalle de pago)
Una fila por factura: noviembre + saldos de octubre + comprobantes que no están en el libro.
| Fecha | Proveedor | Factura | Importe | ¿Coincide con el comprobante? | ¿Está pagada? | Detalle |
|---|---|---|---|---|---|---|
| 04/11 | Ferretería | FA 0001-00013556 | 1.411.984,85 | ✅ Coincide | ✅ Pagada | 24/11: $1.371.142,32 + retenciones $40.842,53 (R05) |
| 10/11 | Seguridad Integral | FA 0005-00023516 | 1.736.775,51 | 🔴 No coincide | ✅ Pagada | La factura dice $1.376.775,51: error de tipeo en el libro (R04) |
| 30/11 | Limpieza Total | FA 0001-00015880 | 151.181,03 | 🔴 No está en el libro | 🟡 Pagada en diciembre | Llegó la factura y se pagó el 14/12, pero no se registró (R21) |

### Hoja 4: Pagos del banco (dirección inversa: banco → factura)
Solo los débitos a proveedores (R26).
| Fecha | Cómo aparece en el banco | Importe | Proveedor | Paga la factura | Estado |
|---|---|---|---|---|---|
| 16/11 | TRF INMEDIATA CUIT 30539970005 | 6.213.947,73 | Papelera del Sur | FA 16291, 1505 y 10564 | ✅ (R08) |
| 16/11 | CHEQUE N° 86123753 | 1.878.460,85 | Distrib. Eléctrica Norte | FA 15563 | 🟡 El cheque no dice a quién (R11) |
| 17/11 | TRF INMEDIATA CUIT 30628599205 | 696.406,00 | ¿? | — | 🔴 No sabemos a quién se pagó (R25) |

### Hoja 5: Para revisar (la lista de tareas del contador, D12)
Todo lo 🔴 y lo 🟡 que necesita confirmación, de las dos preguntas juntas.
| N° | Tema | Proveedor | Qué pasa | Qué sugiere el sistema | Decisión ▼ | Comentario |
|---|---|---|---|---|---|---|
| 1 | Factura | Seguridad Integral | El libro dice $1.736.775,51 y la factura $1.376.775,51 | Corregir el libro | Aceptar / Rechazar / Otra | |
| 2 | Pago | Mant. Edilicio Sur | Se pagaron $1.482.310,55 dos veces (15/12 y 21/12) | Pedir la devolución al proveedor | ▼ | |

"Decisión" es una lista desplegable dentro del Excel.

## Tecnologías previstas

| Para qué | Qué |
|---|---|
| Lenguaje / framework | Java 21 + Spring Boot (D02, D03, D22) |
| Build y comando único | Maven Wrapper (`mvnw`): no hace falta tener Maven instalado |
| Excel | Apache POI |
| PDF | Apache PDFBox |
| CSV en Latin-1 | `java.nio` con `ISO-8859-1` |
| IA con visión | SDK oficial de Anthropic para Java |
| Tests | JUnit 5 + Mockito |
