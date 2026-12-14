package com.ias.prueba.infrastructure.drivenadapters.configuracion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ias.prueba.infrastructure.config.SeguridadProperties;
import com.ias.prueba.infrastructure.config.SeguridadProperties.UsuarioDemo;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import reactor.test.StepVerifier;

/**
 * ADR-018: usuarios de demostración en configuración. Clave correcta → acreditado con agencia y rol configurados;
 * clave incorrecta o usuario inexistente → vacío, comparando siempre con el codificador (contra un hash ficticio si
 * el usuario no existe) y fuera del event loop.
 */
@ExtendWith(MockitoExtension.class)
class CredencialesConfiguracionAdapterTest {

    private static final String HASH_FICTICIO = "{bcrypt}hash-ficticio";
    private static final String HASH_RENDON = "{bcrypt}hash-rendon";
    private static final UsuarioDemo RENDON = new UsuarioDemo("l.rendon", HASH_RENDON, "AG-12", "ANALISTA");
    private static final UsuarioDemo AUDITOR = new UsuarioDemo("x.auditor", "{bcrypt}hash-auditor", "AG-12", "AUDITOR");
    /** Hash de "demo1234" de l.rendon copiado de application.yml. */
    private static final String HASH_RENDON_YML =
            "{bcrypt}$2a$10$S2k5W7mS..RHe8L12neFCOidAKnyOvC4Vu1mUYbCHnJ4IuHUu93Wy";

    @Mock
    private PasswordEncoder codificador;

    @Test
    void dadoUsuarioYClaveCorrectos_cuandoAutentica_entoncesAcreditadoConAgenciaYRolDeLaConfiguracion() {
        // Dado
        var adaptador = adaptadorCon(RENDON, AUDITOR);
        when(codificador.matches("demo1234", HASH_RENDON)).thenReturn(true);

        // Cuando / Entonces
        StepVerifier.create(adaptador.autenticar("l.rendon", "demo1234"))
                .assertNext(acreditado -> {
                    assertEquals("l.rendon", acreditado.analista().usuario());
                    assertEquals("AG-12", acreditado.analista().agencia());
                    assertEquals("ANALISTA", acreditado.rol());
                })
                .verifyComplete();
    }

    @Test
    void dadoUsuarioConRolAuditor_cuandoAutentica_entoncesAcreditadoConRolAuditor() {
        // Dado: el rol se toma tal cual de la configuración; la autorización (403) la decide la cadena de seguridad
        var adaptador = adaptadorCon(RENDON, AUDITOR);
        when(codificador.matches("demo1234", "{bcrypt}hash-auditor")).thenReturn(true);

        // Cuando / Entonces
        StepVerifier.create(adaptador.autenticar("x.auditor", "demo1234"))
                .assertNext(acreditado -> assertEquals("AUDITOR", acreditado.rol()))
                .verifyComplete();
    }

    @Test
    void dadoClaveIncorrecta_cuandoAutentica_entoncesVacioTrasCompararConElHashDelUsuario() {
        // Dado
        var adaptador = adaptadorCon(RENDON);
        when(codificador.matches("mala", HASH_RENDON)).thenReturn(false);

        // Cuando / Entonces
        StepVerifier.create(adaptador.autenticar("l.rendon", "mala")).verifyComplete();
        verify(codificador).matches("mala", HASH_RENDON);
    }

    @Test
    void dadoUsuarioInexistente_cuandoAutentica_entoncesVacioYAunAsiComparaContraElHashFicticio() {
        // Dado: aunque el hash ficticio "coincidiera", un usuario inexistente nunca se acredita
        var adaptador = adaptadorCon(RENDON);
        when(codificador.matches("demo1234", HASH_FICTICIO)).thenReturn(true);

        // Cuando / Entonces
        StepVerifier.create(adaptador.autenticar("no.existe", "demo1234")).verifyComplete();
        verify(codificador).matches("demo1234", HASH_FICTICIO);
    }

    @Test
    void dadoCredenciales_cuandoAutentica_entoncesComparaLaClaveFueraDelEventLoop() {
        // Dado: BCrypt consume CPU, debe correr en boundedElastic
        var adaptador = adaptadorCon(RENDON);
        var hilo = new AtomicReference<String>();
        when(codificador.matches("demo1234", HASH_RENDON)).thenAnswer(invocacion -> {
            hilo.set(Thread.currentThread().getName());
            return true;
        });

        // Cuando
        StepVerifier.create(adaptador.autenticar("l.rendon", "demo1234"))
                .assertNext(acreditado -> assertEquals("l.rendon", acreditado.analista().usuario()))
                .verifyComplete();

        // Entonces
        assertTrue(hilo.get().startsWith("boundedElastic"), "hilo=" + hilo.get());
    }

    @Test
    void dadoUsuariosDuplicadosEnConfiguracion_cuandoSeCreaElAdaptador_entoncesFallaSinExponerElHash() {
        // Dado
        var duplicado = new UsuarioDemo("l.rendon", "{bcrypt}otro-hash", "AG-07", "ANALISTA");
        var propiedades = new SeguridadProperties(null, List.of(RENDON, duplicado));

        // Cuando
        var ex = assertThrows(IllegalStateException.class,
                () -> new CredencialesConfiguracionAdapter(propiedades, codificador));

        // Entonces
        assertTrue(ex.getMessage().startsWith("Duplicate key l.rendon"), ex.getMessage());
        assertFalse(ex.getMessage().contains("hash"), ex.getMessage());
    }

    @Test
    void dadoHashBcryptDeLaConfiguracionYCodificadorReal_cuandoAutenticaConDemo1234_entoncesAcredita() {
        // Dado: el codificador delegante real (el mismo bean de AutenticacionConfig) y el hash de application.yml
        var usuario = new UsuarioDemo("l.rendon", HASH_RENDON_YML, "AG-12", "ANALISTA");
        var adaptador = new CredencialesConfiguracionAdapter(
                new SeguridadProperties(null, List.of(usuario)), PasswordEncoderFactories.createDelegatingPasswordEncoder());

        // Cuando / Entonces
        StepVerifier.create(adaptador.autenticar("l.rendon", "demo1234"))
                .assertNext(acreditado -> assertEquals("AG-12", acreditado.analista().agencia()))
                .verifyComplete();
        StepVerifier.create(adaptador.autenticar("l.rendon", "demo12345")).verifyComplete();
    }

    private CredencialesConfiguracionAdapter adaptadorCon(UsuarioDemo... usuarios) {
        when(codificador.encode(anyString())).thenReturn(HASH_FICTICIO);
        return new CredencialesConfiguracionAdapter(new SeguridadProperties(null, List.of(usuarios)), codificador);
    }
}
