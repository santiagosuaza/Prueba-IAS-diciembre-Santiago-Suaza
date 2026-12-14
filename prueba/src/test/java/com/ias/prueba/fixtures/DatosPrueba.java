package com.ias.prueba.fixtures;

import com.ias.prueba.domain.model.analista.Analista;
import com.ias.prueba.domain.model.asociado.Asociado;
import com.ias.prueba.domain.model.asociado.AsociadoId;
import com.ias.prueba.domain.model.asociado.Contacto;
import com.ias.prueba.domain.model.asociado.DocumentoIdentidad;
import com.ias.prueba.domain.model.asociado.TipoDocumento;
import com.ias.prueba.domain.model.libranza.Oferta;
import com.ias.prueba.domain.model.libranza.ParametrosLibranza;
import com.ias.prueba.domain.model.libranza.SimuladorLibranza;
import com.ias.prueba.domain.model.pagadora.Pagadora;
import com.ias.prueba.domain.model.pagadora.Segmento;
import com.ias.prueba.domain.model.seguro.Seguro;
import com.ias.prueba.domain.model.seguro.SeguroVidaDeudor;
import com.ias.prueba.domain.model.seguro.TipoSeguro;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.domain.model.solicitud.SolicitudId;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/** Datos de prueba del enunciado: Anexo A (parámetros), Anexo B (pagadoras y asociados) y Anexo C (ejemplo). */
public final class DatosPrueba {

    public static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    public static final LocalDate FECHA_SOLICITUD = LocalDate.of(2026, 12, 11);
    /** 2026-12-11 10:00 en Bogotá. */
    public static final Instant AHORA = Instant.parse("2026-12-11T15:00:00Z");
    public static final BigDecimal TASA_A = new BigDecimal("0.0110");
    public static final BigDecimal TASA_B = new BigDecimal("0.0145");

    private DatosPrueba() {
    }

    public static ParametrosLibranza parametrosAnexoA() {
        return new ParametrosLibranza(1_000_000, 80_000_000, 12, 72,
                Map.of(Segmento.A, TASA_A, Segmento.B, TASA_B, Segmento.C, new BigDecimal("0.0185")),
                12, new BigDecimal("0.35"), new BigDecimal("0.50"), new BigDecimal("0.40"), 10, BOGOTA);
    }

    public static SimuladorLibranza simulador() {
        ParametrosLibranza parametros = parametrosAnexoA();
        return new SimuladorLibranza(parametros, List.of(new SeguroVidaDeudor(parametros.seguroVidaPorMil())));
    }

    public static Clock relojFijo() {
        return Clock.fixed(AHORA, BOGOTA);
    }

    public static Pagadora pagadora(String id) {
        return switch (id) {
            case "PAG-01" -> new Pagadora(id, "Hospital San Telmo", Segmento.A, true);
            case "PAG-02" -> new Pagadora(id, "Distribuidora Ríos del Valle", Segmento.B, true);
            case "PAG-03" -> new Pagadora(id, "Confecciones Tamarindo", Segmento.C, true);
            case "PAG-04" -> new Pagadora(id, "Alcaldía de Villa Serena", Segmento.A, true);
            case "PAG-05" -> new Pagadora(id, "Transportes La Garza", Segmento.B, false);
            default -> throw new IllegalArgumentException("Pagadora de prueba desconocida " + id);
        };
    }

    public static DocumentoIdentidad documentoAso0001() {
        return new DocumentoIdentidad(TipoDocumento.CC, "1020456789");
    }

    public static Asociado aso0001() {
        return new Asociado(new AsociadoId("ASO-0001"), documentoAso0001(), "Natalia Ospina Cárdenas",
                new Contacto("3157782210", "natalia@correo.co"), DatosLaboralesBuilder.unosDatos().construir());
    }

    public static Analista analistaAg12() {
        return new Analista("l.rendon", "AG-12");
    }

    /** Oferta del ejemplo del Anexo C (ASO-0001, 20.000.000 a 36 meses). */
    public static Oferta ofertaAnexoC() {
        return new Oferta(Segmento.B, TASA_B, 717_042, List.of(new Seguro(TipoSeguro.VIDA_DEUDOR, 7_000)),
                724_042, 26_065_512, new BigDecimal("0.3986"), List.of());
    }

    public static Solicitud solicitudAnexoC(String id) {
        return new Solicitud(new SolicitudId(id), aso0001(), analistaAg12(), 20_000_000, 36, ofertaAnexoC(),
                AHORA, LocalDate.of(2026, 12, 21));
    }
}
