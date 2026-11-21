package org.hswebframework.web.crud.configuration.kingbaseES;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.data.r2dbc.dialect.DialectResolver;
import org.springframework.data.r2dbc.dialect.PostgresDialect;
import org.springframework.data.r2dbc.dialect.R2dbcDialect;

import java.util.Optional;

/**
 * Exposes the PostgreSQL-wire-protocol dialect to Spring Data R2DBC for KingbaseES.
 */
public class KingbaseR2dbcDialectProvider implements DialectResolver.R2dbcDialectProvider {

    @Override
    public Optional<R2dbcDialect> getDialect(ConnectionFactory connectionFactory) {
        if ("KingbaseES".equalsIgnoreCase(connectionFactory.getMetadata().getName())) {
            return Optional.of(PostgresDialect.INSTANCE);
        }
        return Optional.empty();
    }
}
