package org.hswebframework.web.crud.configuration.kingbaseES;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import org.junit.Test;
import org.springframework.data.r2dbc.dialect.DialectResolver;
import org.springframework.data.r2dbc.dialect.PostgresDialect;
import reactor.core.publisher.Mono;

import static org.junit.Assert.assertSame;

public class KingbaseR2dbcDialectProviderTest {

    @Test
    public void shouldResolvePostgresProtocolDialectForKingbase() {
        assertSame(PostgresDialect.INSTANCE, DialectResolver.getDialect(new KingbaseConnectionFactory()));
    }

    private static final class KingbaseConnectionFactory implements ConnectionFactory {

        @Override
        public org.reactivestreams.Publisher<? extends Connection> create() {
            return Mono.error(new UnsupportedOperationException("This test only resolves the dialect"));
        }

        @Override
        public ConnectionFactoryMetadata getMetadata() {
            return () -> "KingbaseES";
        }
    }
}
