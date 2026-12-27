package org.hswebframework.web.dictionary.service.kingbaseES.oracle;

import org.hswebframework.web.dictionary.service.DefaultDictionaryItemServiceTest;
import org.hswebframework.web.crud.configuration.kingbaseES.support.KingbaseNativeTestSupport;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

/** Runs the unchanged official DefaultDictionaryItemServiceTest against KingbaseES oracle mode. */
@ContextConfiguration(initializers = KingbaseNativeTestSupport.Initializer.class)
@TestPropertySource(properties = "kingbase.test.mode=oracle")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class KingbaseOracleDictionaryItemTests extends DefaultDictionaryItemServiceTest {
}
