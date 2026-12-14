package com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.in;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Contrato de entrada: snake_case y campos desconocidos ignorados (ignoreUnknown), con un mapper plano. */
class RadicarSolicitudRequestTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void dadoJsonConCampoDesconocido_cuandoSeDeserializa_entoncesSeAceptaYMapeaSnakeCase() {
        // Dado
        String json = """
                {"asociado": {"tipo_documento": "CC", "documento": "1020456789", "nombres": "Natalia",
                  "celular": "3157782210", "correo": "n@correo.co", "pagadora_id": "PAG-02",
                  "fecha_ingreso": "2024-06-01", "tipo_contrato": "INDEFINIDO",
                  "salario_neto": 4200000, "descuentos_vigentes": 950000, "otro": 1},
                 "monto": 20000000, "plazo_meses": 36, "canal": "web"}
                """;

        // Cuando
        RadicarSolicitudRequest request = mapper.readValue(json, RadicarSolicitudRequest.class);

        // Entonces
        assertEquals(20_000_000L, request.monto());
        assertEquals(36, request.plazoMeses());
        assertEquals("PAG-02", request.asociado().pagadoraId());
        assertEquals(LocalDate.of(2024, 6, 1), request.asociado().fechaIngreso());
        assertEquals(950_000L, request.asociado().descuentosVigentes());
    }
}
