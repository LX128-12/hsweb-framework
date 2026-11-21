package org.hswebframework.web.crud.configuration.kingbaseES.xa;

import com.atomikos.icatch.jta.UserTransactionImp;
import com.atomikos.icatch.jta.UserTransactionManager;
import org.hswebframework.ezorm.rdb.executor.SyncSqlExecutor;
import org.hswebframework.web.crud.configuration.EasyormConfiguration;
import org.hswebframework.web.crud.configuration.JdbcSqlExecutorConfiguration;
import org.hswebframework.web.crud.configuration.R2dbcSqlExecutorConfiguration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.jta.JtaTransactionManager;
import org.springframework.util.Assert;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@AutoConfiguration(before = {JdbcSqlExecutorConfiguration.class, R2dbcSqlExecutorConfiguration.class, EasyormConfiguration.class},
    afterName = "org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration")
@ConditionalOnProperty(prefix = "easyorm.xa", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(KingbaseJdbcXaProperties.class)
@EnableTransactionManagement(proxyTargetClass = true)
public class KingbaseJdbcXaAutoConfiguration {

    @Bean(initMethod = "init", destroyMethod = "close")
    public UserTransactionManager kingbaseXaCoordinator(KingbaseJdbcXaProperties properties) throws IOException {
        Assert.hasText(properties.getTransactionManagerId(), "easyorm.xa.transaction-manager-id is required");
        Assert.hasText(properties.getLogDirectory(), "easyorm.xa.log-directory is required");
        Path logs = Path.of(properties.getLogDirectory()).toAbsolutePath();
        Files.createDirectories(logs);
        System.setProperty("com.atomikos.icatch.tm_unique_name", properties.getTransactionManagerId());
        System.setProperty("com.atomikos.icatch.log_base_dir", logs.toString());
        return new UserTransactionManager();
    }

    @Bean(name = {"transactionManager", "xaTransactionManager"})
    public JtaTransactionManager kingbaseXaTransactionManager(UserTransactionManager kingbaseXaCoordinator) {
        return new JtaTransactionManager(new UserTransactionImp(), kingbaseXaCoordinator);
    }

    @Bean(destroyMethod = "close")
    public KingbaseJdbcXaResources kingbaseJdbcXaResources(KingbaseJdbcXaProperties properties,
                                                          UserTransactionManager kingbaseXaCoordinator,
                                                          ApplicationContext context) {
        return new KingbaseJdbcXaResources(properties, context);
    }

    @Bean
    @ConditionalOnMissingBean(type = "io.r2dbc.spi.ConnectionFactory")
    public SyncSqlExecutor syncSqlExecutor(KingbaseJdbcXaResources resources) {
        return resources.defaultExecutor();
    }

    @Bean
    public static KingbaseJdbcXaRepositoryConfigurer kingbaseJdbcXaRepositoryConfigurer(
        ObjectProvider<KingbaseJdbcXaResources> resources) {
        return new KingbaseJdbcXaRepositoryConfigurer(resources);
    }
}
