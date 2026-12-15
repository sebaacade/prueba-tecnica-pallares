# 01: Contexto

## La empresa y el problema

**Distribuidora Andina S.A.** (CUIT 30-63380612-9) tiene que **cerrar noviembre de 2026**. El equipo contable necesita responder dos preguntas:

1. **¿Lo registrado en el libro de compras coincide con los comprobantes de los proveedores?**
2. **¿Qué se les pagó a los proveedores y qué queda pendiente**, según el banco?

Hoy lo hacen a mano y les lleva días. El objetivo es automatizarlo.

## Quién evalúa

Estudio Pallares y Asociados. La entrega es el link a un repo **público** de GitHub, por mail a `estudiopallaresyasociados@gmail.com`, **antes de las 24:00 del 2026-12-15**.

## Entregables (del enunciado, `README.md`)

1. **Una solución construida como un sistema de agentes**: un orquestador que coordina *skills*. El diseño, las skills y las tecnologías son libres.
2. **Un Excel con la conciliación**, en `salida/`. Lo usa el **contador** para cerrar el mes. El contenido, la estructura y el formato son libres.
3. **`DECISIONES.md`**: cómo correrlo, las decisiones tomadas y cómo se usó IA para programar.

## Reglas del enunciado

- Lenguaje, frameworks y librerías libres.
- Se puede usar IA dentro de la solución y para programar. Si se usa para programar, se cuenta cómo.
- **Tiene que ejecutarse con UN SOLO COMANDO.**
- **No se suben API keys ni credenciales.**

## Lo que esto significa en la práctica

- El "usuario final" es un contador, no un programador. El Excel tiene que ser **autoexplicativo**: qué está bien, qué hay que mirar y por qué.
- Los datos están armados con **trampas a propósito** (ver `03-DATOS.md`). La evaluación seguramente mira cuántas detecta la solución y cómo las explica.
- DECISIONES.md pesa tanto como el código: muestra criterio.
