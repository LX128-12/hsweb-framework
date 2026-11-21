package org.hswebframework.web.dictionary.service.kingbaseES;

public class KingbaseMysqlDictionaryIntegrationTests extends AbstractKingbaseDictionaryIntegrationTests {
    @Override
    protected String mode() { return "mysql"; }

    @Override
    protected String defaultUrl() { return "r2dbc:kingbase://127.0.0.1:54321/test?mode=mysql"; }
}
