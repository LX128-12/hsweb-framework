package org.hswebframework.web.crud.query;

public class KingbaseOracleQueryHelperIntegrationTests extends AbstractKingbaseQueryHelperIntegrationTests {
    @Override
    protected String mode() { return "oracle"; }

    @Override
    protected String defaultUrl() { return "r2dbc:kingbase://127.0.0.1:54322/test?mode=oracle"; }
}
