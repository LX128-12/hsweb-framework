package org.hswebframework.web.crud.configuration.kingbaseES;

import org.hswebframework.web.crud.TestApplication;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.IfProfileValue;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

@RunWith(SpringJUnit4ClassRunner.class)
@IfProfileValue(name = "kingbase.sqlserver.r2dbc.integration", value = "true")
@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
        "spring.r2dbc.pool.enabled=false",
        "spring.r2dbc.url=${kingbase.sqlserver.r2dbc.url:r2dbc:kingbase://127.0.0.1:54323/test?mode=sqlserver}",
        "spring.r2dbc.username=${kingbase.sqlserver.r2dbc.username:system}",
        "spring.r2dbc.password=${kingbase.sqlserver.r2dbc.password:}",
        "easyorm.dialect=kingbase-sqlserver",
        "easyorm.default-schema=public",
        "easyorm.auto-ddl=false"
    }
)
public class KingbaseSqlServerR2dbcIntegrationTests extends AbstractKingbaseR2dbcIntegrationTests {
    @Override
    protected String mode() { return "sqlserver"; }

    @Override
    protected String dialectId() { return "kingbase-sqlserver"; }
}
