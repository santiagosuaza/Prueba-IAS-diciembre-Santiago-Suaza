package com.ias.prueba.infrastructure.entrypoints.web.error;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ias.prueba.domain.exception.AccesoDenegadoException;
import com.ias.prueba.domain.exception.ConflictoException;
import com.ias.prueba.domain.exception.FacturaRepetidaException;
import com.ias.prueba.domain.exception.NoAutenticadoException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.exception.ReglaNegocioException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

/** Tabla 1.3/1.5: cada excepción de negocio se traduce al ProblemDetail con su estado y su "codigo". */
class NegocioExceptionHandlerTest {

    private final NegocioExceptionHandler handler = new NegocioExceptionHandler();

    private static void assertProblema(ProblemDetail problema, int estado, String titulo, String detalle,
                                       String codigo) {
        assertEquals(List.of(estado, titulo, detalle),
                List.of(problema.getStatus(), problema.getTitle(), problema.getDetail()));
        assertEquals(codigo, problema.getProperties().get("codigo"));
    }

    @Test
    void dadoFacturaRepetidaDeRe7103_cuandoSeManeja_entonces409ConReembolsoExistente() {
        // Dado
        var ex = new FacturaRepetidaException("RE-7103");

        // Cuando
        ProblemDetail problema = handler.facturaRepetida(ex);

        // Entonces
        assertProblema(problema, 409, "Factura repetida", "La factura ya fue radicada", "FACTURA_REPETIDA");
        assertEquals(Map.of("codigo", "FACTURA_REPETIDA", "reembolso_existente", "RE-7103"),
                problema.getProperties());
    }

    @Test
    void dadoNoEncontrado_cuandoSeManeja_entonces404ConCodigo() {
        // Dado
        var ex = new NoEncontradoException("ASEGURADO_NO_ENCONTRADO", "El asegurado no existe");

        // Cuando
        ProblemDetail problema = handler.noEncontrado(ex);

        // Entonces
        assertProblema(problema, 404, "No encontrado", "El asegurado no existe", "ASEGURADO_NO_ENCONTRADO");
    }

    @Test
    void dadoReglaDeNegocioViolada_cuandoSeManeja_entonces422ConCodigo() {
        // Dado
        var ex = new ReglaNegocioException("VALOR_RECONOCIDO_INVALIDO", "El valor reconocido supera el pagado");

        // Cuando
        ProblemDetail problema = handler.reglaNegocio(ex);

        // Entonces
        assertProblema(problema, 422, "Regla de negocio", "El valor reconocido supera el pagado",
                "VALOR_RECONOCIDO_INVALIDO");
    }

    @Test
    void dadoConflicto_cuandoSeManeja_entonces409ConCodigo() {
        // Dado
        var ex = new ConflictoException("IDEMPOTENCY_KEY_REUTILIZADA", "La clave ya se usó con otra factura");

        // Cuando
        ProblemDetail problema = handler.conflicto(ex);

        // Entonces
        assertProblema(problema, 409, "Conflicto", "La clave ya se usó con otra factura",
                "IDEMPOTENCY_KEY_REUTILIZADA");
    }

    @Test
    void dadoNoAutenticado_cuandoSeManeja_entonces401ConCodigo() {
        // Dado
        var ex = new NoAutenticadoException();

        // Cuando
        ProblemDetail problema = handler.noAutenticado(ex);

        // Entonces
        assertProblema(problema, 401, "No autenticado", "Usuario no autenticado", "NO_AUTENTICADO");
    }

    @Test
    void dadoAccesoDenegado_cuandoSeManeja_entonces403ConCodigo() {
        // Dado
        var ex = new AccesoDenegadoException();

        // Cuando
        ProblemDetail problema = handler.accesoDenegado(ex);

        // Entonces
        assertProblema(problema, 403, "Acceso denegado", "No tiene permiso para esta operación", "ACCESO_DENEGADO");
    }
}
