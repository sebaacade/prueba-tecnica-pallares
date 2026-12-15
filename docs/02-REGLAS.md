# 02: Reglas

## A. Reglas de trabajo (con Sebas)

| Regla | Detalle |
|---|---|
| Sebas decide | El agente propone opciones con una recomendación y su porqué. La decisión es de Sebas. |
| Permiso antes de tocar archivos | Crear, modificar o borrar: siempre con OK previo. |
| Paso a paso | Una actividad por vez. Al cerrarla se actualiza su ficha y el tablero. |
| Explicar lo que se nombra | Término nuevo = qué es + ejemplo concreto. Si es contable, va al glosario. |
| Veredicto primero | Al corregir algo de Sebas, arrancar por "está bien", "bien con detalles" o "tiene un error". |
| Honestidad | Si algo no está verificado, se dice. Nunca presentar una suposición como un hecho. |

## B. Reglas de datos

| Regla | Detalle |
|---|---|
| Datos tratados como reales | No mandarlos a servicios externos sin autorización (excepción aprobada: D11). |
| No inventar | Si falta un dato, el sistema lo marca como faltante. Nunca lo rellena. |
| `data/` es de solo lectura | El programa nunca modifica las entradas. |
| Montos con `BigDecimal` | Nunca `double` para dinero: `0.1 + 0.2` en `double` da `0.30000000000000004`. |
| Comparar montos con tolerancia explícita | La tolerancia es configurable y está documentada (ver P2 en `00-LEEME.md`). |

## C. Reglas de código (buenas prácticas)

0. **Toda regla de conciliación tiene su ID** de `06-REGLAS-DE-CONCILIACION.md`, y ese ID aparece en el código (`// Regla R05`), en el nombre del test y en el Detalle del Excel (D19).
1. **Cada skill implementa `Skill<E, S>`**, hace **una sola cosa** y tiene **su test JUnit**.
2. **Cada skill tiene su `skills/<nombre>/SKILL.md`** con el contrato (qué recibe, qué devuelve, qué reglas aplica). Describe el *qué*, no el *cómo*. Un test (`SkillsDocumentadasTest`) falla si falta alguno (D10).
3. **Si cambia el contrato de una skill, su `SKILL.md` se actualiza en el mismo commit.**
4. **Tests con casos reales de los datos.** Los casos esperados están en `03-DATOS.md` § Casos verificados.
5. **Nada fijo en el código**: rutas, tolerancias, nombre del modelo de IA → `application.yml` o argumentos.
6. **Inyección de dependencias** (Spring): las skills no se crean con `new`; Spring las inyecta. Así los tests pueden usar *mocks*.
7. **Errores que no frenan todo**: si un comprobante no se puede leer, se registra como excepción y el proceso sigue.
8. **Logs claros** en cada paso del orquestador: qué skill corre, cuántos registros procesó, cuántas excepciones.
9. **Nombres en español** para el dominio (`Factura`, `MovimientoBanco`, `Retencion`), porque el negocio y el contador hablan en español.
10. **Commits chicos y descriptivos**, uno por paso lógico.

## D. Reglas para el Excel (lo lee un contador, no un programador)

1. **Menos es más**: 5 hojas, pocas columnas, nada redundante.
2. **Palabras simples.** "Le debemos", no "saldo acreedor". Sin términos técnicos ni de sistemas.
3. **Cada fila se explica sola** en la columna "Detalle", como lo diría una persona, y termina con su regla: "(R05)".
4. **Color solo en las columnas de estado.**
5. Encabezados fijos, filtros, montos en formato argentino.
6. Los textos que vienen de los datos se escriben como texto, nunca como fórmula (D24).

## E. Reglas para la IA dentro de la solución

- Solo se usa para **leer** comprobantes sin texto (D04, D11). **Nunca calcula ni concilia.**
- Su respuesta es **estructurada** (JSON con campos fijos) y **el código la valida**: neto + IVA = total, dígito verificador del CUIT, coincidencia con el libro.
- Sin key → no falla: los escaneos van a "revisión manual".
- El prompt vive en `skills/leer-comprobante-escaneado/SKILL.md`, versionado como el código.
