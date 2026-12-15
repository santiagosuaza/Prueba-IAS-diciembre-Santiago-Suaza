package com.ias.prueba.domain.model.asegurado;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.reembolso.Liquidacion;
import com.ias.prueba.domain.model.tarifa.TipoServicio;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * Titular de la póliza y dueño del saldo de deducible (frontera de consistencia, ADR-009).
 * deducibleConsumidoAnterior está presente solo si la póliza se renovó sin interrupción (S-04).
 */
public record Asegurado(String codigo, Documento documento, String nombre, String poliza, Plan plan,
                        Vigencia vigencia, String estado, BigDecimal deducibleConsumido,
                        Optional<BigDecimal> deducibleConsumidoAnterior, Cuenta cuenta) {

    public Asegurado {
        Objects.requireNonNull(codigo, "codigo");
        Objects.requireNonNull(documento, "documento");
        Objects.requireNonNull(nombre, "nombre");
        Objects.requireNonNull(poliza, "poliza");
        Objects.requireNonNull(plan, "plan");
        Objects.requireNonNull(vigencia, "vigencia");
        Objects.requireNonNull(estado, "estado");
        Objects.requireNonNull(cuenta, "cuenta");
        validarConsumido(plan, Objects.requireNonNull(deducibleConsumido, "deducibleConsumido"));
        Objects.requireNonNull(deducibleConsumidoAnterior, "deducibleConsumidoAnterior")
                .ifPresent(anterior -> validarConsumido(plan, anterior));
    }

    /** RN-03: vigencia actual, o la anterior si hubo renovación sin interrupción; vacío si no cae en ninguna. */
    public Optional<PeriodoVigencia> periodoDe(LocalDate fechaServicio) {
        if (vigencia.contiene(fechaServicio)) {
            return Optional.of(PeriodoVigencia.ACTUAL);
        }
        boolean enAnterior = deducibleConsumidoAnterior.isPresent() && vigencia.anterior().contiene(fechaServicio);
        return enAnterior ? Optional.of(PeriodoVigencia.ANTERIOR) : Optional.empty();
    }

    /** RN-07: deducible anual − consumido del período en que cae el servicio. */
    public BigDecimal saldoDeducible(PeriodoVigencia periodo) {
        return plan.deducibleAnual().subtract(consumidoDe(periodo));
    }

    /** RN-04. */
    public boolean cubre(TipoServicio tipoServicio) {
        return plan.cubre(tipoServicio);
    }

    /** RN-07 a RN-09: liquida y devuelve una copia con el deducible aplicado sumado al consumido del período. */
    public LiquidacionAsegurado liquidar(PeriodoVigencia periodo, BigDecimal valorReconocido) {
        Liquidacion liquidacion = Liquidacion.calcular(
                valorReconocido, saldoDeducible(periodo), plan.porcentajeCoaseguro());
        BigDecimal nuevoConsumido = consumidoDe(periodo).add(liquidacion.deducibleAplicado());
        if (nuevoConsumido.compareTo(plan.deducibleAnual()) > 0) {
            throw new ReglaNegocioException("DEDUCIBLE_EXCEDIDO", "El deducible consumido superaría el anual");
        }
        return new LiquidacionAsegurado(liquidacion, conConsumido(periodo, nuevoConsumido));
    }

    private BigDecimal consumidoDe(PeriodoVigencia periodo) {
        return periodo == PeriodoVigencia.ACTUAL ? deducibleConsumido : deducibleConsumidoAnterior.orElse(BigDecimal.ZERO);
    }

    private Asegurado conConsumido(PeriodoVigencia periodo, BigDecimal consumido) {
        BigDecimal actual = periodo == PeriodoVigencia.ACTUAL ? consumido : deducibleConsumido;
        Optional<BigDecimal> anterior = periodo == PeriodoVigencia.ANTERIOR ? Optional.of(consumido)
                : deducibleConsumidoAnterior;
        return new Asegurado(codigo, documento, nombre, poliza, plan, vigencia, estado, actual, anterior, cuenta);
    }

    private static void validarConsumido(Plan plan, BigDecimal consumido) {
        if (consumido.signum() < 0 || consumido.compareTo(plan.deducibleAnual()) > 0) {
            throw new ReglaNegocioException("DEDUCIBLE_EXCEDIDO", "El deducible consumido está fuera del rango del plan");
        }
    }

    @Override
    public String toString() {
        return "Asegurado[" + codigo + "]";
    }
}
