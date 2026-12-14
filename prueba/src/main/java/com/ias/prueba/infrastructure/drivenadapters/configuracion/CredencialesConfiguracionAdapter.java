package com.ias.prueba.infrastructure.drivenadapters.configuracion;

import com.ias.prueba.domain.model.analista.Analista;
import com.ias.prueba.domain.model.analista.AnalistaAcreditado;
import com.ias.prueba.domain.model.analista.gateways.CredencialesPort;
import com.ias.prueba.infrastructure.config.SeguridadProperties;
import com.ias.prueba.infrastructure.config.SeguridadProperties.UsuarioDemo;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Usuarios de demostración leídos de seguridad.usuarios (ADR-018). BCrypt consume ~100 ms de CPU, por eso la
 * comparación corre en boundedElastic y no en el event loop. Si el usuario no existe se compara igual contra un
 * hash ficticio, para que el tiempo de respuesta no revele qué usuarios existen.
 */
@Component
public class CredencialesConfiguracionAdapter implements CredencialesPort {

    private final Map<String, UsuarioDemo> usuarios;
    private final PasswordEncoder codificador;
    private final String hashFicticio;

    public CredencialesConfiguracionAdapter(SeguridadProperties propiedades, PasswordEncoder codificador) {
        this.usuarios = propiedades.usuarios().stream()
                .collect(Collectors.toUnmodifiableMap(UsuarioDemo::usuario, Function.identity()));
        this.codificador = codificador;
        this.hashFicticio = codificador.encode(UUID.randomUUID().toString());
    }

    @Override
    public Mono<AnalistaAcreditado> autenticar(String usuario, String clave) {
        return Mono.fromCallable(() -> verificar(usuario, clave))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(Mono::justOrEmpty);
    }

    private Optional<AnalistaAcreditado> verificar(String usuario, String clave) {
        Optional<UsuarioDemo> encontrado = Optional.ofNullable(usuarios.get(usuario));
        String hash = encontrado.map(UsuarioDemo::clave).orElse(hashFicticio);
        boolean claveCorrecta = codificador.matches(clave, hash);
        return encontrado.filter(demo -> claveCorrecta).map(CredencialesConfiguracionAdapter::aDominio);
    }

    private static AnalistaAcreditado aDominio(UsuarioDemo demo) {
        return new AnalistaAcreditado(new Analista(demo.usuario(), demo.agencia()), demo.rol());
    }
}
