package org.hswebframework.web.crud.configuration.kingbaseES;

import org.hswebframework.ezorm.rdb.metadata.RDBDatabaseMetadata;
import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.mssql.KingbaseSqlServerDialect;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.mssql.KingbaseSqlServerSchemaMetadata;
import org.hswebframework.ezorm.rdb.supports.mssql.SqlServerSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;
import org.hswebframework.web.crud.configuration.DialectProviders;
import org.hswebframework.web.crud.configuration.EasyormProperties;
import org.junit.Test;

import java.util.ServiceLoader;

import static org.junit.Assert.*;

public class KingbaseSqlServerDialectProviderTest {

    @Test
    public void shouldResolveSqlServerDialectThroughSpiAndProperties() {
        long registered = ServiceLoader.load(DialectProvider.class).stream()
            .filter(provider -> provider.type() == KingbaseSqlServerDialectProvider.class)
            .count();
        assertEquals(1L, registered);

        DialectProvider provider = DialectProviders.lookup("kingbase-sqlserver");
        assertEquals(KingbaseSqlServerDialectProvider.class, provider.getClass());
        assertEquals("kingbase-sqlserver", provider.name());
        assertEquals("$", provider.getBindSymbol());
        assertEquals("select 1", provider.getValidationSql());
        assertEquals(KingbaseSqlServerDialect.class, provider.getDialect().getClass());
        assertEquals("kingbase-sqlserver", provider.getDialect().getId());

        EasyormProperties properties = new EasyormProperties();
        properties.setDialect("kingbase-sqlserver");
        properties.setDefaultSchema("dbo");
        properties.setSchemas(new String[]{"reporting"});
        RDBDatabaseMetadata database = properties.createDatabaseMetadata();
        assertEquals("kingbase-sqlserver", database.getDialect().getId());
        assertEquals("dbo", database.getCurrentSchema().getName());
        for (String name : new String[]{"dbo", "reporting"}) {
            RDBSchemaMetadata schema = database.getSchema(name).orElseThrow(AssertionError::new);
            assertEquals(KingbaseSqlServerSchemaMetadata.class, schema.getClass());
            assertEquals(name, schema.getName());
            assertEquals("kingbase-sqlserver", schema.getDialect().getId());
        }
    }

    @Test
    public void shouldKeepExistingDialectProviders() {
        assertEquals(KingbaseMysqlDialectProvider.class, DialectProviders.lookup("kingbase-mysql").getClass());
        assertEquals(KingbaseOracleDialectProvider.class, DialectProviders.lookup("kingbase-oracle").getClass());
        for (EasyormProperties.DialectEnum nativeDialect : EasyormProperties.DialectEnum.values()) {
            assertSame(nativeDialect, DialectProviders.lookup(nativeDialect.name()));
        }
        DialectProvider nativeSqlServer = DialectProviders.lookup("mssql");
        assertEquals("@arg", nativeSqlServer.getBindSymbol());
        assertEquals(SqlServerSchemaMetadata.class, nativeSqlServer.createSchema("dbo").getClass());
    }
}
