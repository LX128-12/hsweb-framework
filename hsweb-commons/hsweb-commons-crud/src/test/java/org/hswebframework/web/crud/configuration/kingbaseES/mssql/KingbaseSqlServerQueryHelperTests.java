package org.hswebframework.web.crud.configuration.kingbaseES.mssql;

import org.hswebframework.web.crud.query.DefaultQueryHelperTest;
import org.hswebframework.web.crud.configuration.kingbaseES.support.KingbaseNativeTestSupport;
import org.junit.Ignore;
import org.junit.Test;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

/** Runs official QueryHelper tests with the documented SQL Server DISTINCT paging exclusion. */
@ContextConfiguration(initializers = KingbaseNativeTestSupport.Initializer.class)
@TestPropertySource(properties = "kingbase.test.mode=sqlserver")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class KingbaseSqlServerQueryHelperTests extends DefaultQueryHelperTest {

    @Override
    @Test
    @Ignore("Kingbase SQL Server rejects DISTINCT paging with ORDER BY (SELECT NULL): SQLSTATE 42P10")
    public void testDistinct() {
        super.testDistinct();
    }
}
