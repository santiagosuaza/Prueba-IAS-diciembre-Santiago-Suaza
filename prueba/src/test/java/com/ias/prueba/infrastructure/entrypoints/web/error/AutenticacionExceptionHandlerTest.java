package com.ias.prueba.infrastructure.entrypoints.web.error;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ias.prueba.domain.exception.CredencialesInvalidasException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.ProblemDetail;

/** ADR-018: credenciales inválidas → 401 «No autenticado» genérico; el log lleva el usuario saneado, nunca la clave. */
class AutenticacionExceptionHandlerTest {

    private final AutenticacionExceptionHandler handler = new AutenticacionExceptionHandler();
    private final Logger logger = (Logger) LoggerFactory.getLogger(AutenticacionExceptionHandler.class);
    private final ListAppender<ILoggingEvent> eventos = new ListAppender<>();

    @BeforeEach
    void setUp() {
        eventos.start();
        logger.addAppender(eventos);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(eventos);
    }

    @Test
    void dadoCredencialesInvalidas_cuandoSeManeja_entonces401NoAutenticadoConMensajeGenerico() {
        // Dado
        var ex = new CredencialesInvalidasException("l.rendon");

        // Cuando
        ProblemDetail problema = handler.credencialesInvalidas(ex);

        // Entonces
        assertEquals(401, problema.getStatus());
        assertEquals("No autenticado", problema.getTitle());
        assertEquals("Usuario o clave incorrectos", problema.getDetail());
        assertEquals(List.of("Inicio de sesión fallido usuario=l.rendon"), mensajesLogueados());
    }

    @Test
    void dadoUsuarioConSaltosDeLinea_cuandoSeManeja_entoncesElLogLosReemplazaPorGuionBajo() {
        // Dado: intento de inyectar una línea falsa en el log
        var ex = new CredencialesInvalidasException("atacante\r\nINFO login ok usuario=admin");

        // Cuando
        ProblemDetail problema = handler.credencialesInvalidas(ex);

        // Entonces
        assertEquals("Usuario o clave incorrectos", problema.getDetail());
        assertEquals(List.of("Inicio de sesión fallido usuario=atacante__INFO login ok usuario=admin"),
                mensajesLogueados());
    }

    private List<String> mensajesLogueados() {
        return eventos.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }
}
