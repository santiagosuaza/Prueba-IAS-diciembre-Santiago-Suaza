package com.ias.prueba.infrastructure.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bloque "seguridad" de application.yml: secreto y vigencia del JWT, y usuarios de demostración con su clave en
 * hash BCrypt (ADR-018). Nunca hay claves en texto plano.
 */
@ConfigurationProperties(prefix = "seguridad")
public record SeguridadProperties(Jwt jwt, List<UsuarioDemo> usuarios) {

    public SeguridadProperties {
        usuarios = usuarios == null ? List.of() : List.copyOf(usuarios);
    }

    /** toString no expone el secreto HS256. */
    public record Jwt(String secreto, int vigenciaHoras) {

        @Override
        public String toString() {
            return "Jwt[secreto=****, vigenciaHoras=" + vigenciaHoras + "]";
        }
    }

    /** La clave es el hash con prefijo de algoritmo ({bcrypt}...). toString no la expone. */
    public record UsuarioDemo(String usuario, String clave, String agencia, String rol) {

        @Override
        public String toString() {
            return "UsuarioDemo[usuario=" + usuario + ", agencia=" + agencia + ", rol=" + rol + "]";
        }
    }
}
