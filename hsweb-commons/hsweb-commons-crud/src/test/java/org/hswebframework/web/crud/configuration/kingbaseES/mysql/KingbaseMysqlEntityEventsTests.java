package org.hswebframework.web.crud.configuration.kingbaseES.mysql;

import org.hswebframework.web.crud.events.EntityEventListenerTest;
import org.hswebframework.web.crud.configuration.kingbaseES.support.KingbaseNativeTestSupport;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

/** Runs the unchanged official EntityEventListenerTest against KingbaseES mysql mode. */
@ContextConfiguration(initializers = KingbaseNativeTestSupport.Initializer.class)
@TestPropertySource(properties = "kingbase.test.mode=mysql")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class KingbaseMysqlEntityEventsTests extends EntityEventListenerTest {
}
