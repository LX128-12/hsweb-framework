package org.hswebframework.web.crud.configuration.kingbaseES;

public class KingbaseOracleFrameworkIntegrationTests extends AbstractKingbaseFrameworkIntegrationTests {
    @Override
    protected String mode() { return "oracle"; }

    @Override
    protected String defaultUrl() { return "r2dbc:kingbase://127.0.0.1:54322/test?mode=oracle"; }
}
