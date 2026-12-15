package com.ias.prueba.infrastructure.entrypoints.web.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

/** Errores técnicos: 400 con errores por campo, 409 de concurrencia, 500 genérico sin detalle técnico. */
class TecnicoExceptionHandlerTest {

    private final TecnicoExceptionHandler handler = new TecnicoExceptionHandler();

    private static WebExchangeBindException errorDeValidacion(FieldError... errores) throws NoSuchMethodException {
        var resultado = new BeanPropertyBindingResult(new Object(), "solicitud");
        for (FieldError error : errores) {
            resultado.addError(error);
        }
        var parametro = new MethodParameter(Object.class.getMethod("equals", Object.class), 0);
        return new WebExchangeBindException(parametro, resultado);
    }

    @Test
    void dadoErroresDeBeanValidation_cuandoSeManejan_entonces400ConCamposEnSnakeCaseYMotivo() throws Exception {
        // Dado
        var ex = errorDeValidacion(
                new FieldError("solicitud", "nitPrestador", "no debe estar vacío"),
                new FieldError("solicitud", "cantidad", "debe ser mayor que 0"));

        // Cuando
        ProblemDetail problema = handler.beanValidation(ex);

        // Entonces
        assertEquals(400, problema.getStatus());
        assertEquals("Datos de entrada inválidos", problema.getDetail());
        assertEquals(List.of(new ErrorCampo("nit_prestador", "no debe estar vacío"),
                new ErrorCampo("cantidad", "debe ser mayor que 0")), problema.getProperties().get("errores"));
    }

    @Test
    void dadoUnErrorDeCampoSinMensaje_cuandoSeManeja_entoncesElMotivoEsValorInvalido() throws Exception {
        // Dado
        var ex = errorDeValidacion(new FieldError("solicitud", "fechaServicio", null, false, null, null, null));

        // Cuando
        ProblemDetail problema = handler.beanValidation(ex);

        // Entonces
        assertEquals(List.of(new ErrorCampo("fecha_servicio", "valor inválido")),
                problema.getProperties().get("errores"));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"nitPrestador, nit_prestador", "cufe, cufe", "valorPagado, valor_pagado", "idempotencyKey, idempotency_key"})
    void dadoUnCampoEnCamelCase_cuandoSeConvierte_entoncesQuedaEnSnakeCase(String campo, String esperado) {
        // Dado: el campo

        // Cuando
        String snake = ErroresValidacion.aSnakeCase(campo);

        // Entonces
        assertEquals(esperado, snake);
    }

    @Test
    void dadoUnCuerpoMalFormadoOSinIdempotencyKey_cuandoSeManeja_entonces400SinDetalleTecnico() {
        // Dado
        var ex = new ServerWebInputException("Required header 'Idempotency-Key' is not present");

        // Cuando
        ProblemDetail problema = handler.entradaMalFormada(ex);

        // Entonces
        assertEquals(400, problema.getStatus());
        assertEquals(List.of(new ErrorCampo("peticion", "Cuerpo o encabezados inválidos")),
                problema.getProperties().get("errores"));
        assertFalse(problema.getDetail().contains("Idempotency-Key"));
    }

    @Test
    void dadoUnaClaveDuplicadaEnLaBd_cuandoSeManeja_entonces409GenericoSinElMensajeSql() {
        // Dado
        var ex = new DuplicateKeyException("Duplicate entry 'b7e05c19d4a28f60' for key 'uk_reembolso_cufe'");

        // Cuando
        ProblemDetail problema = handler.conflictoConcurrencia(ex);

        // Entonces
        assertEquals(409, problema.getStatus());
        assertEquals("La solicitud entró en conflicto con otra, reintente", problema.getDetail());
        assertFalse(problema.toString().contains("b7e05c19d4a28f60"));
    }

    @Test
    void dadoUnBloqueoOptimistaFallido_cuandoSeManeja_entonces409Conflicto() {
        // Dado
        var ex = new OptimisticLockingFailureException("Version 3 no coincide");

        // Cuando
        ProblemDetail problema = handler.conflictoConcurrencia(ex);

        // Entonces
        assertEquals(409, problema.getStatus());
        assertEquals("Conflicto", problema.getTitle());
    }

    @ParameterizedTest(name = "{0} se respeta")
    @CsvSource({"NOT_FOUND, 404", "METHOD_NOT_ALLOWED, 405", "UNSUPPORTED_MEDIA_TYPE, 415"})
    void dadoUnaResponseStatusException_cuandoSeManeja_entoncesConservaElEstadoDeSpring(HttpStatus estado,
                                                                                        int esperado) {
        // Dado
        var ex = new ResponseStatusException(estado, "detalle interno");

        // Cuando
        ProblemDetail problema = handler.estadoHttp(ex);

        // Entonces
        assertEquals(esperado, problema.getStatus());
    }

    @Test
    void dadoUnErrorInesperado_cuandoSeManeja_entonces500ErrorInternoSinMensajeTecnico() {
        // Dado
        var ex = new IllegalStateException("Table 'app.reembolso' doesn't exist at R2dbcRepository.java:42");

        // Cuando
        ProblemDetail problema = handler.inesperado(ex);

        // Entonces
        assertEquals(500, problema.getStatus());
        assertEquals("Error interno", problema.getDetail());
        assertEquals("Error interno", problema.getTitle());
        assertFalse(problema.toString().contains("reembolso"));
    }
}
