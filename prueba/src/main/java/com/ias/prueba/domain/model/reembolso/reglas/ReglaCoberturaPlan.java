package com.ias.prueba.domain.model.reembolso.reglas;

import com.ias.prueba.domain.model.reembolso.Dictamen;
import java.util.Optional;

/** RN-04: el tipo de servicio del CUPS debe estar cubierto por el plan del asegurado. */
public class ReglaCoberturaPlan implements ReglaRadicacion {

    static final String MOTIVO = "servicio_no_cubierto";

    @Override
    public Optional<Dictamen> evaluar(ContextoRadicacion contexto) {
        boolean noCubierto = contexto.tarifa()
                .map(tarifa -> !contexto.asegurado().cubre(tarifa.tipoServicio()))
                .orElse(false);
        return noCubierto ? Optional.of(Dictamen.negado(MOTIVO)) : Optional.empty();
    }
}
