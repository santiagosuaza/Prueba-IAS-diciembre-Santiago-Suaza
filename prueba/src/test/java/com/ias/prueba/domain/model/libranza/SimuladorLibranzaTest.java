package com.ias.prueba.domain.model.libranza;

import static com.ias.prueba.fixtures.DatosPrueba.FECHA_SOLICITUD;
import static com.ias.prueba.fixtures.DatosPrueba.TASA_A;
import static com.ias.prueba.fixtures.DatosPrueba.TASA_B;
import static com.ias.prueba.fixtures.DatosPrueba.pagadora;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.asociado.DatosLaborales;
import com.ias.prueba.domain.model.pagadora.Segmento;
import com.ias.prueba.domain.model.seguro.Seguro;
import com.ias.prueba.domain.model.seguro.TipoSeguro;
import com.ias.prueba.domain.model.solicitud.SolicitudCredito;
import com.ias.prueba.fixtures.DatosLaboralesBuilder;
import com.ias.prueba.fixtures.DatosPrueba;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RN-01 a RN-09 y RN-16 con los parámetros del Anexo A y los asociados del Anexo B, al 2026-12-11. */
class SimuladorLibranzaTest {

    private final SimuladorLibranza simulador = DatosPrueba.simulador();

    @Test
    void dadoAso0001EnPag02_cuandoSeSimulan20MillonesA36Meses_entoncesOfertaDelAnexoC() {
        // Dado
        SolicitudCredito solicitud = solicitud(DatosLaboralesBuilder.unosDatos().construir(), 20_000_000, 36);

        // Cuando
        Oferta oferta = simulador.simular(solicitud, pagadora("PAG-02"));

        // Entonces
        assertEquals(Segmento.B, oferta.segmento());
        assertEquals(TASA_B, oferta.tasaMensual());
        assertEquals(717_042, oferta.cuotaCapitalInteres());
        assertEquals(List.of(new Seguro(TipoSeguro.VIDA_DEUDOR, 7_000)), oferta.seguros());
        assertEquals(724_042, oferta.cuotaTotal());
        assertEquals(26_065_512, oferta.totalAPagar());
        assertEquals(new BigDecimal("0.3986"), oferta.compromiso());
        assertEquals(List.of(), oferta.advertencias());
    }

    @ParameterizedTest(name = "ingreso {0} en PAG-01 (A) -> segmento {1}")
    @CsvSource({
        "2026-04-11, B, 0.0145",   // 8 meses (Gherkin 2)
        "2025-12-12, B, 0.0145",   // 11 meses y 29 días: aún no cumple
        "2025-12-11, A, 0.0110",   // 12 meses exactos: cumple
        "2019-02-01, A, 0.0110"    // antigüedad holgada
    })
    void dadoAntiguedadEnPagadoraA_cuandoSeSimula_entoncesSegmentoYTasaSegunRn03(
            LocalDate ingreso, Segmento esperado, BigDecimal tasaEsperada) {
        // Dado
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().enPagadora("PAG-01").conIngreso(ingreso).construir();

        // Cuando
        Oferta oferta = simulador.simular(solicitud(datos, 5_000_000, 36), pagadora("PAG-01"));

        // Entonces
        assertEquals(esperado, oferta.segmento());
        assertEquals(tasaEsperada, oferta.tasaMensual());
    }

    @Test
    void dadoAso0005Con3MesesEnPagadoraC_cuandoSeSimula_entoncesSegmentoNoFinanciable() {
        // Dado
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().enPagadora("PAG-03")
                .conIngreso(LocalDate.of(2026, 9, 1)).conSalario(2_900_000).conDescuentos(150_000).construir();

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class,
                () -> simulador.simular(solicitud(datos, 5_000_000, 24), pagadora("PAG-03")));

        // Entonces
        assertEquals(CodigoRechazo.SEGMENTO_NO_FINANCIABLE, ex.getCodigo());
        assertEquals("El segmento C sin la antigüedad mínima no se financia", ex.getMessage());
    }

    @Test
    void dadoPagadoraSinConvenio_cuandoSeSimula_entoncesPagadoraSinConvenio() {
        // Dado
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().enPagadora("PAG-05").construir();

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class,
                () -> simulador.simular(solicitud(datos, 20_000_000, 36), pagadora("PAG-05")));

        // Entonces
        assertEquals(CodigoRechazo.PAGADORA_SIN_CONVENIO, ex.getCodigo());
        assertEquals("La pagadora PAG-05 no tiene convenio vigente", ex.getMessage());
    }

    @Test
    void dadoAso0003ConCompromisoMayorAl50_cuandoSeSimula_entoncesCapacidadInsuficiente() {
        // Dado
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().enPagadora("PAG-03")
                .conIngreso(LocalDate.of(2021, 8, 2)).conSalario(5_600_000).conDescuentos(2_300_000).construir();

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class,
                () -> simulador.simular(solicitud(datos, 20_000_000, 36), pagadora("PAG-03")));

        // Entonces
        assertEquals(CodigoRechazo.CAPACIDAD_INSUFICIENTE, ex.getCodigo());
    }

    @Test
    void dadoAso0004_cuandoSeSimulan8MillonesA12Meses_entoncesCompromisoAltoConAdvertencia() {
        // Dado
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().enPagadora("PAG-04")
                .conIngreso(LocalDate.of(2019, 2, 1)).conSalario(2_650_000).conDescuentos(400_000).construir();

        // Cuando
        Oferta oferta = simulador.simular(solicitud(datos, 8_000_000, 12), pagadora("PAG-04"));

        // Entonces
        assertEquals(TASA_A, oferta.tasaMensual());
        assertEquals(715_289, oferta.cuotaCapitalInteres());
        assertEquals(List.of(new Seguro(TipoSeguro.VIDA_DEUDOR, 2_800)), oferta.seguros());
        assertEquals(new BigDecimal("0.4219"), oferta.compromiso());
        assertEquals(List.of(Advertencia.COMPROMISO_ALTO), oferta.advertencias());
    }

    /** Con ASO-0001 la cuota total es 724.042: descuentos 1.375.958 dejan lo comprometido en 2.100.000 = 50 % exacto. */
    @Test
    void dadoCompromisoDel50Exacto_cuandoSeSimula_entoncesSeOfreceConAdvertencia() {
        // Dado
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().conDescuentos(1_375_958).construir();

        // Cuando
        Oferta oferta = simulador.simular(solicitud(datos, 20_000_000, 36), pagadora("PAG-02"));

        // Entonces
        assertEquals(new BigDecimal("0.5000"), oferta.compromiso());
        assertEquals(List.of(Advertencia.COMPROMISO_ALTO), oferta.advertencias());
    }

    @Test
    void dadoCompromisoDel50MasUnPeso_cuandoSeSimula_entoncesCapacidadInsuficiente() {
        // Dado
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().conDescuentos(1_375_959).construir();

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class,
                () -> simulador.simular(solicitud(datos, 20_000_000, 36), pagadora("PAG-02")));

        // Entonces
        assertEquals(CodigoRechazo.CAPACIDAD_INSUFICIENTE, ex.getCodigo());
        assertEquals("El compromiso 0.5000 supera el límite legal 0.50", ex.getMessage());
    }

    @Test
    void dadoCompromisoDel40Exacto_cuandoSeSimula_entoncesSinAdvertencia() {
        // Dado: 955.958 + 724.042 = 1.680.000 = 40 % de 4.200.000
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().conDescuentos(955_958).construir();

        // Cuando
        Oferta oferta = simulador.simular(solicitud(datos, 20_000_000, 36), pagadora("PAG-02"));

        // Entonces
        assertEquals(new BigDecimal("0.4000"), oferta.compromiso());
        assertEquals(List.of(), oferta.advertencias());
    }

    private static SolicitudCredito solicitud(DatosLaborales datos, long monto, int plazo) {
        return new SolicitudCredito(datos, monto, plazo, FECHA_SOLICITUD);
    }
}
