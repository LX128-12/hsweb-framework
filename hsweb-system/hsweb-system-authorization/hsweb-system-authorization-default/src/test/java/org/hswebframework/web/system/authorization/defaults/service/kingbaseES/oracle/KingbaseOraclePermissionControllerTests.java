package org.hswebframework.web.system.authorization.defaults.service.kingbaseES.oracle;

import org.hswebframework.web.system.authorization.defaults.service.reactive.WebFluxPermissionControllerTest;
import org.hswebframework.web.crud.configuration.kingbaseES.support.KingbaseNativeTestSupport;
import org.hswebframework.web.crud.configuration.EntityFactoryConfiguration;
import org.hswebframework.web.system.authorization.defaults.service.reactive.ReactiveTestApplication;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

/** Runs the unchanged official WebFluxPermissionControllerTest against KingbaseES oracle mode. */
@ContextConfiguration(classes = {ReactiveTestApplication.class, EntityFactoryConfiguration.class},
    initializers = KingbaseNativeTestSupport.Initializer.class)
@TestPropertySource(properties = "kingbase.test.mode=oracle")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class KingbaseOraclePermissionControllerTests extends WebFluxPermissionControllerTest {
}
