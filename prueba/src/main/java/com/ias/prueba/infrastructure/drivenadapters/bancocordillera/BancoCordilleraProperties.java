package com.ias.prueba.infrastructure.drivenadapters.bancocordillera;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuración del banco (application.yml, prefijo banco). modo: simulado | http. */
@ConfigurationProperties(prefix = "banco")
public record BancoCordilleraProperties(String modo, String url, Duration timeout, Duration intervalo, int lote,
                                       Duration pausaEntrePagos) {
}
