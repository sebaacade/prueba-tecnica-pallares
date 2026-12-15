# CLAUDE.md: punto de entrada para agentes

> Si sos un agente (Claude Code u otro) y acabás de abrir este repo, **leé este archivo entero antes de hacer nada.**
> Después seguí el orden de lectura de `docs/00-LEEME.md`.

## Qué es este proyecto

Es la prueba técnica de **Estudio Pallares**: automatizar la **conciliación de compras y pagos** del cierre de noviembre de 2026 de *Distribuidora Andina S.A.*

## Reglas críticas (no negociables)

1. **El desarrollador toma las decisiones de diseño.** Proponé opciones con una recomendación y su porqué.
2. **Los datos son ficticios, pero se tratan como REALES.**
   - No los mandes a servicios externos sin autorización explícita. La única excepción aprobada está en la decisión D11 de `DECISIONES.md`: los comprobantes escaneados se envían a la API de Claude solo si hay key configurada.
   - No inventes datos ni "completes" valores faltantes.
3. **Nunca subas API keys ni credenciales.** Van en variables de entorno (`ANTHROPIC_API_KEY`). El `.gitignore` ya excluye `.env`.
4. **Toda decisión nueva va a `DECISIONES.md`**, con su porqué y las alternativas descartadas. Es la fuente única de verdad: no se duplican decisiones en otros archivos, se referencian por su ID (D01, D02…).
5. **Una actividad por vez** (ver `docs/actividades/`).
6. **Verificá cada afirmación sobre los datos** con un script antes de documentarla o programar sobre ella. Si algo no está verificado, decilo.
7. **Toda regla de conciliación tiene su ID** (`docs/06-REGLAS-DE-CONCILIACION.md`) y se cita en el código, el test y el Excel.
8. **Buenas prácticas siempre**: tests JUnit por skill, nada de rutas ni valores fijos en el código, nombres claros, commits chicos con mensaje descriptivo. Detalle en `docs/02-REGLAS.md`.
9. **Al terminar una actividad**: actualizá su estado en `docs/actividades/README.md` y registrá cualquier decisión en `DECISIONES.md`.

## Mapa del repo

```
README.md                  enunciado original (NO modificar)
DECISIONES.md              entregable: cómo correr + decisiones + uso de IA
CLAUDE.md                  este archivo
docs/
  00-LEEME.md              índice, estado actual, preguntas abiertas
  01-CONTEXTO.md           el problema, la empresa, los entregables
  02-REGLAS.md             reglas de datos, código, Excel e IA
  03-DATOS.md              qué hay en cada archivo de data/ y sus trampas
  04-ARQUITECTURA.md       orquestador, skills, estados, Excel de salida
  05-GLOSARIO.md           términos contables y técnicos
  06-REGLAS-DE-CONCILIACION.md  catálogo de reglas R00-R99 (trazabilidad)
  actividades/             una ficha por actividad, con estado
data/                      datos de entrada (no modificar)
salida/                    acá se genera el Excel
skills/                    un SKILL.md por skill (contrato; ver skills/README.md)
src/                       código Java (Spring Boot)
```
