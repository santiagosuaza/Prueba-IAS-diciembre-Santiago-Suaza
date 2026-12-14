package com.ias.prueba.infrastructure.entrypoints.web.autenticacion.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ias.prueba.domain.model.analista.TokenAcceso;
import com.ias.prueba.infrastructure.entrypoints.web.autenticacion.dto.out.LoginResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** TokenAcceso → LoginResponse campo a campo, con token_type fijo Bearer y nombres snake_case en el JSON. */
class AutenticacionRestMapperTest {

    @Test
    void dadoTokenDeDominio_cuandoSeMapea_entoncesRespuestaConTokenBearerYVigencia() {
        // Dado
        var token = new TokenAcceso("abc.def.ghi", 28_800);

        // Cuando
        LoginResponse respuesta = AutenticacionRestMapper.aResponse(token);

        // Entonces
        assertEquals(new LoginResponse("abc.def.ghi", "Bearer", 28_800), respuesta);
    }

    @Test
    void dadoRespuestaMapeada_cuandoSeSerializa_entoncesCamposEnSnakeCase() {
        // Dado
        LoginResponse respuesta = AutenticacionRestMapper.aResponse(new TokenAcceso("abc.def.ghi", 3_600));

        // Cuando
        String json = JsonMapper.builder().build().writeValueAsString(respuesta);

        // Entonces
        assertEquals("{\"access_token\":\"abc.def.ghi\",\"token_type\":\"Bearer\",\"expires_in\":3600}", json);
    }
}
