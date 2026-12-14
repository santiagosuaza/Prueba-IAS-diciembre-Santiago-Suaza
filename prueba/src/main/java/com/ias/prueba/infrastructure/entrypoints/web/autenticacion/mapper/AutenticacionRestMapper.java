package com.ias.prueba.infrastructure.entrypoints.web.autenticacion.mapper;

import com.ias.prueba.domain.model.analista.TokenAcceso;
import com.ias.prueba.infrastructure.entrypoints.web.autenticacion.dto.out.LoginResponse;

/** Convierte el token de dominio en la respuesta REST. Sin lógica de negocio. */
public final class AutenticacionRestMapper {

    static final String TIPO_TOKEN = "Bearer";

    private AutenticacionRestMapper() {
    }

    public static LoginResponse aResponse(TokenAcceso token) {
        return new LoginResponse(token.valor(), TIPO_TOKEN, token.expiraEnSegundos());
    }
}
