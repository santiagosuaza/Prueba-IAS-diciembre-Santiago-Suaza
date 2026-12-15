package com.ias.prueba.infrastructure.entrypoints.web.error;

import com.ias.prueba.domain.exception.FacturaRepetidaException;
import com.ias.prueba.domain.model.usuario.Usuario;
import com.ias.prueba.infrastructure.security.UsuarioHeaderMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Los dos @RestControllerAdvice juntos sobre un controller mínimo: el de negocio (HIGHEST_PRECEDENCE) gana al
 * Exception.class del técnico, y el JSON sale como ProblemDetail sin stacktrace.
 */
class ManejadoresDeErrorWebTest {

    @RestController
    static class ControladorDePrueba {

        @GetMapping("/factura-repetida")
        Mono<String> facturaRepetida() {
            return Mono.error(new FacturaRepetidaException("RE-7103"));
        }

        @GetMapping("/quien-soy")
        Mono<String> quienSoy(@RequestHeader(name = UsuarioHeaderMapper.ENCABEZADO, required = false) String x) {
            return Mono.fromCallable(() -> UsuarioHeaderMapper.aUsuario(x)).map(Usuario::codigo);
        }

        @GetMapping("/falla")
        Mono<String> falla() {
            return Mono.error(new IllegalStateException("Connection refused: localhost/127.0.0.1:3306"));
        }
    }

    private WebTestClient cliente;

    @BeforeEach
    void configurar() {
        cliente = WebTestClient.bindToController(new ControladorDePrueba())
                .controllerAdvice(new TecnicoExceptionHandler(), new NegocioExceptionHandler())
                .build();
    }

    @Test
    void dadoFacturaRepetida_cuandoSeLlama_entonces409ProblemDetailConReembolsoExistente() {
        // Dado: el controller lanza FacturaRepetidaException("RE-7103")

        // Cuando / Entonces
        cliente.get().uri("/factura-repetida").exchange()
                .expectStatus().isEqualTo(409)
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.codigo").isEqualTo("FACTURA_REPETIDA")
                .jsonPath("$.reembolso_existente").isEqualTo("RE-7103");
    }

    @Test
    void dadoSinEncabezadoXUsuario_cuandoSeLlama_entonces401NoAutenticadoYNo500() {
        // Dado: petición sin X-Usuario

        // Cuando / Entonces
        cliente.get().uri("/quien-soy").exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.codigo").isEqualTo("NO_AUTENTICADO")
                .jsonPath("$.title").isEqualTo("No autenticado");
    }

    @Test
    void dadoXUsuarioValido_cuandoSeLlama_entonces200ConElCodigoDelUsuario() {
        // Dado
        String encabezado = "asegurado:R-201";

        // Cuando / Entonces
        cliente.get().uri("/quien-soy").header(UsuarioHeaderMapper.ENCABEZADO, encabezado).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("R-201");
    }

    @Test
    void dadoUnErrorInesperado_cuandoSeLlama_entonces500GenericoSinMensajeTecnicoNiStacktrace() {
        // Dado: el controller falla con un error de conexión

        // Cuando / Entonces
        cliente.get().uri("/falla").exchange()
                .expectStatus().isEqualTo(500)
                .expectBody()
                .jsonPath("$.detail").isEqualTo("Error interno")
                .jsonPath("$.trace").doesNotExist()
                .jsonPath("$.exception").doesNotExist()
                .jsonPath("$.message").doesNotExist();
    }
}
