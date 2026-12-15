package com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.in;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Cuerpo del POST /reembolsos/{reembolso}/revision (RF-03). valor_reconocido lo exige el dominio al aprobar. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ResolverRevisionRequest(
        @JsonProperty("decision") @NotBlank @Pattern(regexp = "^(aprobar|negar)$") String decision,
        @JsonProperty("valor_reconocido") @Positive @Digits(integer = 12, fraction = 0) BigDecimal valorReconocido,
        @JsonProperty("motivo") @NotBlank @Size(max = 200) String motivo) {
}
