package com.ias.prueba.infrastructure.entrypoints.web.autenticacion.dto.in;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Cuerpo de POST /auth/login (ADR-018). La clave tiene máximo 72 caracteres (límite de BCrypt) y nunca se imprime. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record LoginRequest(
        @NotBlank @Size(max = 50) String usuario,
        @NotBlank @Size(max = 72) String clave) {

    @Override
    public String toString() {
        return "LoginRequest[usuario=" + usuario + ", clave=****]";
    }
}
