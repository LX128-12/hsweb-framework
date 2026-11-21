package org.hswebframework.web.crud.configuration.kingbaseES.xa;

import org.hswebframework.web.crud.configuration.kingbaseES.xa.KingbaseJdbcXaResources;
import org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture.FrameworkXaApplication;
import org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture.FrameworkXaApplication.*;
import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import com.atomikos.jdbc.AtomikosDataSourceBean;
import com.atomikos.icatch.jta.UserTransactionManager;
import jakarta.transaction.Status;
import org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture.FrameworkXaUser;
import org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture.FrameworkXaAuthorization;
import org.hswebframework.web.crud.sql.DefaultR2dbcExecutor;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.transaction.UnexpectedRollbackException;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.UUID;
import java.time.Duration;
import java.sql.SQLException;
import static org.junit.Assert.*;
import static org.hswebframework.ezorm.rdb.executor.SqlRequests.of;

@RunWith(SpringRunner.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(classes = FrameworkXaApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
        "spring.r2dbc.pool.enabled=false",
        "spring.r2dbc.url=${kingbase.mysql.r2dbc.url:r2dbc:kingbase://127.0.0.1:54321/test?mode=mysql}",
        "spring.r2dbc.username=system", "spring.r2dbc.password=1234",
        "easyorm.dialect=kingbase-mysql", "easyorm.default-schema=public", "easyorm.auto-ddl=false",
        "easyorm.xa.enabled=true", "easyorm.xa.default-datasource=users",
        "easyorm.xa.transaction-manager-id=hsweb-framework-xa-it", "easyorm.xa.log-directory=target/framework-xa-it",
        "easyorm.xa.datasources.users.url=${kingbase.xa.mysql.url:jdbc:kingbase8://127.0.0.1:54321/test}",
        "easyorm.xa.datasources.users.username=system", "easyorm.xa.datasources.users.password=1234",
        "easyorm.xa.datasources.users.dialect=kingbase-mysql",
        "easyorm.xa.datasources.authorizations.url=${kingbase.xa.oracle.url:jdbc:kingbase8://127.0.0.1:54322/test}",
        "easyorm.xa.datasources.authorizations.username=system", "easyorm.xa.datasources.authorizations.password=1234",
        "easyorm.xa.datasources.authorizations.dialect=kingbase-oracle",
        "easyorm.xa.datasources.authorizations.entities[0]=org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture.FrameworkXaAuthorization"
    })
public class KingbaseFrameworkJdbcXaIT {
    @Autowired private KingbaseJdbcXaResources resources;
    @Autowired private BusinessService business;
    @Autowired private UserService users;
    @Autowired private AuthorizationService authorizations;
    @Autowired private ReactiveUserService reactiveUsers;
    @Autowired private ApplicationContext context;
    private static final String EXISTING_AUTHORIZATION = "fw-xa-existing";

    @Before
    public void prepareTables() {
        resources.getExecutor("users").execute(of("CREATE TABLE IF NOT EXISTS public.\"fw_xa_user\" "
            + "(id varchar(64) PRIMARY KEY, username varchar(64))"));
        resources.getExecutor("authorizations").execute(of("CREATE TABLE IF NOT EXISTS public.\"fw_xa_authorization\" "
            + "(id varchar(64) PRIMARY KEY, user_id varchar(64))"));
        if (authorizations.findById(EXISTING_AUTHORIZATION).isEmpty()) {
            FrameworkXaAuthorization existing = new FrameworkXaAuthorization();
            existing.setId(EXISTING_AUTHORIZATION);
            existing.setUserId("existing-user");
            authorizations.insert(existing);
        }
    }

    @After
    public void connectionsAreReturnedWithoutDeletingDemoData() throws Exception {
        assertEquals(Status.STATUS_NO_TRANSACTION, context.getBean(UserTransactionManager.class).getStatus());
        for (String name : new String[]{"users", "authorizations"}) {
            AtomikosDataSourceBean pool = (AtomikosDataSourceBean) resources.getDataSource(name);
            assertEquals("事务结束后应归还连接：" + name, pool.poolTotalSize(), pool.poolAvailableSize());
        }
    }

    @Test
    public void annotatedFrameworkCrudCommitsBothDatabases() {
        String id = "fw-xa-" + UUID.randomUUID();
        business.create(id, id);
        assertEquals("framework_xa_user", users.findById(id).orElseThrow().getUsername());
        assertEquals(id, authorizations.findById(id).orElseThrow().getUserId());
        System.out.println("Framework XA 已提交并保留记录，用户和授权 ID：" + id);
    }

    @Test
    public void realPrimaryKeyConflictRollsBackEarlierFrameworkUserInsert() {
        String id = "fw-conflict-" + UUID.randomUUID();
        Throwable failure = assertThrows(Throwable.class, () -> business.create(id, EXISTING_AUTHORIZATION));
        SQLException databaseError = null;
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException) databaseError = (SQLException) cause;
        }
        assertNotNull("应由真实数据库主键冲突触发", databaseError);
        assertEquals("23505", databaseError.getSQLState());
        assertTrue(users.findById(id).isEmpty());
        assertExistingAuthorizationUnchanged();
    }

    @Test
    public void annotatedBusinessExceptionRollsBackBothFrameworkRepositories() {
        String id = "fw-business-" + UUID.randomUUID();
        IllegalStateException failure = assertThrows(IllegalStateException.class, () -> business.businessFailure(id, id));
        assertEquals("模拟业务异常", failure.getMessage());
        assertBothAbsent(id);
    }

    @Test
    public void annotatedTimeoutRollsBackBothFrameworkRepositories() {
        String id = "fw-timeout-" + UUID.randomUUID();
        assertThrows(UnexpectedRollbackException.class, () -> business.timeout(id, id));
        assertBothAbsent(id);
    }

    @Test
    public void jdbcXaAndReactiveTransactionManagersRemainIndependent() {
        assertTrue(AopUtils.isAopProxy(business));
        assertTrue(AopUtils.isAopProxy(users));
        assertEquals(DefaultR2dbcExecutor.class, AopUtils.getTargetClass(context.getBean("reactiveSqlExecutor")));
        assertTrue(context.getBean("connectionFactoryTransactionManager") instanceof R2dbcTransactionManager);
        assertTrue(context.getBean("transactionManager") == context.getBean("xaTransactionManager"));
    }

    @Test
    public void r2dbcCrudStillCommitsWithXaEnabled() {
        String id = "fw-reactive-" + UUID.randomUUID();
        FrameworkXaUser user = new FrameworkXaUser();
        user.setId(id);
        user.setUsername("reactive_commit");
        assertEquals(Integer.valueOf(1), reactiveUsers.insert(user).block(Duration.ofSeconds(10)));
        assertEquals("reactive_commit", reactiveUsers.findById(id).block(Duration.ofSeconds(10)).getUsername());
        assertEquals("reactive_commit", users.findById(id).orElseThrow().getUsername());
    }

    @Test
    public void r2dbcAnnotationStillRollsBackWithXaEnabled() {
        String id = "fw-reactive-rb-" + UUID.randomUUID();
        IllegalStateException failure = assertThrows(IllegalStateException.class,
            () -> business.reactiveFailure(id).block(Duration.ofSeconds(10)));
        assertEquals("响应式业务异常", failure.getMessage());
        assertTrue(reactiveUsers.findById(id).blockOptional(Duration.ofSeconds(10)).isEmpty());
        assertTrue(users.findById(id).isEmpty());
    }

    private void assertBothAbsent(String id) {
        assertTrue(users.findById(id).isEmpty());
        assertTrue(authorizations.findById(id).isEmpty());
        assertExistingAuthorizationUnchanged();
    }

    private void assertExistingAuthorizationUnchanged() {
        assertEquals("existing-user", authorizations.findById(EXISTING_AUTHORIZATION).orElseThrow().getUserId());
    }
}
