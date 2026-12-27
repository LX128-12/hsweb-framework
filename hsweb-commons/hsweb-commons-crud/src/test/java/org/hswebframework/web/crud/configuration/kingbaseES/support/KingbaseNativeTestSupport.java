package org.hswebframework.web.crud.configuration.kingbaseES.support;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.support.DefaultSingletonBeanRegistry;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.core.env.MapPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Shared connection and isolation setup; all test methods remain in the official test classes. */
public final class KingbaseNativeTestSupport {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String PASSWORD = "Kingbase_Test_2026";
    private static final Map<String, GenericContainer<?>> CONTAINERS = new ConcurrentHashMap<>();
    private static final Map<String, String> IMAGES = Map.of(
        "mysql", "lxq1102/kingbase-mysql:v009r003c018b0003-zh-cn",
        "oracle", "lxq1102/kingbase-oracle:v009r002c016b0006-zh-cn",
        "sqlserver", "lxq1102/kingbase-sqlserver:v009r004c019b0004-zh-cn");

    private KingbaseNativeTestSupport() {
    }

    private static GenericContainer<?> container(String mode) {
        return CONTAINERS.computeIfAbsent(mode, selected -> {
            String image = IMAGES.get(selected);
            if (image == null) {
                throw new IllegalArgumentException("Unsupported Kingbase test mode: " + selected);
            }
            GenericContainer<?> database = new GenericContainer<>(DockerImageName.parse(image))
                .withEnv("TZ", "Asia/Shanghai")
                .withEnv("DB_MODE", selected)
                .withEnv("DB_USER", "system")
                .withEnv("DB_PASSWORD", PASSWORD)
                .withEnv("NEED_START", "yes")
                .withEnv("ENCODING", "UTF-8")
                .withExposedPorts(54321)
                .withSharedMemorySize(256 * 1024 * 1024L)
                .waitingFor(Wait.forSuccessfulCommand(
                    "KINGBASE_PASSWORD=" + PASSWORD + " /home/kingbase/install/kingbase/bin/ksql"
                        + " -h 127.0.0.1 -p 54321 -U system -d test -w -t -A"
                        + " -c 'show database_mode' | grep -Fx '" + selected + "'"))
                .withStartupTimeout(Duration.ofMinutes(3));
            database.start();
            return database;
        });
    }

    /** Give every inherited test a fresh schema, including its connections and metadata. */
    public static final class Initializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

        @Override
        public void initialize(ConfigurableApplicationContext context) {
            Environment environment = context.getEnvironment();
            String mode = environment.getRequiredProperty("kingbase.test.mode");
            GenericContainer<?> database = container(mode);
            String url = "r2dbc:kingbase://" + database.getHost() + ":"
                + database.getMappedPort(54321) + "/test?mode=" + mode;
            String username = "system";
            String password = PASSWORD;

            ConnectionFactory admin = ConnectionFactories.get(ConnectionFactoryOptions.parse(url)
                .mutate()
                .option(ConnectionFactoryOptions.USER, username)
                .option(ConnectionFactoryOptions.PASSWORD, password)
                .build());
            String actualMode = Mono.usingWhen(Mono.from(admin.create()), connection ->
                    Flux.from(connection.createStatement("show database_mode").execute())
                        .concatMap(result -> result.map((row, metadata) -> row.get(0, String.class)))
                        .single(), connection -> Mono.from(connection.close()))
                .block(TIMEOUT);
            if (!mode.equalsIgnoreCase(actualMode)) {
                throw new IllegalStateException("Expected Kingbase mode " + mode + ", got " + actualMode);
            }

            String schema = "fw_native_" + mode.substring(0, 2) + "_"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            String quotedSchema = '"' + schema + '"';
            execute(admin, "create schema " + quotedSchema);
            ((DefaultSingletonBeanRegistry) context.getBeanFactory())
                .registerDisposableBean("kingbaseNativeSchemaCleanup", () -> {
                    execute(admin, "drop schema if exists " + quotedSchema + " cascade");
                    System.out.println("[Kingbase official test cleanup] " + schema);
                });

            String scopedUrl = url + (url.contains("?") ? "&" : "?") + "schema=" + schema;
            ConnectionFactory scoped = ConnectionFactories.get(ConnectionFactoryOptions.parse(scopedUrl)
                .mutate()
                .option(ConnectionFactoryOptions.USER, username)
                .option(ConnectionFactoryOptions.PASSWORD, password)
                .build());
            try {
                String currentSchema = Mono.usingWhen(Mono.from(scoped.create()), connection ->
                        Flux.from(connection.createStatement("select current_schema()").execute())
                            .concatMap(result -> result.map((row, metadata) -> row.get(0, String.class)))
                            .single(), connection -> Mono.from(connection.close()))
                    .block(TIMEOUT);
                if (!schema.equals(currentSchema)) {
                    throw new IllegalStateException("Expected test schema " + schema + ", got " + currentSchema);
                }
            } catch (RuntimeException error) {
                execute(admin, "drop schema if exists " + quotedSchema + " cascade");
                throw error;
            }

            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("spring.r2dbc.url", scopedUrl);
            properties.put("spring.r2dbc.username", username);
            properties.put("spring.r2dbc.password", password);
            properties.put("spring.r2dbc.properties.schema", schema);
            properties.put("spring.r2dbc.pool.enabled", false);
            properties.put("easyorm.dialect", "kingbase-" + mode);
            properties.put("easyorm.default-schema", schema);
            properties.put("easyorm.auto-ddl", true);
            properties.put("easyorm.allow-alter", true);
            properties.put("hsweb.cache.type", "guava");
            properties.put("server.port", 0);
            properties.put("server.address", "127.0.0.1");
            context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("kingbase-official-test", properties));
        }
    }

    private static void execute(ConnectionFactory factory, String sql) {
        Mono.usingWhen(Mono.from(factory.create()), connection ->
                Flux.from(connection.createStatement(sql).execute())
                    .concatMap(result -> result.getRowsUpdated()).then(),
                connection -> Mono.from(connection.close()))
            .block(TIMEOUT);
    }
}
