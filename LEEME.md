# Kit para la prueba técnica (Java + Spring Boot + MySQL + Redis + Claude Code)

## Antes del día de la prueba (no consume el tiempo del reto)
1. Instalar: **JDK 21**, **Git**, **Docker Desktop** (con WSL2 en Windows), **Node.js** y **Claude Code** (`npm i -g @anthropic-ai/claude-code`), un IDE (IntelliJ/VS Code).
2. **Instalar los skills** (una vez): `powershell -ExecutionPolicy Bypass -File scripts\instalar-skills.ps1` → copia `_claude\` a `.claude\`.
3. En esta carpeta: `copy .env.example .env` (o `cp`) y `docker compose up -d`.
4. Verificar: `powershell -ExecutionPolicy Bypass -File scripts\verificar-entorno.ps1` (o `./scripts/verificar-entorno.sh` en Git Bash/WSL).
5. **Ensayo general** (ya hecho): el proyecto `prueba/` (Gradle + WebFlux + R2DBC) compila y pasa sus pruebas con `cd prueba; .\gradlew.bat build`, así Gradle y las dependencias quedan en caché para el día del reto.
6. Abrir `claude` en esta carpeta y escribir `/` para comprobar que aparecen los skills.

## El día de la prueba
1. `docker compose up -d` y verificar entorno **antes** de llenar el formulario.
2. Llenar el formulario → descargar reto → leer el enunciado y archivo de preparación.
3. Trabajar sobre el proyecto `prueba/` (ya creado y configurado contra `pt-mysql`). Si el reto trae su propio proyecto, copiar dentro `_claude/` como `.claude/`, `CLAUDE.md` y `docs/`, y ajustar el stack en `CLAUDE.md`.
4. Abrir Claude Code en la raíz del kit y escribir `/planificar <ruta del enunciado>`. Luego `/desarrollar`, `/probar` y `/revisar` (ver `CLAUDE.md`).
5. Seguir el flujo con tiempos de `CLAUDE.md`. Terminar con `docs/CHECKLIST-ENTREGA.md`.
6. Después de entregar: skill `preparar-sustentacion`.

## Contenido
| Ruta | Qué es |
|---|---|
| `docker-compose.yml` | MySQL 8.4 (3306), Redis 7.4 (6379), Adminer (http://localhost:8081), RabbitMQ opcional (`--profile mq`) |
| `prueba/` | Proyecto Spring Boot 4 reactivo (Gradle + WebFlux + R2DBC + Flyway) donde se implementa el reto |
| `CLAUDE.md` | Contexto, reglas, stack (ADR-003), arquitectura, agentes/comandos y flujo con tiempos para Claude Code |
| `_claude/` → `.claude/` | settings.json + 4 agentes (planificador, desarrollador, tester, revisor) + 4 comandos (`/planificar`, `/desarrollar`, `/probar`, `/revisar`) + 9 skills: analizar-reto, arquitectura-hexagonal-spring, persistencia-mysql-r2dbc, pruebas-calidad, seguridad-api, concurrencia-redis-cache, diagnostico-problemas, documentacion-entrega, preparar-sustentacion |
| `scripts/` | Verificación del entorno. `nuevo-proyecto.sh` es del kit anterior (Maven + MVC): no usarlo |
| `docs/` | Criterios obligatorios de revisión, decisiones (ADR-001..003), riesgos, checklist de entrega |

Credenciales locales: MySQL `app`/`app` (root/root), BD `app` y `app_test`. Adminer: servidor `mysql`.

> Regla de oro: si el enunciado dice algo distinto a este kit, se sigue el enunciado.
