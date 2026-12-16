# Skills

Cada carpeta es una skill del sistema y tiene su `SKILL.md` con el **contrato**: qué hace, qué recibe, qué devuelve y qué reglas aplica (las de `docs/06-REGLAS-DE-CONCILIACION.md`).

- **Acá no hay código.** El código de cada skill es una clase Java en `src/main/java/ar/com/distribuidoraandina/conciliacion/skill/` (por ejemplo, `leer-banco` → `skill/lectura/LeerBancoSkill.java`). El `SKILL.md` describe el *qué*, no el *cómo* (D10).
- En `leer-comprobante-escaneado`, el `SKILL.md` es además **el prompt** que se le envía a la IA (D11).
- El test `SkillsDocumentadasTest` falla si una skill no tiene su `SKILL.md`.

El orquestador las ejecuta en este orden (D08):

| # | Skill | Qué hace |
|---|---|---|
| 1 | `leer-libro` | Lee el libro de compras, los saldos del mes anterior, el padrón y las cotizaciones |
| 2 | `leer-banco` | Lee el extracto bancario (ARS y USD) y deja solo los pagos a proveedores |
| 3 | `leer-retenciones` | Lee las retenciones practicadas |
| 4 | `leer-comprobantes` | Lee los PDF con texto |
| 5 | `leer-comprobante-escaneado` | Lee escaneos y fotos con IA (solo si hay `ANTHROPIC_API_KEY`) |
| 6 | `conciliar-compras` | Pregunta 1: ¿el libro coincide con los comprobantes? |
| 7 | `conciliar-pagos` | Pregunta 2: ¿qué se pagó y qué queda pendiente? |
| 8 | `generar-excel` | Arma el Excel para el contador |

