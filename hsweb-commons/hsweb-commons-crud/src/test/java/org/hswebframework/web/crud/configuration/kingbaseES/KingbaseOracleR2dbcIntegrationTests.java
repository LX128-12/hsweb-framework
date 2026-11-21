package org.hswebframework.web.crud.configuration.kingbaseES;

import org.hswebframework.web.crud.TestApplication;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.IfProfileValue;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

@RunWith(SpringJUnit4ClassRunner.class)
@IfProfileValue(name = "kingbase.oracle.r2dbc.integration", value = "true")
@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
        "spring.r2dbc.pool.enabled=false",
        "spring.r2dbc.url=${kingbase.oracle.r2dbc.url:r2dbc:kingbase://127.0.0.1:54322/test?mode=oracle}",
        "spring.r2dbc.username=${kingbase.oracle.r2dbc.username:system}",
        "spring.r2dbc.password=${kingbase.oracle.r2dbc.password:}",
        "easyorm.dialect=kingbase-oracle",
        "easyorm.default-schema=public",
        "easyorm.auto-ddl=false"
    }
)
public class KingbaseOracleR2dbcIntegrationTests extends AbstractKingbaseR2dbcIntegrationTests {

    @Override
    protected String mode() {
        return "oracle";
    }

    @Override
    protected String dialectId() {
        return "kingbase-oracle";
    }
}
