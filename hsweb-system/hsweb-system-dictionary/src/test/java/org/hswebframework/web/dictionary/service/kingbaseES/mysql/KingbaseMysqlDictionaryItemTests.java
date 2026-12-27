package org.hswebframework.web.dictionary.service.kingbaseES.mysql;

import org.hswebframework.web.dictionary.service.DefaultDictionaryItemServiceTest;
import org.hswebframework.web.crud.configuration.kingbaseES.support.KingbaseNativeTestSupport;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

/** Runs the unchanged official DefaultDictionaryItemServiceTest against KingbaseES mysql mode. */
@ContextConfiguration(initializers = KingbaseNativeTestSupport.Initializer.class)
@TestPropertySource(properties = "kingbase.test.mode=mysql")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class KingbaseMysqlDictionaryItemTests extends DefaultDictionaryItemServiceTest {
}
