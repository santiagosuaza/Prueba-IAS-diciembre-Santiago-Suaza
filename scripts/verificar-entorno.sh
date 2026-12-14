#!/usr/bin/env bash
# Verifica que el equipo esté listo ANTES de abrir el formulario del reto.
set -u
ok()   { printf "  [OK]   %s\n" "$1"; }
fail() { printf "  [FALTA] %s\n" "$1"; FALLOS=$((FALLOS+1)); }
FALLOS=0

echo "== Herramientas =="
command -v java   >/dev/null && ok "Java: $(java -version 2>&1 | head -1)" || fail "Java 21+ (JDK)"
command -v mvn    >/dev/null && ok "Maven: $(mvn -v 2>/dev/null | head -1)" || echo "  [INFO] Maven global no encontrado (se puede usar ./mvnw del proyecto)"
command -v git    >/dev/null && ok "Git: $(git --version)" || fail "Git"
command -v docker >/dev/null && ok "Docker: $(docker --version)" || fail "Docker"
docker compose version >/dev/null 2>&1 && ok "Docker Compose v2" || fail "Docker Compose v2"
command -v claude >/dev/null && ok "Claude Code: $(claude --version 2>/dev/null)" || fail "Claude Code CLI (npm i -g @anthropic-ai/claude-code)"
command -v curl   >/dev/null && ok "curl" || fail "curl"

echo "== Docker =="
docker info >/dev/null 2>&1 && ok "Daemon de Docker corriendo" || fail "Daemon de Docker apagado (abrir Docker Desktop)"

echo "== Contenedores =="
for c in pt-mysql pt-redis; do
  st=$(docker inspect -f '{{.State.Health.Status}}' "$c" 2>/dev/null || echo "no existe")
  [ "$st" = "healthy" ] && ok "$c healthy" || fail "$c ($st) -> docker compose up -d"
done
docker exec pt-mysql mysql -uapp -papp -e "SELECT 1" app >/dev/null 2>&1 && ok "Login MySQL app/app" || fail "Login MySQL app/app"
docker exec pt-redis redis-cli ping 2>/dev/null | grep -q PONG && ok "Redis PONG" || fail "Redis no responde"

echo "== Puertos libres para la app =="
(command -v lsof >/dev/null && lsof -i :8080 >/dev/null 2>&1) && fail "Puerto 8080 ocupado" || ok "Puerto 8080 libre"

echo
[ "$FALLOS" -eq 0 ] && echo "LISTO para iniciar la prueba." || echo "Hay $FALLOS pendiente(s). Resuélvelos antes de abrir el formulario."
exit "$FALLOS"
