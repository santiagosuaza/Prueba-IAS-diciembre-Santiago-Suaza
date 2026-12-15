package com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.out;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

/** Respuesta de la radicación y de la revisión: campos literales del enunciado (RF-01). Valores null en revisión. */
public record ReembolsoResponse(
        @JsonProperty("reembolso") String reembolso,
        @JsonProperty("decision") String decision,
        @JsonProperty("motivo") String motivo,
        @JsonProperty("valor_reconocido") BigDecimal valorReconocido,
        @JsonProperty("deducible_aplicado") BigDecimal deducibleAplicado,
        @JsonProperty("coaseguro") BigDecimal coaseguro,
        @JsonProperty("valor_a_pagar") BigDecimal valorAPagar,
        @JsonProperty("estado") String estado) {
}
