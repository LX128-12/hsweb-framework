package org.hswebframework.web.crud.configuration.kingbase;

import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.supports.kingbase.oracle.KingbaseOracleDialect;
import org.hswebframework.ezorm.rdb.supports.kingbase.oracle.KingbaseOracleSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;
import org.hswebframework.web.crud.configuration.DialectProviders;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KingbaseOracleDialectProviderTest {

    @Test
    void testLookupKingbaseOracleDialect() {
        assertKingbaseProvider(DialectProviders.lookup("kingbase-oracle"), "kingbase-oracle");
    }

    @Test
    void testLookupKingbaseOracleDialectAlias() {
        assertKingbaseProvider(DialectProviders.lookup("kingbase_oracle"), "kingbase_oracle");
    }

    private void assertKingbaseProvider(DialectProvider provider, String name) {
        assertEquals(name, provider.name());
        assertEquals("?", provider.getBindSymbol());
        assertEquals("select 1", provider.getValidationSql());
        assertTrue(provider.getDialect() instanceof KingbaseOracleDialect);
        assertEquals("kingbase-oracle", provider.getDialect().getId());

        RDBSchemaMetadata schema = provider.createSchema("public");
        assertTrue(schema instanceof KingbaseOracleSchemaMetadata);
        assertEquals("public", schema.getName());
        assertEquals("kingbase-oracle", schema.getDialect().getId());
    }
}
