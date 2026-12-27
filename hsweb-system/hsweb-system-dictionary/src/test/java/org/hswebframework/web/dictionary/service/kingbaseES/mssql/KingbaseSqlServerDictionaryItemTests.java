package org.hswebframework.web.dictionary.service.kingbaseES.mssql;

import org.hswebframework.web.dictionary.service.DefaultDictionaryItemServiceTest;
import org.hswebframework.web.crud.configuration.kingbaseES.support.KingbaseNativeTestSupport;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

/** Runs the unchanged official DefaultDictionaryItemServiceTest against KingbaseES sqlserver mode. */
@ContextConfiguration(initializers = KingbaseNativeTestSupport.Initializer.class)
@TestPropertySource(properties = "kingbase.test.mode=sqlserver")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class KingbaseSqlServerDictionaryItemTests extends DefaultDictionaryItemServiceTest {
}
