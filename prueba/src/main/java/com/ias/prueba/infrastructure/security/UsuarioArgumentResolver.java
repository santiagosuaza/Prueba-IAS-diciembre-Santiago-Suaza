package com.ias.prueba.infrastructure.security;

import com.ias.prueba.domain.model.usuario.Usuario;
import org.springframework.core.MethodParameter;
import org.springframework.web.reactive.BindingContext;
import org.springframework.web.reactive.result.method.HandlerMethodArgumentResolver;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Resuelve el parámetro Usuario de los controllers desde X-Usuario (ADR-004). Al ser el primer parámetro, su
 * error (401) gana a los de encabezados obligatorios o del body (400): la identidad se valida primero.
 */
public class UsuarioArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return Usuario.class.equals(parameter.getParameterType());
    }

    @Override
    public Mono<Object> resolveArgument(MethodParameter parameter, BindingContext bindingContext,
                                        ServerWebExchange exchange) {
        String encabezado = exchange.getRequest().getHeaders().getFirst(UsuarioHeaderMapper.ENCABEZADO);
        return Mono.fromCallable(() -> UsuarioHeaderMapper.aUsuario(encabezado));
    }
}
