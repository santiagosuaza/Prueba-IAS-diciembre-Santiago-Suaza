package com.ias.prueba.fixtures;

import com.ias.prueba.domain.model.asociado.DatosLaborales;
import com.ias.prueba.domain.model.asociado.TipoContrato;
import java.time.LocalDate;

/** Builder de datos laborales. Por defecto, los de ASO-0001 (PAG-02, ingreso 2024-06-01, 4.200.000 / 950.000). */
public final class DatosLaboralesBuilder {

    private String pagadoraId = "PAG-02";
    private LocalDate fechaIngreso = LocalDate.of(2024, 6, 1);
    private TipoContrato tipoContrato = TipoContrato.INDEFINIDO;
    private long salarioNeto = 4_200_000;
    private long descuentosVigentes = 950_000;

    private DatosLaboralesBuilder() {
    }

    public static DatosLaboralesBuilder unosDatos() {
        return new DatosLaboralesBuilder();
    }

    public DatosLaboralesBuilder enPagadora(String id) {
        this.pagadoraId = id;
        return this;
    }

    public DatosLaboralesBuilder conIngreso(LocalDate fecha) {
        this.fechaIngreso = fecha;
        return this;
    }

    public DatosLaboralesBuilder conSalario(long salario) {
        this.salarioNeto = salario;
        return this;
    }

    public DatosLaboralesBuilder conDescuentos(long descuentos) {
        this.descuentosVigentes = descuentos;
        return this;
    }

    public DatosLaborales construir() {
        return new DatosLaborales(pagadoraId, fechaIngreso, tipoContrato, salarioNeto, descuentosVigentes);
    }
}
