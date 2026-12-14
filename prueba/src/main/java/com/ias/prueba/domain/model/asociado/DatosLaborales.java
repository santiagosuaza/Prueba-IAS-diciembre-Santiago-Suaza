package com.ias.prueba.domain.model.asociado;

import com.ias.prueba.domain.exception.DatoInvalidoException;
import com.ias.prueba.domain.model.libranza.Compromiso;
import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;

/** Datos laborales del asociado. Montos en pesos enteros. */
public record DatosLaborales(String pagadoraId, LocalDate fechaIngreso, TipoContrato tipoContrato,
                             long salarioNeto, long descuentosVigentes) {

    public DatosLaborales {
        Objects.requireNonNull(pagadoraId, "pagadoraId");
        Objects.requireNonNull(fechaIngreso, "fechaIngreso");
        Objects.requireNonNull(tipoContrato, "tipoContrato");
        if (salarioNeto <= 0) {
            throw new DatoInvalidoException("salario_neto", "debe ser mayor que 0");
        }
        if (descuentosVigentes < 0) {
            throw new DatoInvalidoException("descuentos_vigentes", "no puede ser negativo");
        }
    }

    /** RN-03: meses completos en la pagadora a la fecha de la solicitud. */
    public long mesesCompletosAl(LocalDate fecha) {
        Objects.requireNonNull(fecha, "fecha");
        if (fechaIngreso.isAfter(fecha)) {
            throw new DatoInvalidoException("fecha_ingreso", "no puede ser posterior a la fecha de la solicitud");
        }
        return Period.between(fechaIngreso, fecha).toTotalMonths();
    }

    /** RN-08: lo comprometido (descuentos + cuota total) frente al salario neto. */
    public Compromiso compromisoCon(long cuotaTotal) {
        return new Compromiso(Math.addExact(descuentosVigentes, cuotaTotal), salarioNeto);
    }
}
