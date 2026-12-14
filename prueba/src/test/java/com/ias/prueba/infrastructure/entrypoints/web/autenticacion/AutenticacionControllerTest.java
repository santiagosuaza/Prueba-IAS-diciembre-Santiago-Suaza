package com.ias.prueba.infrastructure.entrypoints.web.autenticacion;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ias.prueba.application.usecase.autenticacion.IniciarSesionUseCase;
import com.ias.prueba.domain.exception.CredencialesInvalidasException;
import com.ias.prueba.domain.model.analista.TokenAcceso;
import com.ias.prueba.infrastructure.entrypoints.web.error.AutenticacionExceptionHandler;
import com.ias.prueba.infrastructure.entrypoints.web.error.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/**
 * POST /auth/login (ADR-018) con WebTestClient.bindToController y el caso de uso simulado. El GlobalExceptionHandler
 * se registra primero a propósito: el 401 depende de la prioridad (@Order) de AutenticacionExceptionHandler.
 */
@ExtendWith(MockitoExtension.class)
class AutenticacionControllerTest {

    private static final TokenAcceso TOKEN = new TokenAcceso("abc.def.ghi", 28_800);

    @Mock
    private IniciarSesionUseCase iniciarSesion;

    private WebTestClient cliente;

    @BeforeEach
    void setUp() {
        cliente = WebTestClient.bindToController(new AutenticacionController(iniciarSesion))
                .controllerAdvice(new GlobalExceptionHandler(), new AutenticacionExceptionHandler())
                .build();
    }

    @Test
    void dadoCredencialesValidas_cuandoIniciaSesion_entonces200ConTokenBearerY28800Segundos() {
        // Dado
        when(iniciarSesion.ejecutar("l.rendon", "demo1234")).thenReturn(Mono.just(TOKEN));

        // Cuando / Entonces
        login(cuerpo("l.rendon", "demo1234"))
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.access_token").isEqualTo("abc.def.ghi")
                .jsonPath("$.token_type").isEqualTo("Bearer")
                .jsonPath("$.expires_in").isEqualTo(28_800);
        verify(iniciarSesion).ejecutar("l.rendon", "demo1234");
    }

    @Test
    void dadoCuerpoConCampoDesconocido_cuandoIniciaSesion_entoncesSeIgnoraY200() {
        // Dado
        when(iniciarSesion.ejecutar("l.rendon", "demo1234")).thenReturn(Mono.just(TOKEN));

        // Cuando / Entonces
        login("{\"usuario\":\"l.rendon\",\"clave\":\"demo1234\",\"recordarme\":true}")
                .expectStatus().isOk()
                .expectBody().jsonPath("$.access_token").isEqualTo("abc.def.ghi");
        verify(iniciarSesion).ejecutar("l.rendon", "demo1234");
    }

    @Test
    void dadoCuerpoVacio_cuandoIniciaSesion_entonces400ConErroresDeUsuarioYClave() {
        // Dado
        String cuerpo = "{}";

        // Cuando / Entonces
        login(cuerpo)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Solicitud inválida")
                .jsonPath("$.errores.length()").isEqualTo(2)
                .jsonPath("$.errores[?(@.campo == 'usuario')]").exists()
                .jsonPath("$.errores[?(@.campo == 'clave')]").exists();
        verify(iniciarSesion, never()).ejecutar(anyString(), anyString());
    }

    @ParameterizedTest
    @CsvSource({
        "51, 8, usuario",
        "8, 73, clave",
        "0, 8, usuario",
    })
    void dadoCampoFueraDeLimite_cuandoIniciaSesion_entonces400ConElCampo(int largoUsuario, int largoClave,
                                                                         String campo) {
        // Dado: usuario máx. 50, clave máx. 72 (límite de BCrypt), ninguno vacío
        String cuerpo = cuerpo("u".repeat(largoUsuario), "c".repeat(largoClave));

        // Cuando / Entonces
        login(cuerpo)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errores.length()").isEqualTo(1)
                .jsonPath("$.errores[0].campo").isEqualTo(campo);
        verify(iniciarSesion, never()).ejecutar(anyString(), anyString());
    }

    @Test
    void dadoUsuarioDe50YClaveDe72Caracteres_cuandoIniciaSesion_entoncesSeAceptaEnElLimite() {
        // Dado
        String usuario = "u".repeat(50);
        String clave = "c".repeat(72);
        when(iniciarSesion.ejecutar(usuario, clave)).thenReturn(Mono.just(TOKEN));

        // Cuando / Entonces
        login(cuerpo(usuario, clave)).expectStatus().isOk();
        verify(iniciarSesion).ejecutar(usuario, clave);
    }

    @Test
    void dadoCredencialesInvalidas_cuandoIniciaSesion_entonces401GenericoSinRevelarElUsuario() {
        // Dado
        when(iniciarSesion.ejecutar("l.rendon", "mala"))
                .thenReturn(Mono.error(new CredencialesInvalidasException("l.rendon")));

        // Cuando / Entonces
        login(cuerpo("l.rendon", "mala"))
                .expectStatus().isUnauthorized()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.title").isEqualTo("No autenticado")
                .jsonPath("$.detail").isEqualTo("Usuario o clave incorrectos")
                .jsonPath("$.usuario").doesNotExist();
    }

    @Test
    void dadoJsonMalFormado_cuandoIniciaSesion_entonces400ConCampoCuerpo() {
        // Dado
        String cuerpo = "{\"usuario\":";

        // Cuando / Entonces
        login(cuerpo)
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.errores[0].campo").isEqualTo("cuerpo");
        verify(iniciarSesion, never()).ejecutar(anyString(), anyString());
    }

    @Test
    void dadoFalloInesperadoEnElCasoDeUso_cuandoIniciaSesion_entonces500GenericoSinMensajeTecnico() {
        // Dado
        when(iniciarSesion.ejecutar("l.rendon", "demo1234"))
                .thenReturn(Mono.error(new IllegalStateException("detalle técnico interno")));

        // Cuando / Entonces
        login(cuerpo("l.rendon", "demo1234"))
                .expectStatus().is5xxServerError()
                .expectBody()
                .jsonPath("$.detail").isEqualTo("Error interno")
                .jsonPath("$.trace").doesNotExist();
    }

    private WebTestClient.ResponseSpec login(String cuerpo) {
        return cliente.post().uri("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo)
                .exchange();
    }

    private static String cuerpo(String usuario, String clave) {
        return "{\"usuario\":\"" + usuario + "\",\"clave\":\"" + clave + "\"}";
    }
}
