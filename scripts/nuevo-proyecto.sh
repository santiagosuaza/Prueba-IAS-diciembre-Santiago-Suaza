#!/usr/bin/env bash
# Genera el esqueleto Spring Boot desde start.spring.io (versión estable vigente) y lo deja
# configurado contra el Docker de este kit.
# Uso: ./scripts/nuevo-proyecto.sh <artifactId> [paquete-base]
#   ej: ./scripts/nuevo-proyecto.sh reservas co.com.ias.reservas
# Ensáyalo ANTES de la prueba para descargar dependencias y calentar la caché de Maven.
set -euo pipefail
NAME="${1:?Uso: $0 <artifactId> [paquete]}"
PKG="${2:-co.com.ias.${NAME//-/}}"
DEPS="web,validation,data-jpa,mysql,flyway,actuator,data-redis,cache,testcontainers,lombok"

curl -fsSL https://start.spring.io/starter.zip \
  -d type=maven-project -d language=java -d javaVersion=21 \
  -d groupId=co.com.ias -d artifactId="$NAME" -d name="$NAME" \
  -d packageName="$PKG" -d dependencies="$DEPS" -o "$NAME.zip"
unzip -q "$NAME.zip" -d "$NAME" && rm "$NAME.zip"

# Config apuntando al docker-compose del kit
RES="$NAME/src/main/resources"
rm -f "$RES/application.properties"
cat > "$RES/application.yml" <<'YML'
spring:
  application:
    name: app
  datasource:
    url: jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3306}/${DB_NAME:app}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Bogota
    username: ${DB_USER:app}
    password: ${DB_PASSWORD:app}
    hikari:
      maximum-pool-size: 10
  jpa:
    open-in-view: false            # evita consultas perezosas fuera de la transacción
    hibernate:
      ddl-auto: validate           # el esquema lo manda Flyway, Hibernate solo valida
    properties:
      hibernate:
        jdbc.time_zone: America/Bogota
  flyway:
    enabled: true
    locations: classpath:db/migration
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
  cache:
    type: redis
server:
  port: 8080
  error:
    include-stacktrace: never
    include-message: never
management:
  endpoints:
    web:
      exposure:
        include: health,info
YML
mkdir -p "$RES/db/migration"
cat > "$RES/db/migration/V1__esquema_inicial.sql" <<'SQL'
-- Reemplazar con el modelo del reto. Ver skill persistencia-mysql-jpa.
CREATE TABLE IF NOT EXISTS ejemplo (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  nombre      VARCHAR(120) NOT NULL,
  version     BIGINT       NOT NULL DEFAULT 0,
  creado_en   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;
SQL

# OpenAPI / Swagger UI (no está en Initializr)
python3 - "$NAME/pom.xml" <<'PY' || echo "Agrega springdoc-openapi-starter-webmvc-ui manualmente al pom.xml"
import sys,re
p=sys.argv[1]; s=open(p,encoding='utf-8').read()
dep="""		<dependency>
			<groupId>org.springdoc</groupId>
			<artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
			<version>${springdoc.version}</version>
		</dependency>
"""
if 'springdoc' not in s:
    s=s.replace('<dependencies>\n','<dependencies>\n'+dep,1)
    # 2.8.x para Spring Boot 3.x, 3.x para Spring Boot 4.x
    boot=re.search(r'<artifactId>spring-boot-starter-parent</artifactId>\s*<version>(\d+)',s)
    ver='3.0.0' if boot and boot.group(1)=='4' else '2.8.13'
    s=s.replace('</properties>',f'\t<springdoc.version>{ver}</springdoc.version>\n\t</properties>',1)
open(p,'w',encoding='utf-8').write(s)
PY

mkdir -p "$NAME/.claude" && cp -r "$(dirname "$0")/../_claude/." "$NAME/.claude/" 2>/dev/null || true
cp "$(dirname "$0")/../CLAUDE.md" "$NAME/" 2>/dev/null || true
cp -r "$(dirname "$0")/../docs" "$NAME/" 2>/dev/null || true

cd "$NAME"
git init -q && git add . && git commit -qm "chore: esqueleto inicial Spring Boot" || true
echo "Proyecto creado en ./$NAME"
echo "Siguiente: cd $NAME && ./mvnw -q -DskipTests package && ./mvnw spring-boot:run"
echo "Nota: si springdoc falla al compilar, revisa la versión compatible con tu Spring Boot en https://springdoc.org"
