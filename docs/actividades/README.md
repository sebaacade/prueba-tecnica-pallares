# Actividades: tablero

> Una actividad por vez. Al terminar una: actualizar su **Estado** acá y en su ficha, y registrar decisiones en `../../DECISIONES.md`.
> Estados: ⬜ pendiente · 🟦 en curso · ✅ hecha · ⛔ bloqueada

| ID | Actividad | Estado | Depende de |
|---|---|---|---|
| A01 | [Relevamiento de datos](A01-relevamiento-datos.md) | ✅ | — |
| A02 | [Diseño y documentación inicial](A02-diseno-documentacion.md) | ✅ | A01 |
| A03 | [Esqueleto del proyecto](A03-esqueleto-proyecto.md) | ⬜ | A02 |
| A04 | [Skill leer-libro](A04-skill-leer-libro.md) | ⬜ | A03 |
| A05 | [Skill leer-banco](A05-skill-leer-banco.md) | ⬜ | A03 |
| A06 | [Skill leer-retenciones](A06-skill-leer-retenciones.md) | ⬜ | A03 |
| A07 | [Skill leer-comprobantes (PDF con texto)](A07-skill-leer-comprobantes.md) | ⬜ | A03 |
| A08 | [Skill leer-comprobante-escaneado (IA)](A08-skill-leer-comprobante-escaneado.md) | ⬜ | A07 |
| A09 | [Skill conciliar-compras](A09-skill-conciliar-compras.md) | ⬜ | A04, A07, A08 |
| A10 | [Skill conciliar-pagos](A10-skill-conciliar-pagos.md) | ⬜ | A04, A05, A06 |
| A11 | [Skill generar-excel](A11-skill-generar-excel.md) | ⬜ | A09, A10 |
| A12 | [Orquestador y comando único](A12-orquestador-comando.md) | ⬜ | A04 a A11 |
| A13 | [Entrega](A13-entrega.md) | ⬜ | A12 |

**Orden sugerido por el plazo:** A03 → A04 → A05 → A06 → A10 (pagos, lo que más valor da) → A07 → A09 → A11 → A12 → A08 (IA, al final porque tiene fallback) → A13.

## Plantilla de ficha

Cada ficha tiene: **Objetivo · Lee antes · Entrada/Salida · Reglas y trampas que tiene que cubrir · Pasos · Tests · Terminada cuando · Notas/decisiones**.
