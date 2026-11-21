package org.hswebframework.web.crud.events;

public class KingbaseSqlServerEntityEventIntegrationTests extends AbstractKingbaseEntityEventIntegrationTests {
    @Override
    protected String mode() { return "sqlserver"; }

    @Override
    protected String defaultUrl() { return "r2dbc:kingbase://127.0.0.1:54323/test?mode=sqlserver"; }
}
