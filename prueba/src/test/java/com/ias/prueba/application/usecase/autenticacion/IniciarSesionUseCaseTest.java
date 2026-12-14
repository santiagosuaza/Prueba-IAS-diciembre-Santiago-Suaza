package com.ias.prueba.application.usecase.autenticacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ias.prueba.domain.exception.CredencialesInvalidasException;
import com.ias.prueba.domain.model.analista.Analista;
import com.ias.prueba.domain.model.analista.AnalistaAcreditado;
import com.ias.prueba.domain.model.analista.TokenAcceso;
import com.ias.prueba.domain.model.analista.gateways.CredencialesPort;
import com.ias.prueba.domain.model.analista.gateways.EmisorTokenPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** ADR-018: credenciales válidas → token; inválidas (vacío) → CredencialesInvalidasException sin emitir token. */
@ExtendWith(MockitoExtension.class)
class IniciarSesionUseCaseTest {

    private static final AnalistaAcreditado ACREDITADO =
            new AnalistaAcreditado(new Analista("l.rendon", "AG-12"), "ANALISTA");

    @Mock
    private CredencialesPort credenciales;
    @Mock
    private EmisorTokenPort emisorToken;
    @InjectMocks
    private IniciarSesionUseCase useCase;

    @Test
    void dadoCredencialesValidas_cuandoIniciaSesion_entoncesEmiteTokenDelAnalistaAcreditado() {
        // Dado
        when(credenciales.autenticar("l.rendon", "demo1234")).thenReturn(Mono.just(ACREDITADO));
        when(emisorToken.emitir(ACREDITADO)).thenReturn(new TokenAcceso("abc.def.ghi", 28_800));

        // Cuando
        Mono<TokenAcceso> resultado = useCase.ejecutar("l.rendon", "demo1234");

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(token -> {
                    assertEquals("abc.def.ghi", token.valor());
                    assertEquals(28_800, token.expiraEnSegundos());
                })
                .verifyComplete();
        verify(emisorToken).emitir(ACREDITADO);
    }

    @Test
    void dadoCredencialesInvalidas_cuandoIniciaSesion_entoncesCredencialesInvalidasSinEmitirToken() {
        // Dado: el puerto responde vacío (usuario inexistente o clave incorrecta, indistinguibles)
        when(credenciales.autenticar("l.rendon", "mala")).thenReturn(Mono.empty());

        // Cuando
        Mono<TokenAcceso> resultado = useCase.ejecutar("l.rendon", "mala");

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof CredencialesInvalidasException ex
                        && ex.getMessage().equals("Usuario o clave incorrectos")
                        && ex.getUsuario().equals("l.rendon"))
                .verify();
        verify(emisorToken, never()).emitir(any());
    }

    @Test
    void dadoFalloTecnicoAlVerificarCredenciales_cuandoIniciaSesion_entoncesPropagaElErrorSinEmitirToken() {
        // Dado
        when(credenciales.autenticar("l.rendon", "demo1234"))
                .thenReturn(Mono.error(new IllegalStateException("fallo del codificador")));

        // Cuando
        Mono<TokenAcceso> resultado = useCase.ejecutar("l.rendon", "demo1234");

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof IllegalStateException
                        && e.getMessage().equals("fallo del codificador"))
                .verify();
        verify(emisorToken, never()).emitir(any());
    }
}
