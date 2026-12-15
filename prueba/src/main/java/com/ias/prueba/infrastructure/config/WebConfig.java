package com.ias.prueba.infrastructure.config;

import com.ias.prueba.infrastructure.security.UsuarioArgumentResolver;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.config.WebFluxConfigurer;
import org.springframework.web.reactive.result.method.annotation.ArgumentResolverConfigurer;

/** Registra el resolvedor de la identidad simulada (X-Usuario → Usuario). */
@Configuration
public class WebConfig implements WebFluxConfigurer {

    @Override
    public void configureArgumentResolvers(ArgumentResolverConfigurer configurer) {
        configurer.addCustomResolver(new UsuarioArgumentResolver());
    }
}
