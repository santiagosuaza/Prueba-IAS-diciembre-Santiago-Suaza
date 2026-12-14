package com.ias.prueba.domain.model.libranza;

import com.ias.prueba.domain.model.pagadora.Segmento;
import com.ias.prueba.domain.model.seguro.Seguro;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** Resultado de la simulación (Anexo C). Montos en pesos enteros; listas inmutables. */
public record Oferta(Segmento segmento, BigDecimal tasaMensual, long cuotaCapitalInteres, List<Seguro> seguros,
                     long cuotaTotal, long totalAPagar, BigDecimal compromiso, List<Advertencia> advertencias) {

    public Oferta {
        Objects.requireNonNull(segmento, "segmento");
        Objects.requireNonNull(tasaMensual, "tasaMensual");
        Objects.requireNonNull(compromiso, "compromiso");
        seguros = List.copyOf(Objects.requireNonNull(seguros, "seguros"));
        advertencias = List.copyOf(Objects.requireNonNull(advertencias, "advertencias"));
    }

    /** RN-07: cuota total = capital e intereses + todos los seguros. */
    public static long calcularCuotaTotal(long cuotaCapitalInteres, List<Seguro> seguros) {
        long totalSeguros = seguros.stream().mapToLong(Seguro::valor).sum();
        return Math.addExact(cuotaCapitalInteres, totalSeguros);
    }

    /** RN-07: total a pagar = cuota total × plazo. */
    public static long calcularTotalAPagar(long cuotaTotal, int plazoMeses) {
        return Math.multiplyExact(cuotaTotal, plazoMeses);
    }
}
