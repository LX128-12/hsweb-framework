package org.hswebframework.web.crud.configuration.kingbaseES;

public class KingbaseMysqlFrameworkIntegrationTests extends AbstractKingbaseFrameworkIntegrationTests {
    @Override
    protected String mode() { return "mysql"; }

    @Override
    protected String defaultUrl() { return "r2dbc:kingbase://127.0.0.1:54321/test?mode=mysql"; }
}
