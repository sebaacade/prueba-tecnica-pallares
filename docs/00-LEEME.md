# 00: Leeme primero

Índice de la documentación. **Para evaluar la entrega alcanza con `../DECISIONES.md` y el Excel de `../salida/`.** Esta carpeta es para entender o modificar la solución en profundidad.

## Orden de lectura

| # | Archivo | Para qué |
|---|---|---|
| 1 | `../CLAUDE.md` | Si sos un agente de IA: reglas y mapa del proyecto |
| 2 | `01-CONTEXTO.md` | Qué hay que resolver y entregar |
| 3 | `../DECISIONES.md` | Cómo correrlo, qué se decidió y por qué, qué se encontró en los datos |
| 4 | `03-DATOS.md` | Qué trae cada archivo de `data/` y sus casos difíciles. Clave antes de tocar una skill `leer-*` |
| 5 | `06-REGLAS-DE-CONCILIACION.md` | Qué verifica el sistema (R00 a R99). Clave antes de tocar una skill `conciliar-*` |
| 6 | `04-ARQUITECTURA.md` | Cómo está armado: skills, mapa del código, estados y el Excel |
| 7 | `02-REGLAS.md` | Reglas técnicas para modificar el código |
| 8 | `05-GLOSARIO.md` | Términos contables y técnicos |
| — | `historial/` | Cómo se construyó, actividad por actividad (registro, no hace falta leerlo) |

## Estado

- **Terminado y entregado** el 2026-12-15. `./mvnw spring-boot:run` genera el Excel, y los tests (`./mvnw test`) están en verde.
- **Pendiente:** probar la lectura de escaneos con una clave real de la API (D28).

## Preguntas que surgieron durante el desarrollo

| # | Pregunta | Respuesta |
|---|---|---|
| P1 | ¿Cuántos estados tiene una factura? | Dos, uno por pregunta (D13) |
| P2 | ¿Desde cuánto una diferencia deja de ser redondeo? | $ 1 (D21) |
| P3 | ¿`data/` va al repositorio? | Sí (D23) |
| P4 | ¿Dónde se publica? | https://github.com/sebaacade/prueba-tecnica-pallares |
| P5 | ¿Qué versión de Java? | Java 21 (D02) |
| P6 | ¿Qué son los 4 pagos que no coinciden con ninguna factura? | 2 se explicaron con los comprobantes; los otros 2 van a "Para revisar" (D27) |
