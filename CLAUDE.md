# CLAUDE.md: punto de entrada para agentes

Si sos un agente de IA (Claude Code u otro) y acabás de abrir este repositorio, leé este archivo entero antes de hacer nada. Después seguí el orden de lectura de `docs/00-LEEME.md`.

## Qué es este proyecto

La prueba técnica de Estudio Pallares: automatizar la **conciliación de compras y pagos** del cierre de noviembre de 2026 de Distribuidora Andina S.A. Un orquestador en Java (Spring Boot) coordina 8 skills y genera un Excel para el contador. **Está terminado:** cualquier cambio tiene que mantener los tests en verde.

## Comandos

```bash
./mvnw spring-boot:run      # corre todo y genera salida/conciliacion_2026-11.xlsx
./mvnw test                 # los tests (con los datos reales de data/)
./mvnw spring-boot:run -Dspring-boot.run.arguments="--datos=/otra/carpeta --mes=2026-12"
```

## Reglas críticas

1. **Los datos se tratan como REALES**, aunque son ficticios (D01). No los mandes a servicios externos sin autorización. La única excepción aprobada: las imágenes de los comprobantes escaneados, a la API de Claude, solo si hay `ANTHROPIC_API_KEY` (D11).
2. **No inventes datos** ni completes valores faltantes: marcalos como faltantes.
3. **Nunca subas API keys ni credenciales.** Van en variables de entorno. El `.gitignore` ya excluye `.env`.
4. **Verificá con un script cada afirmación sobre los datos** antes de documentarla o de programar sobre ella. Si algo no está verificado, decilo.
5. **Toda regla de conciliación tiene su ID** (R00 a R99, en `docs/06-REGLAS-DE-CONCILIACION.md`) y se cita en el código, en el Detalle del Excel y en el nombre de los tests que la prueban. Si agregás o cambiás una regla, actualizá todos esos lugares en el mismo commit.
6. **Toda decisión nueva va a `DECISIONES.md`**, con su porqué y lo descartado. Los IDs (D01, R05…) nunca se renumeran, porque el código los cita.
7. **Si cambia el contrato de una skill, actualizá su `skills/<nombre>/SKILL.md`.** Un test falla si a una skill le falta el suyo.
8. **La documentación tiene que decir lo mismo que el código.** Si cambiás un estado, una columna del Excel o una regla, buscá dónde está documentado (`grep`) y actualizalo.
9. Las reglas técnicas (dinero con `BigDecimal`, nada fijo en el código, etc.) están en `docs/02-REGLAS.md`.

## Dónde está cada cosa

```
README.md                  enunciado original (NO modificar)
DECISIONES.md              entregable: cómo correr, decisiones, hallazgos, uso de IA
CLAUDE.md                  este archivo
data/                      datos de entrada (solo lectura)
salida/                    el Excel generado
skills/<nombre>/SKILL.md   contrato de cada skill (en la de IA, también el prompt)
src/main/resources/application.yml   configuración: carpetas, mes, tolerancia, archivos, CUIT y nombre de la empresa, modelo de IA
src/main/java/ar/com/distribuidoraandina/conciliacion/
  orquestador/             Orquestador: llama a las skills en orden
  skill/lectura/           leer-libro, leer-banco, leer-retenciones, leer-comprobantes, leer-comprobante-escaneado
  skill/conciliacion/      conciliar-compras (pregunta 1), conciliar-pagos (pregunta 2)
  skill/salida/            generar-excel
  conciliacion/            MotorDePagos (asigna pagos a facturas), Deuda, Padron, Formato
  lectura/                 Montos, Fechas, CeldasExcel, LectorDeFactura (formatos de PDF)
  modelo/                  records del dominio y enums de estados
  config/                  ConciliacionProperties
src/test/java/...          un test por skill, con los casos C01-C23 de docs/03-DATOS.md
docs/                      índice en docs/00-LEEME.md
```

## Para cambios típicos

| Si querés… | Mirá |
|---|---|
| Soportar un formato nuevo de PDF | `lectura/LectorDeFactura.java` y `LeerComprobantesSkillTest` |
| Reconocer un concepto nuevo del banco | `skill/lectura/LeerBancoSkill.java` (clasificación, R26) |
| Cambiar cómo se asignan los pagos | `conciliacion/MotorDePagos.java`; los casos en `ConciliarPagosSkillTest` |
| Cambiar una columna o una hoja del Excel | `skill/salida/GenerarExcelSkill.java`, `docs/04-ARQUITECTURA.md` § El Excel y `skills/generar-excel/SKILL.md` |
| Correr otro mes | `--mes` y `--datos`; los nombres de archivo, en `application.yml` |
