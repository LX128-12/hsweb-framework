package org.hswebframework.web.crud.configuration.kingbaseES;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.hswebframework.ezorm.rdb.operator.DatabaseOperator;
import org.hswebframework.web.crud.configuration.EasyormProperties;
import org.hswebframework.web.crud.configuration.kingbaseES.fixture.KingbaseFrameworkEntity;
import org.hswebframework.web.crud.configuration.kingbaseES.fixture.KingbaseFrameworkService;
import org.junit.AfterClass;
import org.junit.Assert;
import org.junit.Assume;
import org.junit.Before;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Starts real Boot applications in an owned schema; disabled unless explicitly enabled. */
public abstract class KingbaseFrameworkTestSupport {
    protected static final Duration TIMEOUT = Duration.ofSeconds(30);
    protected static ConfigurableApplicationContext context;
    private static ConnectionFactory adminFactory;
    protected static String schemaName;
    private static String quotedSchema;
    private static Map<String, Object> applicationProperties;
    protected KingbaseFrameworkService service;

    protected abstract String mode();
    protected abstract String defaultUrl();

    @Before
    public void startAndReset() {
        Assume.assumeTrue("Enable Kingbase framework integration tests explicitly",
            Boolean.getBoolean("kingbase." + mode() + ".r2dbc.integration"));
        if (context == null) {
            String password = configuration("password", null);
            Assert.assertNotNull("Provide the Kingbase R2DBC password when enabling integration tests", password);
            String url = configuration("url", defaultUrl());
            String username = configuration("username", "system");
            adminFactory = ConnectionFactories.get(ConnectionFactoryOptions.parse(url).mutate()
                .option(ConnectionFactoryOptions.USER, username)
                .option(ConnectionFactoryOptions.PASSWORD, password).build());
            schemaName = "fw_suite_" + mode().substring(0, 2) + "_"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            EasyormProperties properties = new EasyormProperties();
            properties.setDialect("kingbase-" + mode());
            quotedSchema = properties.createDialect().quote(schemaName, false);
            executeAdmin("create schema " + quotedSchema);
            applicationProperties = new LinkedHashMap<>();
            applicationProperties.put("spring.r2dbc.url", url);
            applicationProperties.put("spring.r2dbc.username", username);
            applicationProperties.put("spring.r2dbc.password", password);
            applicationProperties.put("spring.r2dbc.pool.enabled", "false");
            applicationProperties.put("easyorm.dialect", "kingbase-" + mode());
            applicationProperties.put("easyorm.default-schema", schemaName);
            applicationProperties.put("easyorm.auto-ddl", "true");
            applicationProperties.put("easyorm.allow-alter", "true");
            applicationProperties.put("server.port", "0");
            applicationProperties.put("server.address", "127.0.0.1");
            context = startApplication(false);
        }
        service = context.getBean(KingbaseFrameworkService.class);
        context.getBean(DatabaseOperator.class).dml().createReactiveRepository("fw_kb_audit")
            .createDelete().notNull("id").execute().block(TIMEOUT);
        service.createDelete().notNull("id").execute().block(TIMEOUT);
    }

    protected static ConfigurableApplicationContext startApplication(boolean evolved) {
        Map<String, Object> properties = new LinkedHashMap<>(applicationProperties);
        properties.put("kingbase.test.evolved", evolved);
        // Map property source overrides test resources/application.yml without exposing credentials in arguments.
        return new SpringApplicationBuilder(KingbaseFrameworkTestConfiguration.class)
            .web(WebApplicationType.REACTIVE)
            .initializers(application -> application.getEnvironment().getPropertySources().addFirst(
                new org.springframework.core.env.MapPropertySource("kingbase-test", properties)))
            .run();
    }

    @AfterClass
    public static void stopAndCleanup() {
        try {
            if (context != null) {
                context.close();
            }
        } finally {
            context = null;
            if (adminFactory != null && quotedSchema != null) {
                executeAdmin("drop schema " + quotedSchema + " cascade");
                System.out.println("[测试清理] 已删除临时 Schema=" + schemaName);
            }
            adminFactory = null;
            quotedSchema = null;
        }
    }

    private static void executeAdmin(String sql) {
        Mono.usingWhen(Mono.from(adminFactory.create()),
            connection -> Flux.from(connection.createStatement(sql).execute())
                .concatMap(result -> result.getRowsUpdated()).then(),
            connection -> Mono.from(connection.close())).block(TIMEOUT);
    }

    private String configuration(String name, String fallback) {
        String key = "kingbase." + mode() + ".r2dbc." + name;
        String configured = System.getProperty(key);
        if (configured == null || configured.trim().isEmpty()) {
            configured = System.getenv(key.toUpperCase(Locale.ROOT).replace('.', '_'));
        }
        return configured == null || configured.trim().isEmpty() ? fallback : configured;
    }

    protected KingbaseFrameworkEntity entity(String name, String code) {
        KingbaseFrameworkEntity entity = new KingbaseFrameworkEntity();
        entity.setName(name);
        entity.setCode(code);
        return entity;
    }
}
