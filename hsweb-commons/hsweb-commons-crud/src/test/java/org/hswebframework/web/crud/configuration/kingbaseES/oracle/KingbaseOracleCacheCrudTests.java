package org.hswebframework.web.crud.configuration.kingbaseES.oracle;

import org.hswebframework.web.crud.service.GenericReactiveCacheSupportCrudServiceTest;
import org.hswebframework.web.crud.configuration.kingbaseES.support.KingbaseNativeTestSupport;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

/** Runs the unchanged official GenericReactiveCacheSupportCrudServiceTest against KingbaseES oracle mode. */
@ContextConfiguration(initializers = KingbaseNativeTestSupport.Initializer.class)
@TestPropertySource(properties = "kingbase.test.mode=oracle")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class KingbaseOracleCacheCrudTests extends GenericReactiveCacheSupportCrudServiceTest {
}
