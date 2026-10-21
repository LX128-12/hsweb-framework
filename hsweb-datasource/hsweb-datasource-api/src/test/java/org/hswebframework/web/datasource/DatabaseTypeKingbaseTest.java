package org.hswebframework.web.datasource;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DatabaseTypeKingbaseTest {

    @Test
    public void shouldRecognizeKingbaseJdbcUrls() {
        assertEquals(DatabaseType.kingbase,
            DatabaseType.fromJdbcUrl("jdbc:kingbase8://127.0.0.1:54321/test"));
        assertEquals("com.kingbase8.Driver", DatabaseType.kingbase.getDriverClassName());
        assertEquals("com.kingbase8.xa.KBXADataSource", DatabaseType.kingbase.getXaDataSourceClassName());
        assertEquals("select 1", DatabaseType.kingbase.getTestQuery());
    }
}
