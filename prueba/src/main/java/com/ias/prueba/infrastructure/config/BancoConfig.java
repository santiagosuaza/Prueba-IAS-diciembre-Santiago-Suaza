package com.ias.prueba.infrastructure.config;

import com.ias.prueba.application.usecase.pago.ParametrosPagos;
import com.ias.prueba.domain.model.pago.gateways.BancoPagosGateway;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.BancoCordilleraHttpAdapter;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.BancoCordilleraProperties;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.BancoCordilleraSimuladoAdapter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/** Elige el adaptador del banco según banco.modo (simulado por defecto, http para el banco real). */
@Configuration
@EnableConfigurationProperties(BancoCordilleraProperties.class)
public class BancoConfig {

    @Bean
    @ConditionalOnProperty(name = "banco.modo", havingValue = "http")
    public BancoPagosGateway bancoHttp(BancoCordilleraProperties propiedades) {
        WebClient webClient = WebClient.builder().baseUrl(propiedades.url()).build();
        return new BancoCordilleraHttpAdapter(webClient, propiedades.timeout());
    }

    @Bean
    @ConditionalOnProperty(name = "banco.modo", havingValue = "simulado", matchIfMissing = true)
    public BancoPagosGateway bancoSimulado() {
        return new BancoCordilleraSimuladoAdapter();
    }

    @Bean
    public ParametrosPagos parametrosPagos(BancoCordilleraProperties propiedades) {
        return new ParametrosPagos(propiedades.lote(), propiedades.pausaEntrePagos());
    }
}
