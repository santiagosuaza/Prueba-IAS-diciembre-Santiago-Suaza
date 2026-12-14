package com.ias.prueba.infrastructure.config;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bloque "libranza" de application.yml (Anexo A + pagadoras del Anexo B, ADR-005).
 * El relaxed binding de Spring une "plazo_meses" con plazoMeses. Se transforma a modelos de dominio en LibranzaConfig.
 */
@ConfigurationProperties(prefix = "libranza")
public record LibranzaProperties(
        Rango monto,
        Rango plazoMeses,
        Map<String, BigDecimal> tasaMensualVencidaPorSegmento,
        int antiguedadMinimaMeses,
        BigDecimal seguroVidaDeudorPorMilMensual,
        Compromiso compromiso,
        int vigenciaPreaprobacionDias,
        String zonaHoraria,
        List<PagadoraConfig> pagadoras) {

    public LibranzaProperties {
        tasaMensualVencidaPorSegmento = tasaMensualVencidaPorSegmento == null
                ? Map.of() : Map.copyOf(tasaMensualVencidaPorSegmento);
        pagadoras = pagadoras == null ? List.of() : List.copyOf(pagadoras);
    }

    public record Rango(long minimo, long maximo) {
    }

    public record Compromiso(BigDecimal limiteLegal, BigDecimal umbralAlerta) {
    }

    public record PagadoraConfig(String id, String nombre, String segmento, boolean convenioVigente) {
    }
}
