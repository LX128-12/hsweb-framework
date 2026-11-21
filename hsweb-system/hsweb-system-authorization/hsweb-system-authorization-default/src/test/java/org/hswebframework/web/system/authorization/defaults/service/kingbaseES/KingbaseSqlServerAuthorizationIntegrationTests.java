package org.hswebframework.web.system.authorization.defaults.service.kingbaseES;

public class KingbaseSqlServerAuthorizationIntegrationTests extends AbstractKingbaseAuthorizationIntegrationTests {
    @Override
    protected String mode() { return "sqlserver"; }

    @Override
    protected String defaultUrl() { return "r2dbc:kingbase://127.0.0.1:54323/test?mode=sqlserver"; }
}
