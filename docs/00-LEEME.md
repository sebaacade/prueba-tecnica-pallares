# 00: Leeme primero

## Orden de lectura

1. `../CLAUDE.md`: reglas críticas.
2. `01-CONTEXTO.md`: qué hay que resolver y entregar.
3. `../DECISIONES.md`: todo lo decidido y por qué (D01 a D24).
4. `02-REGLAS.md`: cómo se trabaja.
5. `03-DATOS.md`: los datos y sus trampas. **Clave antes de programar cualquier skill.**
6. `06-REGLAS-DE-CONCILIACION.md`: qué verifica el sistema (R00 a R99). **Clave para las skills de conciliación.**
7. `04-ARQUITECTURA.md`: cómo está armada la solución y cómo es el Excel.
8. `actividades/README.md`: en qué estamos.
9. `05-GLOSARIO.md`: cuando aparezca un término que no conocés.

## Estado actual

- **Fecha:** 2026-12-15. **Plazo de entrega:** hoy, antes de las 24:00.
- **Hecho:** A01 (relevamiento de datos) y A02 (diseño y documentación). Revisión de seguridad del repo: limpio.
- **Estado:** terminado y entregable. `./mvnw spring-boot:run` genera el Excel; 105 tests en verde. Pendiente opcional: probar la lectura de escaneos con una clave real (D28).

## Preguntas abiertas

| # | Pregunta | Estado |
|---|---|---|
| P1 | Estados de factura | ✅ Resuelta → D13 |
| P2 | Tolerancia de redondeo | ✅ Resuelta → D21 |
| P3 | ¿`data/` va al repo? | ✅ Sí → D23 |
| P4 | Repo propio y público en GitHub | ✅ https://github.com/sebaacade/prueba-tecnica-pallares (`origin`). El repo del enunciado quedó como remoto `enunciado` |
| P5 | Versión de Java | ✅ Java 21 → D22 |
| P6 | Movimientos sin explicar: CUIT 30628599205 (17/11, 696.406), cheque N° 18022617 (04/12, 258.676), Envases 09/12 (1.075.062,59), Telecom 16/12 (409.623,71) | ✅ Resuelto (D27): Envases y Telecom se explicaron con los comprobantes; los otros 2 van a "Para revisar" |
