package com.ias.prueba.fixtures;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.SolicitudBuilder.unaSolicitud;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.Plan;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import com.ias.prueba.domain.model.tarifa.Tarifa;
import com.ias.prueba.domain.model.tarifa.TipoServicio;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Datos de la sección 4.1 del enunciado: asegurados con su deducible INICIAL, tarifario y los 8 reembolsos. */
public final class Datos41 {

    /** Un reembolso de 4.1: su código, la solicitud y la fecha en que se radicó. */
    public record Radicacion41(String reembolso, SolicitudRadicacion solicitud, LocalDate fechaRadicacion) {
    }

    private static final Map<String, Tarifa> TARIFAS = Map.of(
            "890202", tarifa("890202", TipoServicio.CONSULTA_ESPECIALISTA, 180000),
            "890302", tarifa("890302", TipoServicio.CONSULTA_ESPECIALISTA, 140000),
            "883512", tarifa("883512", TipoServicio.IMAGENOLOGIA, 950000),
            "881332", tarifa("881332", TipoServicio.IMAGENOLOGIA, 220000),
            "903895", tarifa("903895", TipoServicio.LABORATORIO, 85000),
            "931000", tarifa("931000", TipoServicio.TERAPIA, 70000));

    private Datos41() {
    }

    public static Map<String, Asegurado> aseguradosIniciales() {
        return Map.of(
                "R-201", unAsegurado().construir(),
                "R-202", unAsegurado().conCodigo("R-202").conPlan(Plan.PLUS).conVigencia("2026-10-01", "2027-09-30")
                        .conConsumido(0).conConsumidoAnterior(200000L).construir(),
                "R-203", unAsegurado().conCodigo("R-203").conVigencia("2026-06-15", "2027-06-14")
                        .conConsumido(380000).sinVigenciaAnterior().construir(),
                "R-204", unAsegurado().conCodigo("R-204").conPlan(Plan.PLUS).conVigencia("2025-12-01", "2026-11-30")
                        .conConsumido(200000).conConsumidoAnterior(120000L).construir(),
                "R-205", unAsegurado().conCodigo("R-205").conVigencia("2025-08-01", "2026-07-31").conEstado("vencido")
                        .conConsumido(380000).sinVigenciaAnterior().construir(),
                "R-206", unAsegurado().conCodigo("R-206").conPlan(Plan.PLUS).conVigencia("2026-09-01", "2027-08-31")
                        .conConsumido(0).sinVigenciaAnterior().construir());
    }

    public static Optional<Tarifa> tarifa(String cups) {
        return Optional.ofNullable(TARIFAS.get(cups));
    }

    /** Los 8 reembolsos de 4.1 en el orden de la tabla. */
    public static List<Radicacion41> reembolsos() {
        return List.of(
                radicacion("RE-7101", "R-205", "9c41e07ab2d3f518", "890302", 1, "2026-07-15", "2026-07-15", 160000, "2026-10-02"),
                radicacion("RE-7102", "R-201", "4fa2b9d01c7e6a33", "890202", 1, "2026-10-20", "2026-10-20", 250000, "2026-11-03"),
                radicacion("RE-7103", "R-201", "b7e05c19d4a28f60", "883512", 1, "2026-10-28", "2026-10-29", 1200000, "2026-11-05"),
                radicacion("RE-7104", "R-204", "0d93a6f2e81b4c75", "931000", 4, "2026-11-04", "2026-11-04", 280000, "2026-11-09"),
                radicacion("RE-7105", "R-202", "e2c8417b06f9d3a1", "881332", 1, "2026-09-22", "2026-10-05", 300000, "2026-11-10"),
                radicacion("RE-7106", "R-203", "5a1fd86c3e20b947", "903895", 1, "2026-08-10", "2026-11-02", 95000, "2026-11-12"),
                radicacion("RE-7107", "R-206", "c63b2e94f7a0185d", "871121", 1, "2026-11-08", "2026-11-08", 180000, "2026-11-13"),
                radicacion("RE-7108", "R-203", "7f08d5b1a4c9e236", "931000", 3, "2026-11-06", "2026-11-06", 210000, "2026-11-16"));
    }

    private static Radicacion41 radicacion(String reembolso, String asegurado, String cufe, String cups, int cantidad,
                                           String servicio, String factura, long pagado, String radicado) {
        SolicitudRadicacion solicitud = unaSolicitud().conAsegurado(asegurado).conCufe(cufe).conCups(cups)
                .conCantidad(cantidad).conFechaServicio(servicio).conFechaFactura(factura).conValorPagado(pagado)
                .construir();
        return new Radicacion41(reembolso, solicitud, LocalDate.parse(radicado));
    }

    private static Tarifa tarifa(String cups, TipoServicio tipo, long valor) {
        return new Tarifa(cups, "Tarifa " + cups, tipo, BigDecimal.valueOf(valor));
    }
}
