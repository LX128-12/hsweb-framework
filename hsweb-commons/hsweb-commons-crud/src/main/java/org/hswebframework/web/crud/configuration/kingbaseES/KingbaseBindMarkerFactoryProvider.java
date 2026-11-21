package org.hswebframework.web.crud.configuration.kingbaseES;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.r2dbc.core.binding.BindMarkersFactory;
import org.springframework.r2dbc.core.binding.BindMarkersFactoryResolver;

/**
 * Registers PostgreSQL-wire-protocol bind markers for the Kingbase R2DBC driver.
 */
public class KingbaseBindMarkerFactoryProvider
    implements BindMarkersFactoryResolver.BindMarkerFactoryProvider {

    private static final BindMarkersFactory BIND_MARKERS = BindMarkersFactory.indexed("$", 1);

    @Override
    public BindMarkersFactory getBindMarkers(ConnectionFactory connectionFactory) {
        if ("KingbaseES".equalsIgnoreCase(connectionFactory.getMetadata().getName())) {
            return BIND_MARKERS;
        }
        return null;
    }
}
