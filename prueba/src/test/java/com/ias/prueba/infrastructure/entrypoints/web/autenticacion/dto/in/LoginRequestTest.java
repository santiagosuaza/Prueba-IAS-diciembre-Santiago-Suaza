package com.ias.prueba.infrastructure.entrypoints.web.autenticacion.dto.in;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Contrato de entrada del login: campos desconocidos ignorados y la clave nunca aparece en toString (logs). */
class LoginRequestTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void dadoJsonConCampoDesconocido_cuandoSeDeserializa_entoncesSeAceptaConUsuarioYClave() {
        // Dado
        String json = "{\"usuario\":\"l.rendon\",\"clave\":\"demo1234\",\"dispositivo\":\"postman\"}";

        // Cuando
        LoginRequest request = mapper.readValue(json, LoginRequest.class);

        // Entonces
        assertEquals("l.rendon", request.usuario());
        assertEquals("demo1234", request.clave());
    }

    @Test
    void dadoRequestConClave_cuandoSeConvierteATexto_entoncesNoContieneLaClave() {
        // Dado
        var request = new LoginRequest("l.rendon", "demo1234");

        // Cuando
        String texto = request.toString();

        // Entonces
        assertEquals("LoginRequest[usuario=l.rendon, clave=****]", texto);
        assertFalse(texto.contains("demo1234"));
    }
}
