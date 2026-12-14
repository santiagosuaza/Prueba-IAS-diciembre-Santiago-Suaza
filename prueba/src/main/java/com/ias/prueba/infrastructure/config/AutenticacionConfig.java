package com.ias.prueba.infrastructure.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Beans del inicio de sesión (ADR-018): propiedades de seguridad y codificador de claves delegante (bcrypt). */
@Configuration
@EnableConfigurationProperties(SeguridadProperties.class)
public class AutenticacionConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
