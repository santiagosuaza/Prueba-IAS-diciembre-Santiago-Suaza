package com.ias.prueba.infrastructure.config;

import com.ias.prueba.domain.model.reembolso.reglas.EvaluadorRadicacion;
import com.ias.prueba.domain.model.reembolso.reglas.ReglaCoberturaPlan;
import com.ias.prueba.domain.model.reembolso.reglas.ReglaPlazo;
import com.ias.prueba.domain.model.reembolso.reglas.ReglaTarifa;
import com.ias.prueba.domain.model.reembolso.reglas.ReglaVigencia;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registra las reglas de radicación en su orden de evaluación (S-03, ADR-010). */
@Configuration
public class ReglasRadicacionConfig {

    @Bean
    public EvaluadorRadicacion evaluadorRadicacion() {
        return new EvaluadorRadicacion(List.of(
                new ReglaPlazo(),
                new ReglaVigencia(),
                new ReglaTarifa(),
                new ReglaCoberturaPlan()));
    }
}
