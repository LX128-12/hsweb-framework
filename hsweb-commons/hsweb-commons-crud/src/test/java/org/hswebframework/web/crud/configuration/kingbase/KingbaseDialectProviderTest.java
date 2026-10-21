package org.hswebframework.web.crud.configuration.kingbase;

import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.supports.kingbase.mysql.KingbaseMysqlDialect;
import org.hswebframework.ezorm.rdb.supports.kingbase.mysql.KingbaseMysqlSchemaMetadata;
import org.hswebframework.ezorm.rdb.supports.kingbase.oracle.KingbaseOracleDialect;
import org.hswebframework.ezorm.rdb.supports.kingbase.oracle.KingbaseOracleSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;
import org.hswebframework.web.crud.configuration.DialectProviders;
import org.hswebframework.web.crud.configuration.EasyormProperties;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class KingbaseDialectProviderTest {

    @Test
    public void shouldResolveMysqlDialectThroughSpi() {
        System.out.println("[SPI dialect] Verify MySQL dialect resolves to KingbaseMySQL with $ binding");
        assertMysqlProvider("kingbase-mysql");
    }

    private void assertMysqlProvider(String name) {
        DialectProvider provider = DialectProviders.lookup(name);

        assertEquals(name, provider.name());
        assertEquals("$", provider.getBindSymbol());
        assertTrue(provider.getDialect() instanceof KingbaseMysqlDialect);
        assertEquals("kingbase-mysql", provider.getDialect().getId());
        assertTrue(provider.createSchema("public") instanceof KingbaseMysqlSchemaMetadata);

        EasyormProperties properties = new EasyormProperties();
        properties.setDialect(name);
        RDBSchemaMetadata schema = properties.createSchema("public");
        System.out.println("[SPI dialect] name=" + name
                + ", provider=" + provider.getClass().getSimpleName()
                + ", dialect=" + provider.getDialect().getId()
                + ", bindSymbol=" + provider.getBindSymbol()
                + ", schema=" + schema.getClass().getSimpleName());
        assertTrue(schema instanceof KingbaseMysqlSchemaMetadata);
    }


    @Test
    public void shouldResolveOracleDialectThroughSpi() {
        assertOracleProvider("kingbase-oracle");
    }

    private void assertOracleProvider(String name) {
        DialectProvider provider = DialectProviders.lookup(name);

        assertEquals(name, provider.name());
        assertEquals("$", provider.getBindSymbol());
        assertEquals("select 1 from dual", provider.getValidationSql());
        assertTrue(provider.getDialect() instanceof KingbaseOracleDialect);
        assertEquals("kingbase-oracle", provider.getDialect().getId());
        assertTrue(provider.createSchema("public") instanceof KingbaseOracleSchemaMetadata);

        EasyormProperties properties = new EasyormProperties();
        properties.setDialect(name);
        RDBSchemaMetadata schema = properties.createSchema("public");
        assertTrue(schema instanceof KingbaseOracleSchemaMetadata);
    }
}
