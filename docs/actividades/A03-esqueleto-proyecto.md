# A03: Esqueleto del proyecto ⬜

**Objetivo:** un proyecto Spring Boot que compila, corre con `./mvnw spring-boot:run` y no hace nada todavía.

**Lee antes:** `../04-ARQUITECTURA.md`, `../02-REGLAS.md` § C.

**Pasos:**
1. Generar el proyecto Spring Boot (Maven, Java según P5) con Maven Wrapper incluido.
2. Dependencias: Apache POI, Apache PDFBox, SDK de Anthropic para Java, JUnit 5, Mockito.
3. Paquetes: `skill` (interfaz), `skill.lectura`, `skill.conciliacion`, `skill.salida`, `modelo`, `orquestador`, `config`.
4. Interfaz `Skill<E, S>` con `S ejecutar(E entrada)`.
5. `application.yml` con: carpeta de datos (`data`), carpeta de salida (`salida`), tolerancia, modelo de IA.
6. Aplicación no web (`spring.main.web-application-type=none`) que arranca el orquestador con un `CommandLineRunner` y termina.
7. Carpeta `skills/` en la raíz + test `SkillsDocumentadasTest`: por cada bean que implementa `Skill`, existe `skills/<nombre>/SKILL.md`.
8. Revisar `.gitignore` (agregar `target/`, `salida/*.xlsx` si se decide no versionar intermedios).

**Tests:** el contexto de Spring levanta (`@SpringBootTest`); `SkillsDocumentadasTest` pasa.

**Terminada cuando:** `./mvnw test` y `./mvnw spring-boot:run` corren sin errores.
