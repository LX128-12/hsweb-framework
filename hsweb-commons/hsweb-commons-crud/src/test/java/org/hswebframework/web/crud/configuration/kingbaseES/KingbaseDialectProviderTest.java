package org.hswebframework.web.crud.configuration.kingbaseES;

import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.mysql.KingbaseMysqlDialect;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.mysql.KingbaseMysqlSchemaMetadata;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.oracle.KingbaseOracleDialect;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.oracle.KingbaseOracleSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;
import org.hswebframework.web.crud.configuration.DialectProviders;
import org.hswebframework.web.crud.configuration.EasyormProperties;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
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
    public void shouldRejectUnregisteredDialectName() {
        EasyormProperties properties = new EasyormProperties();
        String dialectName = "kingbase-not-registered";
        System.out.println("[方言接入异常] 配置 easyorm.dialect=" + dialectName);

        UnsupportedOperationException exception = assertThrows(
            UnsupportedOperationException.class,
            () -> properties.setDialect(dialectName)
        );
        System.out.println("[实际异常] " + exception.getClass().getName() + ": " + exception.getMessage());
        assertTrue(exception.getMessage().contains("unsupported dialect : " + dialectName));
        assertTrue(exception.getMessage().contains("all alive dialect :"));
        assertTrue(exception.getMessage().contains("kingbase-mysql"));
        assertTrue(exception.getMessage().contains("kingbase-oracle"));
        System.out.println("[验证结果] 未注册方言被拒绝，异常提示配置名称及当前可用方言，测试通过");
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
