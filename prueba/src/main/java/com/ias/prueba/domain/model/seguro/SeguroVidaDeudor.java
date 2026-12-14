package com.ias.prueba.domain.model.seguro;

import com.ias.prueba.domain.model.solicitud.SolicitudCredito;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Optional;

/** RN-06: seguro de vida deudor obligatorio = monto × por mil ÷ 1000, a peso entero HALF_UP. */
public final class SeguroVidaDeudor implements ReglaSeguro {

    private static final BigDecimal MIL = BigDecimal.valueOf(1000);

    private final BigDecimal porMilMensual;

    public SeguroVidaDeudor(BigDecimal porMilMensual) {
        this.porMilMensual = Objects.requireNonNull(porMilMensual, "porMilMensual");
    }

    @Override
    public Optional<Seguro> aplicar(SolicitudCredito solicitud) {
        long valor = BigDecimal.valueOf(solicitud.monto())
                .multiply(porMilMensual)
                .divide(MIL, 0, RoundingMode.HALF_UP)
                .longValueExact();
        return Optional.of(new Seguro(TipoSeguro.VIDA_DEUDOR, valor));
    }
}
