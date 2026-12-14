package com.ias.prueba.infrastructure.drivenadapters.r2dbc.asociado;

import java.time.LocalDate;

/** Fila de la tabla asociado de la semilla (ASO-0001), compartida por las pruebas de los adaptadores R2DBC. */
public final class AsociadoEntityPrueba {

    private AsociadoEntityPrueba() {
    }

    public static AsociadoEntity entidadAso0001() {
        return new AsociadoEntity("ASO-0001", "CC", "1020456789", "Natalia Ospina Cárdenas", null, null, "PAG-02",
                LocalDate.of(2024, 6, 1), "INDEFINIDO", 4_200_000, 950_000);
    }
}
