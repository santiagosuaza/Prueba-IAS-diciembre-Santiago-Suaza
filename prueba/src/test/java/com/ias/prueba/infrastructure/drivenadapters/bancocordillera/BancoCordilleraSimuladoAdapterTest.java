package com.ias.prueba.infrastructure.drivenadapters.bancocordillera;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ias.prueba.domain.model.asegurado.Cuenta;
import com.ias.prueba.domain.model.asegurado.Documento;
import com.ias.prueba.domain.model.pago.EstadoTransferencia;
import com.ias.prueba.domain.model.pago.ResultadoEnvio;
import com.ias.prueba.domain.model.pago.TipoResultadoEnvio;
import com.ias.prueba.domain.model.pago.Transferencia;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

/** T-07 / RN-15: el simulador acepta una vez por referencia, rechaza repetidas y consulta exitosa. */
class BancoCordilleraSimuladoAdapterTest {

    private final BancoCordilleraSimuladoAdapter simulador = new BancoCordilleraSimuladoAdapter();

    private static Transferencia re7103() {
        return new Transferencia("RE7103", new Cuenta("ahorros", "4521889031"), new Documento("CC", "1036654128"),
                new BigDecimal("704000"));
    }

    @Test
    void dadoReferenciaNueva_cuandoSeEnvia_entoncesAceptadaConId() {
        // Dado / Cuando / Entonces
        StepVerifier.create(simulador.enviar(re7103()))
                .assertNext(r -> assertEquals(ResultadoEnvio.aceptada("SIM-1"), r))
                .verifyComplete();
    }

    @Test
    void dadoReferenciaYaEnviada_cuandoSeEnviaOtraVez_entoncesReferenciaRepetida() {
        // Dado
        StepVerifier.create(simulador.enviar(re7103())).expectNextCount(1).verifyComplete();

        // Cuando / Entonces
        StepVerifier.create(simulador.enviar(re7103()))
                .assertNext(r -> assertEquals(TipoResultadoEnvio.REFERENCIA_REPETIDA, r.tipo()))
                .verifyComplete();
    }

    @Test
    void dadoReferenciaEnviada_cuandoSeConsulta_entoncesExitosaConElMismoId() {
        // Dado
        StepVerifier.create(simulador.enviar(re7103())).expectNextCount(1).verifyComplete();

        // Cuando / Entonces
        StepVerifier.create(simulador.consultar("RE7103"))
                .assertNext(t -> {
                    assertEquals("SIM-1", t.idTransferencia());
                    assertEquals(EstadoTransferencia.EXITOSA, t.estado());
                    assertEquals(Optional.empty(), t.motivo());
                })
                .verifyComplete();
    }

    @Test
    void dadoReferenciaDesconocida_cuandoSeConsulta_entoncesFlujoVacio() {
        // Dado / Cuando / Entonces
        StepVerifier.create(simulador.consultar("RE9999")).verifyComplete();
    }
}
