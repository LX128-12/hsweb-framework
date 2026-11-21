package org.hswebframework.web.crud.query;

/**
 * Compatibility probe. Native SQL containing bracket-quoted identifiers currently
 * fails in the framework's unchanged SQL parser; keep these failures visible.
 */
public class KingbaseSqlServerQueryHelperIntegrationTests extends AbstractKingbaseQueryHelperIntegrationTests {
    @Override
    protected String mode() { return "sqlserver"; }

    @Override
    protected String defaultUrl() { return "r2dbc:kingbase://127.0.0.1:54323/test?mode=sqlserver"; }
}
