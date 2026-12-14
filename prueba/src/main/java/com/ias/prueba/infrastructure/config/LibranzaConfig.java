package com.ias.prueba.infrastructure.config;

import com.ias.prueba.domain.model.libranza.ParametrosLibranza;
import com.ias.prueba.domain.model.libranza.SimuladorLibranza;
import com.ias.prueba.domain.model.pagadora.Segmento;
import com.ias.prueba.domain.model.seguro.ReglaSeguro;
import com.ias.prueba.domain.model.seguro.SeguroVidaDeudor;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Beans del producto: traduce LibranzaProperties (Anexo A) a los modelos de dominio. Si falta la tasa de un
 * segmento, ParametrosLibranza falla al arrancar. El Clock en la zona de negocio permite fijar la fecha en las
 * pruebas (S-07). Cada ReglaSeguro es un bean: Spring las junta en la lista del simulador (ADR-015).
 */
@Configuration
@EnableConfigurationProperties(LibranzaProperties.class)
public class LibranzaConfig {

    @Bean
    public Clock relojNegocio(LibranzaProperties propiedades) {
        return Clock.system(ZoneId.of(propiedades.zonaHoraria()));
    }

    @Bean
    public ParametrosLibranza parametrosLibranza(LibranzaProperties p) {
        return new ParametrosLibranza(p.monto().minimo(), p.monto().maximo(),
                Math.toIntExact(p.plazoMeses().minimo()), Math.toIntExact(p.plazoMeses().maximo()),
                aSegmentos(p.tasaMensualVencidaPorSegmento()), p.antiguedadMinimaMeses(),
                p.seguroVidaDeudorPorMilMensual(), p.compromiso().limiteLegal(), p.compromiso().umbralAlerta(),
                p.vigenciaPreaprobacionDias(), ZoneId.of(p.zonaHoraria()));
    }

    @Bean
    public ReglaSeguro seguroVidaDeudor(ParametrosLibranza parametros) {
        return new SeguroVidaDeudor(parametros.seguroVidaPorMil());
    }

    @Bean
    public SimuladorLibranza simuladorLibranza(ParametrosLibranza parametros, List<ReglaSeguro> reglasSeguro) {
        return new SimuladorLibranza(parametros, reglasSeguro);
    }

    private static Map<Segmento, BigDecimal> aSegmentos(Map<String, BigDecimal> tasas) {
        return tasas.entrySet().stream()
                .collect(Collectors.toMap(tasa -> Segmento.valueOf(tasa.getKey()), Map.Entry::getValue));
    }
}
