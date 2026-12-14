package com.ias.prueba.infrastructure.entrypoints.web.autenticacion.dto.out;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Respuesta 200 de POST /auth/login: access_token, token_type y expires_in (segundos). */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
}
