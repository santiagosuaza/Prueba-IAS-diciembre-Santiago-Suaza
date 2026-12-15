package com.ias.prueba.domain.model.reembolso;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.LiquidacionAsegurado;
import com.ias.prueba.domain.model.asegurado.PeriodoVigencia;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;

/**
 * RN-13: lo que decide el auditor. Aprobar exige un valor reconocido ≤ valor pagado (si no, 422) y liquida con
 * RN-07 a RN-09 en el período de la fecha de servicio; negar deja el reembolso negado con valores en 0.
 * El motivo es el texto del auditor (S-06). No vuelve a validar la cobertura del plan (S-11).
 */
public record ResolucionRevision(DecisionRevision decision, Optional<BigDecimal> valorReconocido, String motivo) {

    public ResolucionRevision {
        Objects.requireNonNull(decision, "decision");
        Objects.requireNonNull(valorReconocido, "valorReconocido");
        Objects.requireNonNull(motivo, "motivo");
    }

    /** Solo la llama Reembolso.resolverRevision, después de verificar que está en revisión. */
    RevisionResuelta aplicarA(Reembolso reembolso, Asegurado asegurado) {
        if (decision == DecisionRevision.NEGAR) {
            Reembolso negado = conResultado(reembolso, Decision.NEGADO, Liquidacion.cero(), EstadoReembolso.NEGADO);
            return new RevisionResuelta(negado, Optional.empty());
        }
        return aprobar(reembolso, asegurado);
    }

    private RevisionResuelta aprobar(Reembolso reembolso, Asegurado asegurado) {
        SolicitudRadicacion solicitud = reembolso.solicitud();
        BigDecimal valor = valorReconocido.filter(v -> v.compareTo(solicitud.valorPagado()) <= 0)
                .orElseThrow(() -> new ReglaNegocioException("VALOR_RECONOCIDO_INVALIDO",
                        "Al aprobar, el valor reconocido es obligatorio y no puede superar el valor pagado"));
        PeriodoVigencia periodo = asegurado.periodoDe(solicitud.fechaServicio())
                .orElseThrow(() -> new ReglaNegocioException("FUERA_DE_VIGENCIA",
                        "El servicio ya no cae en una vigencia del asegurado"));
        LiquidacionAsegurado liquidado = asegurado.liquidar(periodo, valor);
        Liquidacion liquidacion = liquidado.liquidacion();
        Reembolso aprobado = conResultado(reembolso, Decision.APROBADO, liquidacion, liquidacion.estadoAprobado());
        return new RevisionResuelta(aprobado, Optional.of(liquidado.asegurado()));
    }

    private Reembolso conResultado(Reembolso r, Decision nuevaDecision, Liquidacion liquidacion,
                                   EstadoReembolso nuevoEstado) {
        return new Reembolso(r.id(), r.solicitud(), r.idempotencyKey(), r.fechaRadicacion(), nuevaDecision, motivo,
                Optional.of(liquidacion), nuevoEstado, r.pago(), r.version());
    }
}
