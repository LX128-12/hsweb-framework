package org.hswebframework.web.system.authorization.defaults.service.kingbaseES.mssql;

import org.hswebframework.web.system.authorization.defaults.service.reactive.DefaultReactiveAuthenticationManagerTest;
import org.hswebframework.web.crud.configuration.kingbaseES.support.KingbaseNativeTestSupport;
import org.hswebframework.web.system.authorization.defaults.service.reactive.ReactiveTestApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

/** Runs the unchanged official DefaultReactiveAuthenticationManagerTest against KingbaseES sqlserver mode. */
@SpringBootTest(classes = ReactiveTestApplication.class)
@ContextConfiguration(initializers = KingbaseNativeTestSupport.Initializer.class)
@TestPropertySource(properties = "kingbase.test.mode=sqlserver")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class KingbaseSqlServerAuthenticationTests extends DefaultReactiveAuthenticationManagerTest {
}
