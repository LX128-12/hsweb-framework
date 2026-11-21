package org.hswebframework.web.dictionary.service.kingbaseES;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.hswebframework.web.crud.configuration.EasyormProperties;
import org.hswebframework.ezorm.rdb.exception.DuplicateKeyException;
import org.hswebframework.ezorm.rdb.operator.dml.query.SortOrder;
import org.hswebframework.web.api.crud.entity.QueryParamEntity;
import org.hswebframework.web.dict.DictDefine;
import org.hswebframework.web.dictionary.entity.DictionaryEntity;
import org.hswebframework.web.dictionary.entity.DictionaryItemEntity;
import org.hswebframework.web.dictionary.service.DefaultDictionaryService;
import org.hswebframework.web.dictionary.service.DefaultDictionaryItemService;
import org.hswebframework.web.dictionary.service.CompositeDictDefineRepository;
import org.hswebframework.web.cache.ReactiveCacheManager;
import org.junit.AfterClass;
import org.junit.Assert;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Arrays;
import java.util.List;
import java.util.Collections;
import java.util.stream.Collectors;

/** Real Spring dictionary services and repositories; no dependency on another module's test jar. */
public abstract class AbstractKingbaseDictionaryIntegrationTests {
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static ConfigurableApplicationContext context;
    private static ConnectionFactory admin;
    private static String quotedSchema;
    private DefaultDictionaryService dictionaries;
    private DefaultDictionaryItemService items;

    protected abstract String mode();
    protected abstract String defaultUrl();

    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
    public static class DictionaryTestConfiguration { }

    @Before
    public void startAndResetDictionary() {
        Assume.assumeTrue("Enable Kingbase dictionary integration explicitly",
            Boolean.getBoolean("kingbase." + mode() + ".r2dbc.integration"));
        if (context == null) {
            String password = configuration("password", null);
            Assert.assertNotNull("Provide the Kingbase R2DBC password", password);
            String url = configuration("url", defaultUrl());
            String username = configuration("username", "system");
            admin = ConnectionFactories.get(ConnectionFactoryOptions.parse(url).mutate()
                .option(ConnectionFactoryOptions.USER, username).option(ConnectionFactoryOptions.PASSWORD, password).build());
            String schema = "fw_dict_" + mode().substring(0, 2) + "_"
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
            context = new SpringApplicationBuilder(DictionaryTestConfiguration.class).web(WebApplicationType.NONE)
                .initializers(application -> application.getEnvironment().getPropertySources()
                    .addFirst(new MapPropertySource("kingbase-dictionary-test", properties)))
                .run();
        }
        dictionaries = context.getBean(DefaultDictionaryService.class);
        items = context.getBean(DefaultDictionaryItemService.class);
        items.getRepository().createDelete().notNull("id").execute().block(TIMEOUT);
        dictionaries.getRepository().createDelete().notNull("id").execute().block(TIMEOUT);
        context.getBean(ReactiveCacheManager.class).getCache("dic-define").clear().block(TIMEOUT);
        DictionaryEntity dictionary = new DictionaryEntity();
        dictionary.setId("demo");
        dictionary.setName("demo");
        dictionary.setStatus((byte) 1);
        Assert.assertEquals(1, dictionaries.save(dictionary).block(TIMEOUT).getTotal());
    }

    @AfterClass
    public static void stopDictionaryApplication() {
        try {
            if (context != null) {
                context.close();
            }
        } finally {
            context = null;
            if (admin != null && quotedSchema != null) {
                executeAdmin("drop schema " + quotedSchema + " cascade");
                System.out.println("[字典测试清理] 已删除临时 Schema=" + quotedSchema);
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

    private DictionaryItemEntity item(String value, Integer ordinal) {
        DictionaryItemEntity item = new DictionaryItemEntity();
        item.setDictId("demo");
        item.setName(value);
        item.setValue(value);
        item.setText(value);
        item.setStatus((byte) 1);
        item.setOrdinal(ordinal);
        return item;
    }

    private void passed(String scene, Object actual) {
        System.out.println("[数据字典 验证通过] 模式=" + mode() + "，场景=" + scene + "，实际=" + actual);
    }

    @Test
    public void shouldMergeSameOrdinalAndRejectMixedNullOrdinals() {
        DictionaryItemEntity first = item("test1", 0);
        DictionaryItemEntity second = item("test2", 0);
        items.save(Flux.just(first, second)).block(TIMEOUT);
        Assert.assertEquals(Integer.valueOf(1), items.createQuery().count().block(TIMEOUT));
        Assert.assertEquals(DictionaryItemEntity.generateId("demo", 0), first.getId());
        DictionaryItemEntity loaded = items.findById(first.getId()).block(TIMEOUT);
        Assert.assertEquals("test2", loaded.getValue());
        Assert.assertEquals(Integer.valueOf(0), loaded.getOrdinal());
        second.setOrdinal(null);
        StepVerifier.create(items.save(Flux.just(first, second)))
            .expectErrorMessage("error.ordinal_can_not_null").verify(TIMEOUT);
        Assert.assertEquals(Integer.valueOf(1), items.createQuery().count().block(TIMEOUT));
        Assert.assertEquals("test2", items.findById(first.getId()).block(TIMEOUT).getValue());
        passed("save：相同序号合并及混合空序号异常", "两条合并为一条；异常消息正确，原数据保留");
    }

    @Test
    public void shouldTranslateDuplicateOrdinalInsertAndKeepExistingItem() {
        DictionaryItemEntity original = item("test-error", 0);
        items.save(original).block(TIMEOUT);
        DictionaryItemEntity duplicate = item("test-error", 0);
        StepVerifier.create(items.insert(duplicate)).expectError(DuplicateKeyException.class).verify(TIMEOUT);
        Assert.assertEquals(original.getId(), duplicate.getId());
        Assert.assertEquals(Integer.valueOf(1), items.createQuery().count().block(TIMEOUT));
        DictionaryItemEntity actual = items.findById(original.getId()).block(TIMEOUT);
        Assert.assertEquals("test-error", actual.getValue());
        Assert.assertEquals(Integer.valueOf(0), actual.getOrdinal());
        passed("testErrorOrdinal：重复序号插入", "确定性主键相同，转换为 ORM DuplicateKeyException，原记录保留");
    }

    @Test
    public void shouldAssignAndContinueAutomaticOrdinals() {
        DictionaryItemEntity first = item("test-auto", null);
        DictionaryItemEntity second = item("test-auto", null);
        items.save(Flux.just(first, second)).block(TIMEOUT);
        List<DictionaryItemEntity> actual = items.createQuery().where("value", "test-auto").orderBy(SortOrder.asc("ordinal"))
            .fetch().collectList().block(TIMEOUT);
        Assert.assertEquals(2, actual.size());
        Assert.assertEquals(Arrays.asList(0, 1), actual.stream().map(DictionaryItemEntity::getOrdinal).collect(Collectors.toList()));
        Assert.assertNotEquals(first.getId(), second.getId());
        Assert.assertEquals(DictionaryItemEntity.generateId("demo", 0), first.getId());
        Assert.assertEquals(DictionaryItemEntity.generateId("demo", 1), second.getId());
        DictionaryItemEntity third = item("test-auto", null);
        items.save(third).block(TIMEOUT);
        Assert.assertEquals(Integer.valueOf(2), third.getOrdinal());
        Assert.assertEquals(DictionaryItemEntity.generateId("demo", 2), third.getId());
        Assert.assertEquals(Integer.valueOf(3), items.createQuery().where("value", "test-auto").count().block(TIMEOUT));
        passed("testAutoOrdinal：自动序号及追加", "首次序号 0/1、主键不同；后续追加序号 2，累计 3 条");
    }

    @Test
    public void shouldReadSortedDetailsUpdateDeleteAndRefreshDictionaryCache() {
        DictionaryItemEntity later = item("later", 1);
        DictionaryItemEntity earlier = item("earlier", 0);
        earlier.setI18nMessages(Collections.singletonMap("en-US", Collections.singletonMap("text", "Earlier")));
        Assert.assertEquals(2, items.save(Flux.just(later, earlier)).block(TIMEOUT).getTotal());
        DictionaryEntity detail = dictionaries.findDetailById("demo").block(TIMEOUT);
        Assert.assertNotNull(detail);
        Assert.assertEquals(Arrays.asList(0, 1), detail.getItems().stream().map(DictionaryItemEntity::getOrdinal)
            .collect(Collectors.toList()));
        Assert.assertEquals("Earlier", items.findById(earlier.getId()).block(TIMEOUT)
            .getI18nMessages().get("en-US").get("text"));
        DictionaryEntity empty = new DictionaryEntity();
        empty.setId("empty");
        empty.setName("empty");
        dictionaries.save(empty).block(TIMEOUT);
        Assert.assertEquals(Long.valueOf(2), dictionaries.findAllDetail(QueryParamEntity.of().noPaging(), true).count().block(TIMEOUT));
        Assert.assertEquals(Long.valueOf(1), dictionaries.findAllDetail(QueryParamEntity.of().noPaging(), false).count().block(TIMEOUT));

        CompositeDictDefineRepository definitions = context.getBean(CompositeDictDefineRepository.class);
        ReactiveCacheManager cache = context.getBean(ReactiveCacheManager.class);
        DictDefine initial = definitions.getDefine("demo").block(TIMEOUT);
        Assert.assertNotNull(initial);
        Assert.assertEquals(2, initial.getItems().size());
        Assert.assertNotNull(cache.getCache("dic-define").getMono("demo").block(TIMEOUT));
        DictionaryEntity changed = dictionaries.findById("demo").block(TIMEOUT);
        changed.setName("demo-updated");
        dictionaries.save(Mono.just(changed)).block(TIMEOUT);
        Assert.assertNull(cache.getCache("dic-define").getMono("demo").block(TIMEOUT));
        Assert.assertEquals("demo-updated", definitions.getDefine("demo").block(TIMEOUT).getAlias());
        Assert.assertEquals(Integer.valueOf(1), items.createUpdate().set("text", "已修改")
            .where("id", earlier.getId()).execute().block(TIMEOUT));
        DictDefine refreshed = definitions.getDefine("demo").block(TIMEOUT);
        Assert.assertEquals("已修改", refreshed.getItems().stream().filter(value -> "earlier".equals(value.getValue()))
            .findFirst().orElseThrow(AssertionError::new).getText());
        Assert.assertEquals(Integer.valueOf(1), items.deleteById(Mono.just(earlier.getId())).block(TIMEOUT));
        Assert.assertEquals(1, definitions.getDefine("demo").block(TIMEOUT).getItems().size());
        Assert.assertEquals(Integer.valueOf(1), items.deleteById(Mono.just(later.getId())).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(1), dictionaries.deleteById(Mono.just("demo")).block(TIMEOUT));
        Assert.assertNull(dictionaries.findDetailById("demo").block(TIMEOUT));
        Assert.assertNull(definitions.getDefine("demo").block(TIMEOUT));
        passed("业务增强：字典/字典项 CRUD、详情组合与缓存", "序号升序，JSON 回读正确，过滤空字典，修改/删除后实际缓存刷新");
    }
}
