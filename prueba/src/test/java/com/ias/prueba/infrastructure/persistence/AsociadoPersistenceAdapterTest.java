package com.ias.prueba.infrastructure.persistence;

import static com.ias.prueba.domain.model.DatosPrueba.aso0001;
import static com.ias.prueba.domain.model.DatosPrueba.documentoAso0001;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class AsociadoPersistenceAdapterTest {

    @Mock
    private AsociadoR2dbcRepository repositorio;

    @InjectMocks
    private AsociadoPersistenceAdapter adaptador;

    @Test
    void dadoDocumentoExistente_cuandoSeBusca_entoncesDevuelveAsociadoDeDominio() {
        // Dado
        when(repositorio.findByTipoDocumentoAndDocumento("CC", "1020456789")).thenReturn(Mono.just(entidadAso0001()));

        // Cuando / Entonces
        StepVerifier.create(adaptador.buscarPorDocumento(documentoAso0001()))
                .assertNext(asociado -> {
                    assertEquals("ASO-0001", asociado.id().valor());
                    assertEquals("PAG-02", asociado.datosLaborales().pagadoraId());
                    assertEquals(4_200_000, asociado.datosLaborales().salarioNeto());
                    assertEquals(null, asociado.contacto().celular());
                })
                .verifyComplete();
    }

    @Test
    void dadoDocumentoInexistente_cuandoSeBusca_entoncesMonoVacio() {
        // Dado
        when(repositorio.findByTipoDocumentoAndDocumento("CC", "1020456789")).thenReturn(Mono.empty());

        // Cuando / Entonces
        StepVerifier.create(adaptador.buscarPorDocumento(documentoAso0001())).verifyComplete();
    }

    @Test
    void dadoAsociadoNuevo_cuandoSeRegistra_entoncesGuardaEntidadNueva() {
        // Dado
        when(repositorio.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // Cuando / Entonces
        StepVerifier.create(adaptador.registrar(aso0001()))
                .assertNext(asociado -> assertEquals("ASO-0001", asociado.id().valor()))
                .verifyComplete();
        ArgumentCaptor<AsociadoEntity> entidad = ArgumentCaptor.forClass(AsociadoEntity.class);
        verify(repositorio).save(entidad.capture());
        assertTrue(entidad.getValue().isNew());
        assertEquals("3157782210", entidad.getValue().celular());
    }

    @Test
    void dadoAsociadoExistente_cuandoSeActualiza_entoncesGuardaEntidadNoNueva() {
        // Dado
        when(repositorio.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // Cuando / Entonces
        StepVerifier.create(adaptador.actualizar(aso0001()))
                .assertNext(asociado -> assertEquals("ASO-0001", asociado.id().valor()))
                .verifyComplete();
        ArgumentCaptor<AsociadoEntity> entidad = ArgumentCaptor.forClass(AsociadoEntity.class);
        verify(repositorio).save(entidad.capture());
        assertFalse(entidad.getValue().isNew());
    }

    /** ASO-0001 tal como está en la semilla: sin celular ni correo. */
    static AsociadoEntity entidadAso0001() {
        return new AsociadoEntity("ASO-0001", "CC", "1020456789", "Natalia Ospina Cárdenas", null, null, "PAG-02",
                LocalDate.of(2024, 6, 1), "INDEFINIDO", 4_200_000, 950_000);
    }
}
