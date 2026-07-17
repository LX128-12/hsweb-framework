package org.hswebframework.web.crud.configuration.kingbase;

import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.supports.kingbase.mysql.KingbaseMysqlDialect;
import org.hswebframework.ezorm.rdb.supports.kingbase.mysql.KingbaseMysqlSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;
import org.hswebframework.web.crud.configuration.DialectProviders;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KingbaseMysqlDialectProviderTest {

    @Test
    void testLookupKingbaseMysqlDialect() {
        assertKingbaseProvider(DialectProviders.lookup("kingbase-mysql"), "kingbase-mysql");
    }

    @Test
    void testLookupKingbaseMysqlDialectAlias() {
        assertKingbaseProvider(DialectProviders.lookup("kingbase_mysql"), "kingbase_mysql");
    }

    private void assertKingbaseProvider(DialectProvider provider, String name) {
        assertEquals(name, provider.name());
        assertEquals("?", provider.getBindSymbol());
        assertEquals("select 1", provider.getValidationSql());
        assertTrue(provider.getDialect() instanceof KingbaseMysqlDialect);
        assertEquals("kingbase-mysql", provider.getDialect().getId());

        RDBSchemaMetadata schema = provider.createSchema("public");
        assertTrue(schema instanceof KingbaseMysqlSchemaMetadata);
        assertEquals("public", schema.getName());
        assertEquals("kingbase-mysql", schema.getDialect().getId());
    }
}
