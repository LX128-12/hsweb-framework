package org.hswebframework.web.system.authorization.defaults.service.kingbaseES;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.hswebframework.ezorm.rdb.mapping.ReactiveRepository;
import org.hswebframework.ezorm.rdb.operator.DatabaseOperator;
import org.hswebframework.web.authorization.Authentication;
import org.hswebframework.web.authorization.ReactiveAuthenticationManager;
import org.hswebframework.web.authorization.simple.DefaultAuthorizationAutoConfiguration;
import org.hswebframework.web.authorization.simple.PlainTextUsernamePasswordAuthenticationRequest;
import org.hswebframework.web.cache.ReactiveCacheManager;
import org.hswebframework.web.crud.configuration.EasyormProperties;
import org.hswebframework.web.crud.configuration.JdbcSqlExecutorConfiguration;
import org.hswebframework.web.system.authorization.api.entity.*;
import org.hswebframework.web.system.authorization.api.service.reactive.ReactiveUserService;
import org.hswebframework.web.system.authorization.defaults.service.*;
import org.junit.*;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.*;

/** Official user/authorization scenarios executed through real services and Kingbase R2DBC. */
public abstract class AbstractKingbaseAuthorizationIntegrationTests {
    protected static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static ConfigurableApplicationContext context;
    private static ConnectionFactory admin;
    private static String quotedSchema;
    private ReactiveUserService users;
    private ReactiveAuthenticationManager authentication;
    private DefaultPermissionService permissions;
    private DefaultDimensionService dimensions;
    private DefaultDimensionUserService bindings;
    private DefaultAuthorizationSettingService settings;

    protected abstract String mode();
    protected abstract String defaultUrl();

    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration(exclude = {DataSourceAutoConfiguration.class, JdbcSqlExecutorConfiguration.class})
    @ImportAutoConfiguration(DefaultAuthorizationAutoConfiguration.class)
    public static class AuthorizationTestConfiguration { }

    @Before
    public void startAndResetAuthorization() {
        Assume.assumeTrue("Enable Kingbase authorization integration explicitly",
            Boolean.getBoolean("kingbase." + mode() + ".r2dbc.integration"));
        if (context == null) {
            String password = configuration("password", null);
            Assert.assertNotNull("Provide the Kingbase R2DBC password", password);
            String url = configuration("url", defaultUrl());
            String username = configuration("username", "system");
            admin = ConnectionFactories.get(ConnectionFactoryOptions.parse(url).mutate()
                .option(ConnectionFactoryOptions.USER, username).option(ConnectionFactoryOptions.PASSWORD, password).build());
            String schema = "fw_auth_" + mode().substring(0, 2) + "_"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            EasyormProperties dialect = new EasyormProperties();
            dialect.setDialect("kingbase-" + mode());
            quotedSchema = dialect.createDialect().quote(schema, false);
            executeAdmin("create schema " + quotedSchema);
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("spring.r2dbc.url", url);
            properties.put("spring.r2dbc.username", username);
            properties.put("spring.r2dbc.password", password);
            properties.put("spring.r2dbc.pool.enabled", false);
            properties.put("easyorm.dialect", "kingbase-" + mode());
            properties.put("easyorm.default-schema", schema);
            properties.put("easyorm.auto-ddl", true);
            properties.put("hsweb.cache.type", "guava");
            properties.put("server.port", 0);
            properties.put("server.address", "127.0.0.1");
            context = new SpringApplicationBuilder(AuthorizationTestConfiguration.class).web(WebApplicationType.REACTIVE)
                .initializers(application -> application.getEnvironment().getPropertySources()
                    .addFirst(new MapPropertySource("kingbase-authorization-test", properties)))
                .run();
        }
        users = context.getBean(ReactiveUserService.class);
        authentication = context.getBean(ReactiveAuthenticationManager.class);
        permissions = context.getBean(DefaultPermissionService.class);
        dimensions = context.getBean(DefaultDimensionService.class);
        bindings = context.getBean(DefaultDimensionUserService.class);
        settings = context.getBean(DefaultAuthorizationSettingService.class);
        DatabaseOperator database = context.getBean(DatabaseOperator.class);
        for (String table : Arrays.asList("s_autz_setting_info", "s_dimension_user", "s_dimension",
            "s_dimension_type", "s_permission", "s_user")) {
            database.dml().createReactiveRepository(table).createDelete().notNull("id").execute().block(TIMEOUT);
        }
        context.getBean(ReactiveCacheManager.class).getCache("user-auth").clear().block(TIMEOUT);
        // Keep a stable permission/type fixture across methods, including the production one-second caches.
        PermissionEntity permission = new PermissionEntity();
        permission.setId("test");
        permission.setName("测试权限");
        permission.setStatus((byte) 1);
        permission.setActions(Collections.singletonList(ActionEntity.builder().action("add").describe("新增").build()));
        Assert.assertEquals(Integer.valueOf(1), permissions.insert(permission).block(TIMEOUT));
        DimensionTypeEntity role = new DimensionTypeEntity();
        role.setId("role");
        role.setName("role");
        repository(DimensionTypeEntity.class).save(role).block(TIMEOUT);
    }

    @AfterClass
    public static void stopAuthorizationApplication() {
        try {
            if (context != null) {
                context.close();
            }
        } finally {
            context = null;
            if (admin != null && quotedSchema != null) {
                executeAdmin("drop schema " + quotedSchema + " cascade");
                System.out.println("[用户权限测试清理] 已删除临时 Schema=" + quotedSchema);
            }
            admin = null;
            quotedSchema = null;
        }
    }

    private static void executeAdmin(String sql) {
        Mono.usingWhen(Mono.from(admin.create()), connection -> Flux.from(connection.createStatement(sql).execute())
            .concatMap(result -> result.getRowsUpdated()).then(), connection -> Mono.from(connection.close())).block(TIMEOUT);
    }

    private String configuration(String name, String fallback) {
        String key = "kingbase." + mode() + ".r2dbc." + name;
        String value = System.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            value = System.getenv(key.toUpperCase(Locale.ROOT).replace('.', '_'));
        }
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    @SuppressWarnings("unchecked")
    private <E> ReactiveRepository<E, String> repository(Class<E> entityType) {
        return (ReactiveRepository<E, String>) context.getBean(entityType.getSimpleName() + "ReactiveRepository");
    }

    private UserEntity user(String username) {
        UserEntity user = users.newUserInstance().block(TIMEOUT);
        Assert.assertNotNull(user);
        user.setName("test");
        user.setUsername(username);
        user.setPassword("admin");
        return user;
    }

    private void passed(String scene, String actual) {
        System.out.println("[用户与权限 验证通过] 模式=" + mode() + "，场景=" + scene + "，实际=" + actual);
    }

    @Test
    public void shouldCreateUpdateEnableChangePasswordAndDeleteUser() {
        UserEntity user = user("admin");
        Assert.assertEquals(Boolean.TRUE, users.saveUser(Mono.just(user)).block(TIMEOUT));
        Assert.assertNotNull(user.getId());
        UserEntity loaded = users.findById(user.getId()).block(TIMEOUT);
        Assert.assertNotNull(loaded);
        Assert.assertNotEquals("admin", loaded.getPassword());
        Assert.assertNotNull(loaded.getSalt());
        user.setName("updated");
        user.setUsername("admin2");
        user.setPassword("admin2");
        Assert.assertEquals(Boolean.TRUE, users.saveUser(Mono.just(user)).block(TIMEOUT));
        loaded = users.findById(user.getId()).block(TIMEOUT);
        Assert.assertEquals("updated", loaded.getName());
        Assert.assertEquals("admin", loaded.getUsername());
        Assert.assertEquals(Integer.valueOf(1), users.changeState(Mono.just(user.getId()), (byte) 1).block(TIMEOUT));
        Assert.assertEquals(Byte.valueOf((byte) 1), users.findById(user.getId()).block(TIMEOUT).getStatus());
        Assert.assertEquals(Boolean.TRUE, users.changePassword(user.getId(), "admin2", "admin").block(TIMEOUT));
        Assert.assertNotNull(users.findByUsernameAndPassword("admin", "admin").block(TIMEOUT));
        Assert.assertNull(users.findByUsernameAndPassword("admin", "admin2").block(TIMEOUT));
        Assert.assertEquals(Boolean.TRUE, users.deleteUser(user.getId()).block(TIMEOUT));
        Assert.assertNull(users.findById(user.getId()).block(TIMEOUT));
        passed("官方 testCrud：用户完整操作", "姓名更新、用户名不可改、密码加密/修改、启用及删除正确");
    }

    @Test
    public void shouldLoadUserPermissionsAndDeleteSettingsWithUser() {
        UserEntity user = user("permission-user");
        Assert.assertEquals(Boolean.TRUE, users.saveUser(Mono.just(user)).block(TIMEOUT));
        PermissionEntity permission = permissions.findById("test").block(TIMEOUT);
        Assert.assertNotNull(permission);
        Assert.assertEquals(1, permission.getActions().size());
        Assert.assertEquals("add", permission.getActions().get(0).getAction());
        AuthorizationSettingEntity setting = repository(AuthorizationSettingEntity.class).newInstance().block(TIMEOUT);
        Assert.assertNotNull(setting);
        setting.setPermission("test");
        setting.setActions(Collections.singleton("add"));
        setting.setDimensionType("user");
        setting.setDimensionTypeName("测试用户");
        setting.setDimensionTarget(user.getId());
        setting.setDimensionTargetName(user.getName());
        setting.setState((byte) 1);
        Assert.assertEquals(Integer.valueOf(1), repository(AuthorizationSettingEntity.class).insert(setting).block(TIMEOUT));
        AuthorizationSettingEntity loaded = repository(AuthorizationSettingEntity.class).findById(setting.getId()).block(TIMEOUT);
        Assert.assertNotNull(loaded);
        Assert.assertEquals(Collections.singleton("add"), loaded.getActions());
        Authentication actual = authentication.authenticate(Mono.just(
            new PlainTextUsernamePasswordAuthenticationRequest(user.getUsername(), "admin"))).block(TIMEOUT);
        Assert.assertNotNull(actual);
        Assert.assertEquals(user.getId(), actual.getUser().getId());
        Assert.assertEquals("test", actual.getUser().getName());
        Assert.assertTrue(actual.hasPermission("test", "add"));
        Assert.assertFalse(actual.hasPermission("test", "delete"));
        StepVerifier.create(authentication.authenticate(Mono.just(
            new PlainTextUsernamePasswordAuthenticationRequest(user.getUsername(), "incorrect"))))
            .verifyComplete();
        Assert.assertEquals(Boolean.TRUE, users.deleteUser(user.getId()).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(0), settings.createQuery().where("dimensionType", "user")
            .and("dimensionTarget", user.getId()).count().block(TIMEOUT));
        Assert.assertNull(authentication.getByUserId(user.getId()).block(TIMEOUT));
        passed("官方 AuthenticationManager.test：认证和权限关联", "权限动作 JSON 回读正确，已授权 add 可用，未授权操作不可用；错误密码返回空，删除用户清理授权");
    }

    @Test
    public void shouldRejectParallelSavesOfSameUsername() {
        UserEntity first = user("parallel");
        UserEntity second = user("parallel");
        // Materialize both results so an error does not cancel the other transaction before verification.
        List<Signal<Boolean>> results = Mono.zip(
            users.saveUser(Mono.just(first)).subscribeOn(Schedulers.boundedElastic()).materialize(),
            users.saveUser(Mono.just(second)).subscribeOn(Schedulers.boundedElastic()).materialize())
            .map(tuple -> Arrays.asList(tuple.getT1(), tuple.getT2())).block(TIMEOUT);
        Assert.assertNotNull(results);
        Assert.assertEquals(1L, results.stream().filter(Signal::isOnNext).count());
        Assert.assertEquals(1L, results.stream().filter(Signal::isOnError).count());
        Signal<Boolean> success = results.stream().filter(Signal::isOnNext).findFirst().orElseThrow(AssertionError::new);
        Assert.assertEquals(Boolean.TRUE, success.get());
        Throwable failure = results.stream().filter(Signal::isOnError).findFirst().orElseThrow(AssertionError::new).getThrowable();
        Assert.assertTrue("Actual error: " + failure, failure instanceof org.hswebframework.web.exception.ValidationException);
        Assert.assertEquals("error.user_already_exists", failure.getMessage());
        Assert.assertEquals(Integer.valueOf(1), repository(UserEntity.class).createQuery()
            .where("username", "parallel").count().block(TIMEOUT));
        Assert.assertNotNull(users.findByUsernameAndPassword("parallel", "admin").block(TIMEOUT));
        passed("官方 testParallel：同名用户并发保存", "一个事务成功，一个返回 ValidationException/error.user_already_exists；仅保留一个可正常登录的用户");
    }

    private UserEntity bindRole(String dimensionId) {
        UserEntity user = user("test_" + dimensionId);
        Assert.assertEquals(Boolean.TRUE, users.saveUser(Mono.just(user)).block(TIMEOUT));
        DimensionEntity dimension = new DimensionEntity();
        dimension.setId(dimensionId);
        dimension.setTypeId("role");
        dimension.setName(dimensionId);
        Assert.assertEquals(1, dimensions.save(dimension).block(TIMEOUT).getTotal());
        DimensionUserEntity bind = new DimensionUserEntity();
        bind.setDimensionId(dimensionId);
        bind.setDimensionTypeId("role");
        bind.setDimensionName(dimensionId);
        bind.setUserId(user.getId());
        bind.setUserName(user.getName());
        Assert.assertEquals(1, bindings.save(bind).block(TIMEOUT).getTotal());
        AuthorizationSettingEntity setting = new AuthorizationSettingEntity();
        setting.setDimensionType("role");
        setting.setDimensionTarget(dimensionId);
        setting.setPermission("test");
        setting.setActions(Collections.singleton("add"));
        Assert.assertEquals(Integer.valueOf(1), settings.insert(setting).block(TIMEOUT));
        Authentication actual = authentication.getByUserId(user.getId()).block(TIMEOUT);
        Assert.assertNotNull(actual);
        Assert.assertTrue(actual.hasDimension("role", dimensionId));
        Assert.assertTrue(actual.hasPermission("test", "add"));
        Assert.assertEquals(Integer.valueOf(1), bindings.createQuery().where("userId", user.getId()).count().block(TIMEOUT));
        return user;
    }

    private int roleSettingCount(String dimensionId) {
        return settings.createQuery().where("dimensionType", "role").and("dimensionTarget", dimensionId)
            .count().block(TIMEOUT);
    }

    @Test
    public void shouldRemoveRoleBindingAndKeepDimensionSettings() {
        String dimensionId = "testDeleteBind";
        UserEntity user = bindRole(dimensionId);
        Assert.assertEquals(Integer.valueOf(1), bindings.createDelete().where("userId", user.getId()).execute().block(TIMEOUT));
        Authentication actual = authentication.getByUserId(user.getId()).block(TIMEOUT);
        Assert.assertNotNull(actual);
        Assert.assertFalse(actual.hasDimension("role", dimensionId));
        Assert.assertFalse(actual.hasPermission("test", "add"));
        Assert.assertEquals(1, roleSettingCount(dimensionId));
        Assert.assertNotNull(dimensions.findById(dimensionId).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(0), bindings.createQuery().where("userId", user.getId()).count().block(TIMEOUT));
        passed("官方 testDeleteBind：删除用户维度绑定", "预热的授权缓存已刷新，角色和对应权限消失，维度及其授权设置保留");
    }

    @Test
    public void shouldDeleteDimensionWithBindingsAndSettings() {
        String dimensionId = "testDeleteDimension";
        UserEntity user = bindRole(dimensionId);
        Assert.assertEquals(Integer.valueOf(1), dimensions.deleteById(dimensionId).block(TIMEOUT));
        Assert.assertNull(dimensions.findById(dimensionId).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(0), bindings.createQuery().where("dimensionId", dimensionId).count().block(TIMEOUT));
        Assert.assertEquals(0, roleSettingCount(dimensionId));
        Authentication actual = authentication.getByUserId(user.getId()).block(TIMEOUT);
        Assert.assertNotNull(actual);
        Assert.assertFalse(actual.hasDimension("role", dimensionId));
        Assert.assertFalse(actual.hasPermission("test", "add"));
        Assert.assertNotNull(users.findById(user.getId()).block(TIMEOUT));
        passed("官方 testDeleteDimension：删除维度", "维度、绑定和授权设置均删除；用户保留，重新获取的授权已无该角色及权限");
    }

    @Test
    public void shouldDeleteUserWithBindingsAndInvalidateAuthentication() {
        String dimensionId = "testDeleteUser";
        UserEntity user = bindRole(dimensionId);
        Assert.assertEquals(Boolean.TRUE, users.deleteUser(user.getId()).block(TIMEOUT));
        Assert.assertNull(users.findById(user.getId()).block(TIMEOUT));
        Assert.assertNull(authentication.getByUserId(user.getId()).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(0), bindings.createQuery().where("userId", user.getId()).count().block(TIMEOUT));
        Assert.assertNotNull(dimensions.findById(dimensionId).block(TIMEOUT));
        Assert.assertEquals(1, roleSettingCount(dimensionId));
        passed("官方 testDeleteUser：删除用户及关联", "用户与维度绑定已删除，预热的认证缓存失效；角色及其授权设置保留");
    }

    @Test
    public void shouldCountPermissionsThroughRealHttpEndpoint() {
        Integer port = context.getEnvironment().getProperty("local.server.port", Integer.class);
        Assert.assertNotNull(port);
        WebTestClient client = WebTestClient.bindToServer().responseTimeout(TIMEOUT)
            .baseUrl("http://127.0.0.1:" + port).build();
        Assert.assertEquals(Integer.valueOf(1), permissions.createQuery().count().block(TIMEOUT));
        client.get().uri("/permission/_count").exchange()
            .expectStatus().isOk().expectBody()
            .jsonPath("$.status").isEqualTo(200)
            .jsonPath("$.result").isEqualTo(1);
        passed("官方 WebFluxPermissionControllerTest.test：权限统计接口", "实际 HTTP 200，统一响应 status=200/result=1，与实库权限数量一致");
    }
}
