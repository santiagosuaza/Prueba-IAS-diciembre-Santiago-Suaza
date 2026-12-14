package com.ias.prueba.domain.model.libranza;

import com.ias.prueba.domain.exception.DatoInvalidoException;
import com.ias.prueba.domain.model.pagadora.Segmento;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.Map;
import java.util.Objects;

/** Parámetros del producto (Anexo A), traídos de la configuración (ADR-005). */
public record ParametrosLibranza(long montoMinimo, long montoMaximo, int plazoMinimo, int plazoMaximo,
                                 Map<Segmento, BigDecimal> tasas, int antiguedadMinimaMeses,
                                 BigDecimal seguroVidaPorMil, BigDecimal limiteLegal, BigDecimal umbralAlerta,
                                 int vigenciaDias, ZoneId zona) {

    public ParametrosLibranza {
        tasas = Map.copyOf(Objects.requireNonNull(tasas, "tasas"));
        Objects.requireNonNull(seguroVidaPorMil, "seguroVidaPorMil");
        Objects.requireNonNull(limiteLegal, "limiteLegal");
        Objects.requireNonNull(umbralAlerta, "umbralAlerta");
        Objects.requireNonNull(zona, "zona");
        for (Segmento segmento : Segmento.values()) {
            if (!tasas.containsKey(segmento)) {
                throw new IllegalArgumentException("Falta la tasa del segmento " + segmento);
            }
        }
    }

    /** RN-02: monto y plazo dentro de los rangos del Anexo A. */
    public void validarMontoYPlazo(long monto, int plazo) {
        if (monto < montoMinimo || monto > montoMaximo) {
            throw new DatoInvalidoException("monto", "debe estar entre " + montoMinimo + " y " + montoMaximo);
        }
        if (plazo < plazoMinimo || plazo > plazoMaximo) {
            throw new DatoInvalidoException("plazo_meses", "debe estar entre " + plazoMinimo + " y " + plazoMaximo);
        }
    }

    /** Tasa mensual vencida del segmento (siempre existe: lo garantiza el constructor). */
    public BigDecimal tasaPara(Segmento segmento) {
        return tasas.get(Objects.requireNonNull(segmento, "segmento"));
    }
}
