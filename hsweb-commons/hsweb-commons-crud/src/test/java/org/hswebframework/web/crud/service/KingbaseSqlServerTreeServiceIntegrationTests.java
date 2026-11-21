package org.hswebframework.web.crud.service;

public class KingbaseSqlServerTreeServiceIntegrationTests extends AbstractKingbaseTreeServiceIntegrationTests {
    @Override
    protected String mode() { return "sqlserver"; }

    @Override
    protected String defaultUrl() { return "r2dbc:kingbase://127.0.0.1:54323/test?mode=sqlserver"; }
}
