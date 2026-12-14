package com.ias.prueba.infrastructure.drivenadapters.r2dbc.solicitud;

import com.ias.prueba.domain.model.solicitud.gateways.ConsecutivoPort;
import java.util.Optional;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Consecutivos con AUTO_INCREMENT de MySQL (ADR-010): cada INSERT devuelve un número único entre instancias,
 * sin locks de aplicación. Un rollback deja un hueco, que se acepta.
 */
@Component
public class ConsecutivoAdapter implements ConsecutivoPort {

    private static final String SQL_SOLICITUD = "INSERT INTO consecutivo_solicitud (creado_en) VALUES (NOW(6))";
    private static final String SQL_ASOCIADO = "INSERT INTO consecutivo_asociado (creado_en) VALUES (NOW(6))";
    private static final String COLUMNA = "numero";

    private final DatabaseClient databaseClient;

    public ConsecutivoAdapter(DatabaseClient databaseClient) {
        this.databaseClient = databaseClient;
    }

    @Override
    public Mono<Long> siguienteSolicitud() {
        return siguiente(SQL_SOLICITUD);
    }

    @Override
    public Mono<Long> siguienteAsociado() {
        return siguiente(SQL_ASOCIADO);
    }

    private Mono<Long> siguiente(String sql) {
        return databaseClient.sql(sql)
                .filter(statement -> statement.returnGeneratedValues(COLUMNA))
                .map(row -> Optional.ofNullable(row.get(COLUMNA, Long.class)))
                .one()
                .flatMap(Mono::justOrEmpty)
                .switchIfEmpty(Mono.error(new IllegalStateException("La BD no devolvió el consecutivo generado")));
    }
}
