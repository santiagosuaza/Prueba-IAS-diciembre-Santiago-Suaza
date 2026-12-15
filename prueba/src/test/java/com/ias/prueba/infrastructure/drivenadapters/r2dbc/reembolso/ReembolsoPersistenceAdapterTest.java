package com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso;

import static com.ias.prueba.fixtures.ReembolsoBuilder.unReembolso;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ias.prueba.domain.exception.FacturaRepetidaException;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso.mapper.ReembolsoPersistenceMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** T-04: el adaptador devuelve dominio y traduce la carrera por CUFE (UNIQUE) a RN-01. */
@ExtendWith(MockitoExtension.class)
class ReembolsoPersistenceAdapterTest {

    private static final String CUFE_7103 = "b7e05c19d4a28f60";

    @Mock
    private ReembolsoR2dbcRepository repositorio;
    @InjectMocks
    private ReembolsoPersistenceAdapter adaptador;

    @Test
    void dadoReembolsoNuevo_cuandoSeGuarda_entoncesInsertaSinIdNiVersionYDevuelveDominio() {
        // Dado
        Reembolso nuevo = unReembolso().sinId().construir();
        ReembolsoEntity guardada = ReembolsoPersistenceMapper.aEntidad(unReembolso().construir());
        when(repositorio.save(any())).thenReturn(Mono.just(guardada));

        // Cuando
        Mono<Reembolso> resultado = adaptador.guardar(nuevo);

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(r -> assertEquals("RE-7103", r.codigo()))
                .verifyComplete();
        ArgumentCaptor<ReembolsoEntity> entidad = ArgumentCaptor.forClass(ReembolsoEntity.class);
        verify(repositorio).save(entidad.capture());
        assertNull(entidad.getValue().id());
        assertNull(entidad.getValue().version());
        assertEquals(CUFE_7103, entidad.getValue().cufe());
    }

    @Test
    void dadoDuplicateKeyYCufeExistente_cuandoSeGuarda_entoncesFacturaRepetidaConElExistente() {
        // Dado: otra transacción insertó el mismo CUFE primero
        when(repositorio.save(any())).thenReturn(Mono.error(new DuplicateKeyException("uk_reembolso_cufe")));
        when(repositorio.findByCufe(CUFE_7103))
                .thenReturn(Mono.just(ReembolsoPersistenceMapper.aEntidad(unReembolso().construir())));

        // Cuando
        Mono<Reembolso> resultado = adaptador.guardar(unReembolso().sinId().construir());

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof FacturaRepetidaException f
                        && "RE-7103".equals(f.reembolsoExistente()))
                .verify();
    }

    @Test
    void dadoDuplicateKeyYCufeInexistente_cuandoSeGuarda_entoncesPropagaLaDuplicateKeyOriginal() {
        // Dado: la violación fue de otra clave única (idempotencia)
        var original = new DuplicateKeyException("uk_reembolso_idem");
        when(repositorio.save(any())).thenReturn(Mono.error(original));
        when(repositorio.findByCufe(CUFE_7103)).thenReturn(Mono.empty());

        // Cuando
        Mono<Reembolso> resultado = adaptador.guardar(unReembolso().sinId().construir());

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e == original)
                .verify();
    }

    @Test
    void dadoIdInexistente_cuandoSeBuscaPorId_entoncesVacio() {
        // Dado
        when(repositorio.findById(9999L)).thenReturn(Mono.empty());

        // Cuando
        Mono<Reembolso> resultado = adaptador.buscarPorId(9999L);

        // Entonces
        StepVerifier.create(resultado).verifyComplete();
        verify(repositorio).findById(9999L);
    }

    @Test
    void dadoFilaExistente_cuandoSeBuscaPorIdempotencia_entoncesDevuelveDominio() {
        // Dado
        when(repositorio.findByAseguradoAndIdempotencyKey("R-201", "clave-7103"))
                .thenReturn(Mono.just(ReembolsoPersistenceMapper.aEntidad(unReembolso().construir())));

        // Cuando
        Mono<Reembolso> resultado = adaptador.buscarPorIdempotencia("R-201", "clave-7103");

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(r -> assertEquals("clave-7103", r.idempotencyKey()))
                .verifyComplete();
    }
}
