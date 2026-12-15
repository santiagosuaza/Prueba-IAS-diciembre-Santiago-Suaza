package com.ias.prueba.infrastructure.entrypoints.web.reembolso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import tools.jackson.databind.json.JsonMapper;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.reembolso.DecisionRevision;
import com.ias.prueba.domain.model.reembolso.ResolucionRevision;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.in.ResolverRevisionRequest;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.mapper.ReembolsoRestMapper;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** T-05 / T-06: código RE-n ↔ id, request de revisión → dominio y tolerancia a campos desconocidos. */
class ReembolsoRestMapperTest {

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({"RE-7102, 7102", "RE-1, 1", "RE-999999999999999999, 999999999999999999"})
    void dadoCodigoValido_cuandoSeConvierte_entoncesDevuelveElId(String codigo, long id) {
        // Dado / Cuando
        long resultado = ReembolsoRestMapper.aId(codigo);

        // Entonces
        assertEquals(id, resultado);
    }

    @ParameterizedTest(name = "\"{0}\" → 404")
    @ValueSource(strings = {"XX-1", "RE-", "re-7102", "RE-7102x", "RE-1234567890123456789"})
    void dadoCodigoMalFormado_cuandoSeConvierte_entoncesNoEncontrado(String codigo) {
        // Dado / Cuando
        var ex = assertThrows(NoEncontradoException.class, () -> ReembolsoRestMapper.aId(codigo));

        // Entonces
        assertEquals("REEMBOLSO_NO_ENCONTRADO", ex.codigo());
    }

    @Test
    void dadoRequestNegarSinValor_cuandoSeMapea_entoncesResolucionConValorVacio() {
        // Dado
        var request = new ResolverRevisionRequest("negar", null, "no pertinente");

        // Cuando
        ResolucionRevision resolucion = ReembolsoRestMapper.aResolucion(request);

        // Entonces
        assertEquals(new ResolucionRevision(DecisionRevision.NEGAR, Optional.empty(), "no pertinente"), resolucion);
    }

    @Test
    void dadoJsonConCampoDesconocido_cuandoSeDeserializa_entoncesLoIgnora() {
        // Dado
        String json = "{\"decision\":\"aprobar\",\"valor_reconocido\":150000,\"motivo\":\"ok\",\"otro\":1}";

        // Cuando
        var request = JsonMapper.builder().build()
                .readValue(json, ResolverRevisionRequest.class);

        // Entonces
        assertEquals(new ResolverRevisionRequest("aprobar", new BigDecimal("150000"), "ok"), request);
    }
}
