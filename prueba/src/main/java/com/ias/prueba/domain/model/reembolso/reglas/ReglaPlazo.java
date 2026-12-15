package com.ias.prueba.domain.model.reembolso.reglas;

import com.ias.prueba.domain.model.reembolso.Dictamen;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/** RN-02: más de 90 días calendario entre la fecha de servicio y la radicación → negado (el día 90 pasa). */
public class ReglaPlazo implements ReglaRadicacion {

    static final long PLAZO_DIAS = 90;
    static final String MOTIVO = "fuera_de_plazo";

    @Override
    public Optional<Dictamen> evaluar(ContextoRadicacion contexto) {
        long dias = ChronoUnit.DAYS.between(contexto.solicitud().fechaServicio(), contexto.fechaRadicacion());
        return dias > PLAZO_DIAS ? Optional.of(Dictamen.negado(MOTIVO)) : Optional.empty();
    }
}
