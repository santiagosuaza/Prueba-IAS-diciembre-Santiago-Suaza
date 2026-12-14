package com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.out;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * Respuesta 200 de GET /solicitudes/{id} (Anexo C). total_a_pagar va explícito porque SnakeCaseStrategy convierte
 * totalAPagar en "total_apagar".
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SolicitudResponse(
        String id,
        String estado,
        String agencia,
        String analista,
        OffsetDateTime radicada,
        LocalDate vence,
        long monto,
        int plazoMeses,
        String segmentoAplicado,
        BigDecimal tasaMensual,
        long cuotaCapitalInteres,
        Map<String, Long> seguros,
        long cuotaTotal,
        @JsonProperty("total_a_pagar") long totalAPagar,
        BigDecimal compromiso,
        List<String> advertencias,
        AsociadoResponse asociado) {
}
