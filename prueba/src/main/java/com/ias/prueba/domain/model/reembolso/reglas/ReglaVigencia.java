package com.ias.prueba.domain.model.reembolso.reglas;

import com.ias.prueba.domain.model.reembolso.Dictamen;
import java.util.Optional;

/** RN-03: el servicio debe caer en la vigencia actual o en la anterior renovada sin interrupción. */
public class ReglaVigencia implements ReglaRadicacion {

    static final String MOTIVO = "fuera_de_vigencia";

    @Override
    public Optional<Dictamen> evaluar(ContextoRadicacion contexto) {
        boolean fueraDeVigencia = contexto.asegurado().periodoDe(contexto.solicitud().fechaServicio()).isEmpty();
        return fueraDeVigencia ? Optional.of(Dictamen.negado(MOTIVO)) : Optional.empty();
    }
}
