package org.hswebframework.web.crud.configuration.kingbaseES.xa;

import org.junit.Test;
import org.hswebframework.ezorm.rdb.executor.SyncSqlExecutor;
import org.hswebframework.ezorm.rdb.executor.reactive.ReactiveSyncSqlExecutor;
import org.hswebframework.web.crud.sql.DefaultJdbcExecutor;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.transaction.jta.JtaTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.hswebframework.ezorm.rdb.executor.SqlRequests;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

public class KingbaseJdbcXaConfigurationIT {

    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
    static class Application {
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration(exclude = R2dbcAutoConfiguration.class)
    static class JdbcApplication {
        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource("jdbc:h2:mem:xa_disabled_jdbc;DB_CLOSE_DELAY=-1", "sa", "");
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ExistingJdbcSource {
        @Bean
        DataSource ordinaryDataSource() {
            return new DriverManagerDataSource("jdbc:h2:mem:xa_coexist_jdbc;DB_CLOSE_DELAY=-1", "sa", "");
        }
    }

    @Test
    public void absentXaConfigurationKeepsOriginalR2dbcAndSyncAdapter() {
        new ApplicationContextRunner().withUserConfiguration(Application.class)
            .withPropertyValues("spring.r2dbc.url=r2dbc:h2:mem:///xa_disabled_reactive", "easyorm.auto-ddl=false")
            .run(context -> {
                assertThat(context).hasNotFailed().doesNotHaveBean("xaTransactionManager")
                    .doesNotHaveBean("kingbaseJdbcXaResources");
                assertThat(context.getBean(SyncSqlExecutor.class)).isInstanceOf(ReactiveSyncSqlExecutor.class);
                assertThat(context.getBean("connectionFactoryTransactionManager")).isInstanceOf(R2dbcTransactionManager.class);
            });
    }

    @Test
    public void disabledXaKeepsOriginalJdbcExecutorAndLocalTransactions() {
        new ApplicationContextRunner().withUserConfiguration(JdbcApplication.class)
            .withPropertyValues("easyorm.xa.enabled=false", "easyorm.auto-ddl=false")
            .run(context -> {
                assertThat(context).hasNotFailed().doesNotHaveBean("xaTransactionManager");
                assertThat(context.getBean("transactionManager")).isInstanceOf(DataSourceTransactionManager.class);
                assertThat(context.getBean(SyncSqlExecutor.class)).isInstanceOf(DefaultJdbcExecutor.class);
                SyncSqlExecutor executor = context.getBean(SyncSqlExecutor.class);
                executor.execute(SqlRequests.of("CREATE TABLE IF NOT EXISTS legacy_xa_probe (id int PRIMARY KEY)"));
                TransactionTemplate transaction = new TransactionTemplate(
                    context.getBean("transactionManager", PlatformTransactionManager.class));
                org.junit.Assert.assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
                    executor.update("INSERT INTO legacy_xa_probe (id) VALUES (?)", 1);
                    throw new IllegalStateException("rollback native local transaction");
                }));
                assertThat(((Number) executor.select("SELECT count(*) AS total FROM legacy_xa_probe")
                    .get(0).values().iterator().next()).intValue()).isZero();
            });
    }

    @Test
    public void disabledXaDoesNotRequireOptionalXaDrivers() {
        new ApplicationContextRunner().withUserConfiguration(Application.class)
            .withClassLoader(new FilteredClassLoader("com.atomikos", "com.kingbase8"))
            .withPropertyValues("spring.r2dbc.url=r2dbc:h2:mem:///xa_without_drivers", "easyorm.auto-ddl=false")
            .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean("xaTransactionManager"));
    }

    @Test
    public void enabledConfigurationProvidesNamedGlobalTransactionManager() {
        new ApplicationContextRunner().withUserConfiguration(Application.class, ExistingJdbcSource.class)
            .withPropertyValues(
                "spring.r2dbc.url=r2dbc:h2:mem:///xa_configuration_test",
                "easyorm.auto-ddl=false",
                "easyorm.xa.enabled=true",
                "easyorm.xa.transaction-manager-id=hsweb-xa-configuration-test",
                "easyorm.xa.log-directory=target/xa-configuration-test",
                "easyorm.xa.default-datasource=users",
                "easyorm.xa.datasources.users.url=jdbc:kingbase8://127.0.0.1:54321/test",
                "easyorm.xa.datasources.users.username=system",
                "easyorm.xa.datasources.users.password=1234",
                "easyorm.xa.datasources.users.dialect=kingbase-mysql",
                "easyorm.xa.datasources.users.schema=public")
            .run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context).hasBean("xaTransactionManager");
                assertThat(context.getBean("transactionManager")).isInstanceOf(JtaTransactionManager.class);
                assertThat(context.getBean("transactionManager")).isSameAs(context.getBean("xaTransactionManager"));
                assertThat(context.getBean("connectionFactoryTransactionManager")).isInstanceOf(R2dbcTransactionManager.class);
            });
    }

    @Test
    public void jdbcOnlyXaNeedsNoReactiveConfiguration() {
        xaRunner().withPropertyValues("easyorm.dialect=kingbase-mysql", "easyorm.default-schema=public")
            .run(context -> {
                assertThat(context).hasNotFailed().hasBean("xaTransactionManager")
                    .doesNotHaveBean("connectionFactory").doesNotHaveBean("reactiveSqlExecutor");
                assertThat(context.getBean(SyncSqlExecutor.class)).isInstanceOf(
                    org.hswebframework.ezorm.rdb.xa.KingbaseXaJdbcExecutor.class);
            });
    }

    @Test
    public void invalidXaDefaultResourceFailsClearly() {
        xaRunner().withPropertyValues("easyorm.xa.default-datasource=missing")
            .run(context -> assertThat(context).hasFailed()
                .getFailure().hasRootCauseMessage("easyorm.xa.default-datasource must name a configured XA resource"));
    }

    private ApplicationContextRunner xaRunner() {
        return new ApplicationContextRunner().withUserConfiguration(Application.class)
            .withPropertyValues("easyorm.auto-ddl=false", "easyorm.xa.enabled=true",
                "easyorm.xa.transaction-manager-id=hsweb-xa-jdbc-only-test",
                "easyorm.xa.log-directory=target/xa-jdbc-only-test",
                "easyorm.xa.default-datasource=users",
                "easyorm.xa.datasources.users.url=jdbc:kingbase8://127.0.0.1:54321/test",
                "easyorm.xa.datasources.users.username=system", "easyorm.xa.datasources.users.password=1234",
                "easyorm.xa.datasources.users.dialect=kingbase-mysql", "easyorm.xa.datasources.users.schema=public");
    }
}
