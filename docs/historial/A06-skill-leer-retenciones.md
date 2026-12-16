# A06: Skill leer-retenciones ✅

**Objetivo:** leer el CSV de retenciones.

**Lee antes:** `../03-DATOS.md` § 4.

**Casos difíciles:** codificación **ISO-8859-1**; separador `;`; números `1.166.929,63` y `2,00%`; comprobante vacío (Climatización) → se deja vacío y lo resuelve conciliar-pagos por la base imponible.

**Tests:** acentos bien leídos ("FERRETERÍA"); montos; la fila sin comprobante queda vacía (sin inventar).

**Terminada cuando:** tests verdes + `skills/leer-retenciones/SKILL.md`.

**Resultado (2026-12-15):** `LeerRetencionesSkill`. Lee las 8 retenciones con los acentos correctos (Latin-1); las 2 de Climatización sin comprobante quedan vacías, sin adivinar (las resuelve R07 en A10).
