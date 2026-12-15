package com.ias.prueba.fixtures;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.Cuenta;
import com.ias.prueba.domain.model.asegurado.Documento;
import com.ias.prueba.domain.model.asegurado.Plan;
import com.ias.prueba.domain.model.asegurado.Vigencia;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/** Asegurado válido por defecto: R-201 de 4.1 (esencial, 2026-03-01..2027-02-28, consumido 150.000). */
public final class AseguradoBuilder {

    private String codigo = "R-201";
    private Documento documento = new Documento("CC", "1036654128");
    private Plan plan = Plan.ESENCIAL;
    private LocalDate inicio = LocalDate.of(2026, 3, 1);
    private LocalDate fin = LocalDate.of(2027, 2, 28);
    private String estado = "activo";
    private BigDecimal consumido = new BigDecimal("150000");
    private Optional<BigDecimal> consumidoAnterior = Optional.of(new BigDecimal("400000"));
    private Cuenta cuenta = new Cuenta("ahorros", "4521889031");

    private AseguradoBuilder() {
    }

    public static AseguradoBuilder unAsegurado() {
        return new AseguradoBuilder();
    }

    public AseguradoBuilder conCodigo(String codigo) {
        this.codigo = codigo;
        return this;
    }

    public AseguradoBuilder conDocumento(String numero) {
        this.documento = new Documento("CC", numero);
        return this;
    }

    public AseguradoBuilder conPlan(Plan plan) {
        this.plan = plan;
        return this;
    }

    public AseguradoBuilder conVigencia(String inicio, String fin) {
        this.inicio = LocalDate.parse(inicio);
        this.fin = LocalDate.parse(fin);
        return this;
    }

    public AseguradoBuilder conEstado(String estado) {
        this.estado = estado;
        return this;
    }

    public AseguradoBuilder conConsumido(long consumido) {
        this.consumido = BigDecimal.valueOf(consumido);
        return this;
    }

    public AseguradoBuilder conConsumidoAnterior(Long anterior) {
        this.consumidoAnterior = Optional.ofNullable(anterior).map(BigDecimal::valueOf);
        return this;
    }

    public AseguradoBuilder sinVigenciaAnterior() {
        return conConsumidoAnterior(null);
    }

    public AseguradoBuilder conCuenta(String tipo, String numero) {
        this.cuenta = new Cuenta(tipo, numero);
        return this;
    }

    public Asegurado construir() {
        return new Asegurado(codigo, documento, "Nombre de prueba", "PS-0001", plan, new Vigencia(inicio, fin),
                estado, consumido, consumidoAnterior, cuenta);
    }
}
