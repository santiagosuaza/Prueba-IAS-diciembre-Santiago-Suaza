package com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.out;

import java.time.LocalDate;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Asociado dentro de GET /solicitudes/{id} (Anexo C). Documento y celular ya enmascarados (RN-13). */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AsociadoResponse(
        String id,
        String tipoDocumento,
        String documento,
        String nombres,
        String celular,
        String correo,
        String pagadoraId,
        LocalDate fechaIngreso,
        String tipoContrato,
        long salarioNeto,
        long descuentosVigentes) {
}
