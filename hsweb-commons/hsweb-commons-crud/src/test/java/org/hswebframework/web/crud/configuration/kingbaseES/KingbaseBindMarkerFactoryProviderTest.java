package org.hswebframework.web.crud.configuration.kingbaseES;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import org.junit.Test;
import org.springframework.r2dbc.core.binding.BindMarkers;
import org.springframework.r2dbc.core.binding.BindMarkersFactory;
import org.springframework.r2dbc.core.binding.BindMarkersFactoryResolver;
import reactor.core.publisher.Mono;

import static org.junit.Assert.assertEquals;

public class KingbaseBindMarkerFactoryProviderTest {

    @Test
    public void shouldResolveDollarIndexedBindMarkersForKingbase() {
        BindMarkersFactory factory = BindMarkersFactoryResolver.resolve(new KingbaseConnectionFactory());
        BindMarkers bindMarkers = factory.create();

        assertEquals("$1", bindMarkers.next().getPlaceholder());
        assertEquals("$2", bindMarkers.next().getPlaceholder());
    }

    private static final class KingbaseConnectionFactory implements ConnectionFactory {

        @Override
        public org.reactivestreams.Publisher<? extends Connection> create() {
            return Mono.error(new UnsupportedOperationException("This test only resolves bind markers"));
        }

        @Override
        public ConnectionFactoryMetadata getMetadata() {
            return () -> "KingbaseES";
        }
    }
}
