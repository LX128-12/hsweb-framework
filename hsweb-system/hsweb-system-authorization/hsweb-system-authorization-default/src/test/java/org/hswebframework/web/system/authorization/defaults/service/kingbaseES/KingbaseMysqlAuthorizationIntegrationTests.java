package org.hswebframework.web.system.authorization.defaults.service.kingbaseES;

public class KingbaseMysqlAuthorizationIntegrationTests extends AbstractKingbaseAuthorizationIntegrationTests {
    @Override
    protected String mode() { return "mysql"; }

    @Override
    protected String defaultUrl() { return "r2dbc:kingbase://127.0.0.1:54321/test?mode=mysql"; }
}
