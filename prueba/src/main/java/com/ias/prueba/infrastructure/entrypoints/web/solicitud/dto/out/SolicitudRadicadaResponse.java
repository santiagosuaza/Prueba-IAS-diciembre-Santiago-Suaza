package com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.out;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * Respuesta 201 de POST /solicitudes (Anexo C). total_a_pagar va explícito porque SnakeCaseStrategy convierte
 * totalAPagar en "total_apagar".
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SolicitudRadicadaResponse(
        String id,
        String asociadoId,
        String segmentoAplicado,
        BigDecimal tasaMensual,
        long cuotaCapitalInteres,
        Map<String, Long> seguros,
        long cuotaTotal,
        @JsonProperty("total_a_pagar") long totalAPagar,
        BigDecimal compromiso,
        List<String> advertencias,
        LocalDate vence) {
}
