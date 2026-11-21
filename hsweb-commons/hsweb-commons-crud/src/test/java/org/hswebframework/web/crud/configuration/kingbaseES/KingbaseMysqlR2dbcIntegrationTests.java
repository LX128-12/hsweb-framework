package org.hswebframework.web.crud.configuration.kingbaseES;

import org.hswebframework.web.crud.TestApplication;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.IfProfileValue;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

@RunWith(SpringJUnit4ClassRunner.class)
@IfProfileValue(name = "kingbase.mysql.r2dbc.integration", value = "true")
@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
        "spring.r2dbc.pool.enabled=false",
        "spring.r2dbc.url=${kingbase.mysql.r2dbc.url:r2dbc:kingbase://127.0.0.1:54321/test?mode=mysql}",
        "spring.r2dbc.username=${kingbase.mysql.r2dbc.username:system}",
        "spring.r2dbc.password=${kingbase.mysql.r2dbc.password:}",
        "easyorm.dialect=kingbase-mysql",
        "easyorm.default-schema=public",
        "easyorm.auto-ddl=false"
    }
)
public class KingbaseMysqlR2dbcIntegrationTests extends AbstractKingbaseR2dbcIntegrationTests {

    @Override
    protected String mode() {
        return "mysql";
    }

    @Override
    protected String dialectId() {
        return "kingbase-mysql";
    }
}
