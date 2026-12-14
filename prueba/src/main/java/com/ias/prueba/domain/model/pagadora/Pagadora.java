package com.ias.prueba.domain.model.pagadora;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.libranza.CodigoRechazo;
import java.util.Objects;

/** Empresa que descuenta la cuota por nómina (Anexo B). */
public record Pagadora(String id, String nombre, Segmento segmento, boolean convenioVigente) {

    public Pagadora {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nombre, "nombre");
        Objects.requireNonNull(segmento, "segmento");
    }

    /** RN-01: solo se presta si la pagadora tiene convenio vigente. */
    public void exigirConvenioVigente() {
        if (!convenioVigente) {
            throw new ReglaNegocioException(CodigoRechazo.PAGADORA_SIN_CONVENIO,
                    "La pagadora " + id + " no tiene convenio vigente");
        }
    }

    /** RN-03 y RN-04: con menos meses que el mínimo se usa el segmento siguiente. */
    public Segmento segmentoAplicable(long mesesAntiguedad, int antiguedadMinimaMeses) {
        return mesesAntiguedad < antiguedadMinimaMeses ? segmento.siguiente() : segmento;
    }
}
