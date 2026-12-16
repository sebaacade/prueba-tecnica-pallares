# 02: Reglas técnicas

Las reglas de **conciliación** (qué verifica el sistema) están en `06-REGLAS-DE-CONCILIACION.md`. Acá están las reglas para **construir y modificar** el código.

## Datos

| Regla | Por qué |
|---|---|
| **Los datos se tratan como reales** (D01) | No se mandan a servicios externos. La única excepción aprobada son las imágenes de los escaneos, con clave (D11) |
| **No inventar** | Un dato que falta se marca como faltante. Nunca se completa ni se supone |
| **`data/` es de solo lectura** | El programa nunca modifica los archivos de entrada |
| **Dinero con `BigDecimal`, nunca con `double`** | `double` redondea en binario (`0.1 + 0.2` = `0.30000000000000004`), y en miles de movimientos el error se acumula |
| **Comparar montos con una tolerancia explícita** | La tolerancia es configurable y está documentada (D21) |

## Código

1. **Cada regla de conciliación tiene su ID** (R00 a R99) y se cita en el código (`// Regla R05`), en el nombre del test y en el Detalle del Excel (D19).
2. **Cada skill implementa `Skill<E, S>`**, hace una sola cosa y tiene su test.
3. **Cada skill tiene su `skills/<nombre>/SKILL.md`** con el contrato: qué recibe, qué devuelve y qué reglas aplica. Si cambia el contrato, el `SKILL.md` se actualiza en el mismo commit. `SkillsDocumentadasTest` falla si falta alguno (D10).
4. **Tests con los datos reales:** cada caso de `03-DATOS.md` § Casos verificados (C01 a C23) es un test.
5. **Nada fijo en el código:** carpetas, mes, tolerancia, nombres de archivo, CUIT y nombre de la empresa, y modelo de IA van en `application.yml` o como argumentos (D15).
6. **Un error no frena todo:** si un archivo no se puede leer, se informa y el proceso sigue con el resto.
7. **Logs claros:** cada skill informa qué leyó o resolvió y cuántos problemas encontró.
8. **El Excel no tiene fórmulas,** y los textos que vienen de los datos se escriben como texto (D24).

## IA dentro de la solución

- Solo **lee** comprobantes sin texto (D04, D11). **Nunca calcula ni concilia.**
- Responde un JSON con campos fijos, y **el código lo valida** (R23).
- Sin clave, no falla: los escaneos quedan para revisión manual (D05).
- El prompt es la sección "Prompt" de `skills/leer-comprobante-escaneado/SKILL.md`.
