package org.hswebframework.web.crud.configuration.kingbase;

import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.supports.kingbase.mssql.KingbaseMssqlDialect;
import org.hswebframework.ezorm.rdb.supports.kingbase.mssql.KingbaseMssqlSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;
import org.hswebframework.web.crud.configuration.DialectProviders;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KingbaseSqlServerDialectProviderTest {

    @Test
    void testLookupKingbaseSqlServerDialect() {
        assertKingbaseProvider(DialectProviders.lookup("kingbase-sqlserver"), "kingbase-sqlserver");
    }

    @Test
    void testLookupKingbaseSqlServerDialectAlias() {
        assertKingbaseProvider(DialectProviders.lookup("kingbase_sqlserver"), "kingbase_sqlserver");
    }

    private void assertKingbaseProvider(DialectProvider provider, String name) {
        assertEquals(name, provider.name());
        assertEquals("@arg", provider.getBindSymbol());
        assertEquals("select 1", provider.getValidationSql());
        assertTrue(provider.getDialect() instanceof KingbaseMssqlDialect);
        assertEquals("kingbase-mssql", provider.getDialect().getId());

        RDBSchemaMetadata schema = provider.createSchema("public");
        assertTrue(schema instanceof KingbaseMssqlSchemaMetadata);
        assertEquals("public", schema.getName());
        assertEquals("kingbase-mssql", schema.getDialect().getId());
    }
}
