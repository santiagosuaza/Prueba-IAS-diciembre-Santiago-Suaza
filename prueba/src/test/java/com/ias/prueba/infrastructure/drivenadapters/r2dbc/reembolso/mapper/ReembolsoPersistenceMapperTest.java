package com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso.mapper;

import static com.ias.prueba.fixtures.ReembolsoBuilder.re7107EnRevision;
import static com.ias.prueba.fixtures.ReembolsoBuilder.unReembolso;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso.ReembolsoEntity;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** T-04: dominio ↔ fila campo a campo, con id/versión null al insertar y liquidación ausente en NULL. */
class ReembolsoPersistenceMapperTest {

    @Test
    void dadoReembolsoSinId_cuandoSeMapeaAEntidad_entoncesIdYVersionNull() {
        // Dado
        Reembolso nuevo = unReembolso().sinId().conVersion(3).construir();

        // Cuando
        ReembolsoEntity fila = ReembolsoPersistenceMapper.aEntidad(nuevo);

        // Entonces
        assertNull(fila.id());
        assertNull(fila.version());
        assertEquals("aprobado", fila.decision());
        assertEquals("pago_en_proceso", fila.estado());
        assertEquals(new BigDecimal("704000"), fila.valorAPagar());
    }

    @Test
    void dadoReembolsoEnRevision_cuandoSeMapeaAEntidad_entoncesColumnasDeLiquidacionNull() {
        // Dado
        Reembolso enRevision = re7107EnRevision().construir();

        // Cuando
        ReembolsoEntity fila = ReembolsoPersistenceMapper.aEntidad(enRevision);

        // Entonces
        assertEquals(7107L, fila.id());
        assertEquals(0L, fila.version());
        assertNull(fila.valorReconocido());
        assertNull(fila.deducibleAplicado());
        assertNull(fila.coaseguro());
        assertNull(fila.valorAPagar());
        assertFalse(fila.pagoEnviado());
        assertNull(fila.idTransferencia());
    }

    @Test
    void dadoReembolsoConId_cuandoVaYVuelve_entoncesConservaTodosLosValores() {
        // Dado
        Reembolso original = unReembolso().conVersion(2).construir();

        // Cuando
        Reembolso deVuelta = ReembolsoPersistenceMapper.aDominio(ReembolsoPersistenceMapper.aEntidad(original));

        // Entonces
        assertEquals(original, deVuelta);
    }

    @Test
    void dadoFilaEnRevision_cuandoSeMapeaADominio_entoncesSinLiquidacion() {
        // Dado
        ReembolsoEntity fila = ReembolsoPersistenceMapper.aEntidad(re7107EnRevision().construir());

        // Cuando
        Reembolso reembolso = ReembolsoPersistenceMapper.aDominio(fila);

        // Entonces
        assertEquals(Optional.empty(), reembolso.liquidacion());
        assertEquals("cups_sin_tarifa", reembolso.motivo());
    }
}
