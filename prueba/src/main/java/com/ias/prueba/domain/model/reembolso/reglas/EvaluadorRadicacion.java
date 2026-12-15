package com.ias.prueba.domain.model.reembolso.reglas;

import com.ias.prueba.domain.model.asegurado.LiquidacionAsegurado;
import com.ias.prueba.domain.model.asegurado.PeriodoVigencia;
import com.ias.prueba.domain.model.reembolso.Dictamen;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import com.ias.prueba.domain.model.tarifa.Tarifa;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Aplica las reglas en orden (plazo → vigencia → tarifa → cobertura, S-03) y se queda con el primer dictamen.
 * Si ninguna regla lo impide, liquida (RN-06 a RN-09) y aprueba. Agregar una regla = agregar una clase.
 */
public class EvaluadorRadicacion {

    private final List<ReglaRadicacion> reglas;

    public EvaluadorRadicacion(List<ReglaRadicacion> reglas) {
        this.reglas = List.copyOf(Objects.requireNonNull(reglas, "reglas"));
    }

    /** Primer dictamen que impide aprobar, o vacío si el reembolso es aprobable. */
    public Optional<Dictamen> evaluar(ContextoRadicacion contexto) {
        return reglas.stream()
                .map(regla -> regla.evaluar(contexto))
                .flatMap(Optional::stream)
                .findFirst();
    }

    /** Decide el reembolso: negado / en revisión según el dictamen, o aprobado y liquidado. */
    public RadicacionResuelta resolver(ContextoRadicacion contexto) {
        return evaluar(contexto)
                .map(dictamen -> new RadicacionResuelta(dictaminar(contexto, dictamen), Optional.empty()))
                .orElseGet(() -> aprobar(contexto));
    }

    private static Reembolso dictaminar(ContextoRadicacion contexto, Dictamen dictamen) {
        return Reembolso.dictaminado(contexto.solicitud(), contexto.idempotencyKey(), contexto.fechaRadicacion(),
                dictamen);
    }

    private static RadicacionResuelta aprobar(ContextoRadicacion contexto) {
        SolicitudRadicacion solicitud = contexto.solicitud();
        Tarifa tarifa = contexto.tarifa()
                .orElseThrow(() -> new IllegalStateException("La regla de tarifa debió enviar a revisión"));
        PeriodoVigencia periodo = contexto.asegurado().periodoDe(solicitud.fechaServicio())
                .orElseThrow(() -> new IllegalStateException("La regla de vigencia debió negar"));
        BigDecimal reconocido = tarifa.valorReconocido(solicitud.valorPagado(), solicitud.cantidad());
        LiquidacionAsegurado liquidado = contexto.asegurado().liquidar(periodo, reconocido);
        Reembolso reembolso = Reembolso.aprobado(solicitud, contexto.idempotencyKey(), contexto.fechaRadicacion(),
                liquidado.liquidacion());
        return new RadicacionResuelta(reembolso, Optional.of(liquidado.asegurado()));
    }
}
