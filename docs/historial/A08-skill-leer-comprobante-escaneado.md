# A08: Skill leer-comprobante-escaneado (IA con visión) ✅

**Objetivo:** extraer los mismos campos que A07 de los 6 `scan_*.pdf` y la foto JPG, usando Claude con visión (D11).

**Lee antes:** `../../DECISIONES.md` D04, D05, D11; `../02-REGLAS.md` § D.

**Diseño:**
- El prompt vive en `skills/leer-comprobante-escaneado/SKILL.md`; el código lo carga desde ahí.
- Respuesta con *structured output* (JSON con campos fijos).
- SDK oficial de Anthropic para Java; key desde `ANTHROPIC_API_KEY`; el modelo se configura en `application.yml`.
- **Validación en código**: neto + IVA = total; CUIT existente en el padrón; coincidencia con el libro. Si falla → "A revisar".
- Sin key → devuelve "revisión manual" para cada archivo, sin error.
- Solo se envían estos 7 archivos (D01).

**Tests (sin llamar a la API, con mock):** sin key → revisión manual; respuesta válida → aceptada; respuesta con total inconsistente → A revisar; CUIT que no está en el padrón → A revisar.

**Terminada cuando:** tests verdes + una corrida real con key verificada a mano contra las imágenes.

> **Nota de cierre:** se terminó con los tests de la validación (R23) en verde. La corrida real con clave **quedó pendiente**, porque no había una clave disponible. Está declarado en `DECISIONES.md` (D28).
