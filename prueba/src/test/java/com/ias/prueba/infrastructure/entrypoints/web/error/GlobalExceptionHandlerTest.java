package com.ias.prueba.infrastructure.entrypoints.web.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.ias.prueba.domain.exception.DatoInvalidoException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.libranza.CodigoRechazo;
import com.ias.prueba.infrastructure.entrypoints.web.error.ErrorCampo;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.SolicitudController;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.in.RadicarSolicitudRequest;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.validation.MapBindingResult;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ServerWebInputException;

/** Cada @ExceptionHandler invocado directamente: código HTTP y cuerpo del ProblemDetail (RFC 9457). */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void dadoDatoInvalidoEnMonto_cuandoSeManeja_entonces400ConCampoMonto() {
        // Dado
        var ex = new DatoInvalidoException("monto", "debe estar entre 1000000 y 80000000");

        // Cuando
        ProblemDetail problema = handler.datoInvalido(ex);

        // Entonces
        assertEquals(400, problema.getStatus());
        assertEquals(List.of(new ErrorCampo("monto", "debe estar entre 1000000 y 80000000")), errores(problema));
    }

    @Test
    void dadoBeanValidationSobreSalarioNeto_cuandoSeManeja_entonces400ConCampoEnSnakeCase() throws Exception {
        // Dado
        var resultado = new MapBindingResult(new HashMap<>(), "request");
        resultado.addError(new FieldError("request", "asociado.salarioNeto", "debe ser mayor que 0"));
        var parametro = new MethodParameter(
                SolicitudController.class.getMethod("radicar", RadicarSolicitudRequest.class), 0);
        var ex = new WebExchangeBindException(parametro, resultado);

        // Cuando
        ProblemDetail problema = handler.beanValidation(ex);

        // Entonces
        assertEquals(400, problema.getStatus());
        assertEquals(List.of(new ErrorCampo("asociado.salario_neto", "debe ser mayor que 0")), errores(problema));
    }

    @Test
    void dadoJsonMalFormado_cuandoSeManeja_entonces400ConCampoCuerpo() {
        // Dado
        var ex = new ServerWebInputException("Failed to read HTTP message: Unexpected end-of-input");

        // Cuando
        ProblemDetail problema = handler.entradaMalFormada(ex);

        // Entonces
        assertEquals(400, problema.getStatus());
        assertEquals(List.of(new ErrorCampo("cuerpo", "JSON mal formado o tipo de dato inválido")), errores(problema));
    }

    @Test
    void dadoReglaDeNegocio_cuandoSeManeja_entonces422ConCodigoYDetalle() {
        // Dado
        var ex = new ReglaNegocioException(CodigoRechazo.CAPACIDAD_INSUFICIENTE, "El compromiso 0.5512 supera");

        // Cuando
        ProblemDetail problema = handler.reglaNegocio(ex);

        // Entonces
        assertEquals(422, problema.getStatus());
        assertEquals("CAPACIDAD_INSUFICIENTE", problema.getProperties().get("codigo"));
        assertEquals("El compromiso 0.5512 supera", problema.getProperties().get("detalle"));
    }

    @Test
    void dadoNoEncontrado_cuandoSeManeja_entonces404ConDetalleFijo() {
        // Dado
        var ex = new NoEncontradoException("Solicitud no encontrada");

        // Cuando
        ProblemDetail problema = handler.noEncontrado(ex);

        // Entonces
        assertEquals(404, problema.getStatus());
        assertEquals("Solicitud no encontrada", problema.getDetail());
    }

    @Test
    void dadoClaveDuplicada_cuandoSeManeja_entonces409SinMensajeTecnico() {
        // Dado
        var ex = new DuplicateKeyException("Duplicate entry 'SOL-26-003990' for key 'PRIMARY'");

        // Cuando
        ProblemDetail problema = handler.conflicto(ex);

        // Entonces
        assertEquals(409, problema.getStatus());
        assertEquals("La solicitud entró en conflicto, reintente", problema.getDetail());
    }

    @Test
    void dadoErrorInesperado_cuandoSeManeja_entonces500ConDetalleGenerico() {
        // Dado
        var ex = new IllegalStateException("Table 'app.asociado' doesn't exist");

        // Cuando
        ProblemDetail problema = handler.inesperado(ex);

        // Entonces
        assertEquals(500, problema.getStatus());
        assertEquals("Error interno", problema.getDetail());
        assertFalse(String.valueOf(problema.getProperties()).contains("asociado"));
    }

    @Test
    void dadoSinCredenciales_cuandoSeManeja_entonces401NoAutenticadoYNo500() {
        // Dado
        var ex = new org.springframework.security.authentication.AuthenticationCredentialsNotFoundException(
                "An Authentication object was not found in the SecurityContext");

        // Cuando
        ProblemDetail problema = handler.noAutenticado(ex);

        // Entonces
        assertEquals(401, problema.getStatus());
        assertEquals("No autenticado", problema.getTitle());
        assertEquals("Autenticación requerida", problema.getDetail());
    }

    @SuppressWarnings("unchecked")
    private static List<ErrorCampo> errores(ProblemDetail problema) {
        return (List<ErrorCampo>) problema.getProperties().get("errores");
    }
}
