package org.hswebframework.web.crud.configuration.kingbaseES;

import org.hswebframework.ezorm.rdb.executor.SqlRequests;
import org.hswebframework.ezorm.rdb.executor.reactive.ReactiveSqlExecutor;
import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.metadata.RDBTableMetadata;
import org.hswebframework.ezorm.rdb.operator.DatabaseOperator;
import org.hswebframework.web.api.crud.entity.PagerResult;
import org.hswebframework.web.api.crud.entity.QueryParamEntity;
import org.hswebframework.web.crud.configuration.EasyormProperties;
import org.hswebframework.web.crud.configuration.kingbaseES.fixture.KingbaseFrameworkEntity;
import org.hswebframework.web.crud.configuration.kingbaseES.fixture.KingbaseFrameworkService;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Date;
import java.util.stream.Collectors;

/** Six required framework integration scenarios, shared by both compatibility modes. */
public abstract class AbstractKingbaseFrameworkIntegrationTests extends KingbaseFrameworkTestSupport {
    private RDBTableMetadata readEntityTable() {
        EasyormProperties properties = context.getBean(EasyormProperties.class);
        RDBSchemaMetadata fresh = properties.createSchema(schemaName);
        fresh.addFeature(context.getBean(ReactiveSqlExecutor.class));
        fresh.loadAllTableReactive().block(TIMEOUT);
        return fresh.getTable("fw_kb_entity", false).orElseThrow(AssertionError::new);
    }

    @Test
    public void shouldAutoCreateRegisterRestartAndEvolveEntitySchema() {
        Assert.assertNotNull(service.getRepository());
        RDBTableMetadata initial = readEntityTable();
        Assert.assertNotNull(initial);
        Assert.assertEquals(32, initial.getColumnNow("name").getLength());
        Assert.assertTrue(initial.getColumnNow("id").isPrimaryKey());
        Assert.assertTrue(initial.getIndexes().stream().anyMatch(index -> index.isUnique()
            && index.getColumns().stream().anyMatch(column -> "code".equalsIgnoreCase(column.getColumn()))));
        KingbaseFrameworkEntity entity = entity("restart", "restart-code");
        Assert.assertEquals(Integer.valueOf(1), service.insert(entity).block(TIMEOUT));
        String id = entity.getId();

        context.close();
        context = startApplication(false);
        service = context.getBean(KingbaseFrameworkService.class);
        Assert.assertEquals("restart", service.findById(id).block(TIMEOUT).getName());
        Assert.assertEquals(32, readEntityTable().getColumnNow("name").getLength());
        System.out.println("[重复启动] 模式=" + mode() + "，自动 DDL 读取已有表，实体仓储及数据保留");

        context.close();
        context = startApplication(true);
        service = context.getBean(KingbaseFrameworkService.class);
        RDBTableMetadata evolved = readEntityTable();
        Assert.assertEquals(128, evolved.getColumnNow("name").getLength());
        Assert.assertNotNull(evolved.getColumnNow("added_note"));
        Assert.assertEquals("restart", service.findById(id).block(TIMEOUT).getName());
        String longName = new String(new char[100]).replace('\0', 'x');
        Assert.assertEquals(Integer.valueOf(1), service.createUpdate().set("name", longName).where("id", id)
            .execute().block(TIMEOUT));
        Assert.assertEquals(longName, service.findById(id).block(TIMEOUT).getName());
        System.out.println("[验证通过] 模式=" + mode()
            + "，自动建表、主键/唯一索引、仓储注册、重复启动、name 32→128、新增字段及数据保留");
    }

    @Test
    public void shouldExecuteEntityServiceCrudBatchAndMixedSave() {
        KingbaseFrameworkEntity initial = entity("initial", "service-initial");
        initial.setExtension("extName", "扩展字段");
        Assert.assertEquals(Integer.valueOf(1), service.insert(initial).block(TIMEOUT));
        Assert.assertNotNull(initial.getId());
        KingbaseFrameworkEntity loaded = service.findById(initial.getId()).block(TIMEOUT);
        Assert.assertNotNull(loaded);
        Assert.assertEquals("initial", loaded.getName());
        Assert.assertEquals(Integer.valueOf(7), loaded.getPriority());
        Assert.assertEquals("扩展字段", loaded.getExtension("extName"));
        Assert.assertEquals(Integer.valueOf(1), service.createUpdate().set("name", "updated")
            .set("extName", "已修改").where("id", initial.getId()).execute().block(TIMEOUT));
        loaded = service.findById(initial.getId()).block(TIMEOUT);
        Assert.assertEquals("updated", loaded.getName());
        Assert.assertEquals("已修改", loaded.getExtension("extName"));

        List<KingbaseFrameworkEntity> batched = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            batched.add(entity("batch-" + i, "service-batch-" + i));
        }
        Assert.assertEquals(Integer.valueOf(6), service.insertBatch(Flux.fromIterable(batched).buffer(3)).block(TIMEOUT));
        Assert.assertEquals(6, batched.stream().map(KingbaseFrameworkEntity::getId).distinct().count());
        for (KingbaseFrameworkEntity row : batched) {
            Assert.assertNotNull(row.getId());
            KingbaseFrameworkEntity actual = service.findById(row.getId()).block(TIMEOUT);
            Assert.assertNotNull(actual);
            Assert.assertEquals(row.getCode(), actual.getCode());
            Assert.assertEquals(row.getName(), actual.getName());
        }

        loaded.setName("mixed-update");
        KingbaseFrameworkEntity added = entity("mixed-new", "service-mixed-new");
        Assert.assertEquals(2, service.save(Flux.just(loaded, added)).block(TIMEOUT).getTotal());
        Assert.assertEquals("mixed-update", service.findById(initial.getId()).block(TIMEOUT).getName());
        Assert.assertNotNull(added.getId());
        Assert.assertEquals("mixed-new", service.findById(added.getId()).block(TIMEOUT).getName());
        Assert.assertEquals(Integer.valueOf(8), service.createQuery().count().block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(1), service.deleteById(initial.getId()).block(TIMEOUT));
        Assert.assertNull(service.findById(initial.getId()).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(7), service.createQuery().count().block(TIMEOUT));
        System.out.println("[验证通过] 模式=" + mode()
            + "，Spring Service CRUD、自动主键、默认值、扩展字段、2 批共 6 条及混合 save 均通过");
    }

    @Test
    public void shouldQueryPagerThroughFrameworkService() {
        List<KingbaseFrameworkEntity> rows = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            KingbaseFrameworkEntity row = entity("page", "page-" + i);
            row.setPriority(10 + i);
            rows.add(row);
        }
        rows.add(entity("excluded", "page-excluded"));
        Assert.assertEquals(Integer.valueOf(8), service.insert(Flux.fromIterable(rows)).block(TIMEOUT));
        QueryParamEntity query = pageQuery(1);
        PagerResult<KingbaseFrameworkEntity> page = service.queryPager(query).block(TIMEOUT);
        Assert.assertNotNull(page);
        Assert.assertEquals(7, page.getTotal());
        Assert.assertEquals(1, page.getPageIndex());
        Assert.assertEquals(2, page.getPageSize());
        Assert.assertEquals(Arrays.asList("page-4", "page-3"), page.getData().stream()
            .map(KingbaseFrameworkEntity::getCode).collect(Collectors.toList()));

        QueryParamEntity knownTotal = pageQuery(2);
        knownTotal.setTotal(page.getTotal());
        PagerResult<KingbaseFrameworkEntity> next = service.queryPager(knownTotal).block(TIMEOUT);
        Assert.assertEquals(7, next.getTotal());
        Assert.assertEquals(2, next.getPageIndex());
        Assert.assertEquals(Arrays.asList("page-2", "page-1"), next.getData().stream()
            .map(KingbaseFrameworkEntity::getCode).collect(Collectors.toList()));

        QueryParamEntity missing = QueryParamEntity.of("code", "missing");
        missing.doPaging(0, 2);
        PagerResult<KingbaseFrameworkEntity> empty = service.queryPager(missing).block(TIMEOUT);
        Assert.assertEquals(0, empty.getTotal());
        Assert.assertTrue(empty.getData().isEmpty());

        QueryParamEntity beyond = pageQuery(100);
        beyond.setParallelPager(true);
        PagerResult<KingbaseFrameworkEntity> parallel = service.queryPager(beyond).block(TIMEOUT);
        Assert.assertEquals(7, parallel.getTotal());
        Assert.assertEquals(100, parallel.getPageIndex());
        Assert.assertTrue(parallel.getData().isEmpty());
        // 默认串行分页按 framework 契约会将越界页纠正为最后一页。
        PagerResult<KingbaseFrameworkEntity> corrected = service.queryPager(pageQuery(100)).block(TIMEOUT);
        Assert.assertEquals(7, corrected.getTotal());
        Assert.assertEquals(3, corrected.getPageIndex());
        Assert.assertEquals(Arrays.asList("page-0"), corrected.getData().stream()
            .map(KingbaseFrameworkEntity::getCode).collect(Collectors.toList()));
        System.out.println("[验证通过] 模式=" + mode()
            + "，queryPager 条件/排序/总数/页码/携带 total/空结果通过；并行越界为空、串行越界纠正到末页");
    }

    @Test
    public void shouldBindAndReadEntityTypesAndExplicitNulls() {
        KingbaseFrameworkEntity row = entity("types", "types-code");
        // 基础 Date 绑定按秒级验证；当前驱动的小数秒绑定限制单独记录在项目补测文档。
        row.setCreatedAt(new Date(Timestamp.valueOf("2026-08-01 10:30:15").getTime()));
        row.setEnabled(true);
        row.setAmount(5000000000L);
        row.setRatio(1.25D);
        row.setPrice(new BigDecimal("1234.56"));
        row.setState(KingbaseFrameworkEntity.State.enabled);
        row.setStates(new KingbaseFrameworkEntity.State[]{KingbaseFrameworkEntity.State.enabled,
            KingbaseFrameworkEntity.State.warn});
        row.setTags(Arrays.asList("中文", "kingbase", "json"));
        Assert.assertEquals(Integer.valueOf(1), service.insert(row).block(TIMEOUT));
        KingbaseFrameworkEntity actual = service.findById(row.getId()).block(TIMEOUT);
        Assert.assertNotNull(actual);
        RDBTableMetadata metadata = context.getBean(DatabaseOperator.class).getMetadata().getCurrentSchema()
            .getTable("fw_kb_entity", false).orElseThrow(AssertionError::new);
        Assert.assertEquals(row.getCreatedAt().getTime(), actual.getCreatedAt().getTime());
        Assert.assertEquals(Boolean.TRUE, actual.getEnabled());
        Assert.assertEquals(row.getAmount(), actual.getAmount());
        Assert.assertEquals(row.getRatio(), actual.getRatio());
        Assert.assertEquals(0, row.getPrice().compareTo(actual.getPrice()));
        Assert.assertEquals(row.getState(), actual.getState());
        Assert.assertArrayEquals(row.getStates(), actual.getStates());
        Assert.assertEquals(row.getTags(), actual.getTags());
        // 单独验证数据库小数秒字符串经过 ORM 和 framework 包装器后可以正确回读。
        context.getBean(ReactiveSqlExecutor.class).update(SqlRequests.of("update " + metadata.getFullName()
            + " set " + metadata.getColumnNow("createdAt").getQuoteName() + " = ? where "
            + metadata.getColumnNow("id").getQuoteName() + " = ?", "2026-08-01 10:30:15.123", row.getId()))
            .block(TIMEOUT);
        Assert.assertEquals(Timestamp.valueOf("2026-08-01 10:30:15.123").getTime(),
            service.findById(row.getId()).block(TIMEOUT).getCreatedAt().getTime());
        Assert.assertEquals(Integer.valueOf(1), service.createUpdate().set("enabled", false)
            .where("id", row.getId()).execute().block(TIMEOUT));
        Assert.assertEquals(Boolean.FALSE, service.findById(row.getId()).block(TIMEOUT).getEnabled());

        Assert.assertEquals(Integer.valueOf(1), service.createUpdate()
            .setNull("createdAt").setNull("enabled").setNull("amount").setNull("ratio")
            .setNull("price").setNull("state").setNull("states").setNull("tags")
            .where("id", row.getId()).execute().block(TIMEOUT));
        KingbaseFrameworkEntity cleared = service.findById(row.getId()).block(TIMEOUT);
        Assert.assertNotNull(cleared);
        Assert.assertNull(cleared.getCreatedAt());
        Assert.assertNull(cleared.getEnabled());
        Assert.assertNull(cleared.getAmount());
        Assert.assertNull(cleared.getRatio());
        Assert.assertNull(cleared.getPrice());
        Assert.assertNull(cleared.getState());
        Assert.assertNull(cleared.getTags());
        // 同时验证数据库 NULL；枚举数组的空结果由原有编解码器决定，不用 Java 默认值替代 SQL 断言。
        Assert.assertEquals(Integer.valueOf(1), service.createQuery().where("id", row.getId())
            .isNull("createdAt").isNull("enabled").isNull("amount").isNull("ratio")
            .isNull("price").isNull("state").isNull("states").isNull("tags").count().block(TIMEOUT));
        System.out.println("[验证通过] 模式=" + mode()
            + "，秒级 Date 绑定、小数秒字符串回读、Boolean true→false、数值/枚举/数组/JSON 及八种 NULL 绑定通过");
    }

    @Test
    public void shouldCommitAndRollbackAcrossRepositoriesThroughServiceProxy() {
        Assert.assertTrue("The transactional service must be a Spring proxy", AopUtils.isAopProxy(service));
        KingbaseFrameworkEntity committed = entity("commit", "tx-commit");
        service.writeBoth(committed, false).block(TIMEOUT);
        Assert.assertNotNull(service.findById(committed.getId()).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(1), context.getBean(DatabaseOperator.class).dml()
            .createReactiveRepository("fw_kb_audit").createQuery()
            .where("ownerId", committed.getId()).count().block(TIMEOUT));

        KingbaseFrameworkEntity rolledBack = entity("rollback", "tx-rollback");
        StepVerifier.create(service.writeBoth(rolledBack, true))
            .expectError(KingbaseFrameworkService.ExpectedRollbackException.class).verify(TIMEOUT);
        Assert.assertNotNull(rolledBack.getId());
        Assert.assertNull(service.findById(rolledBack.getId()).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(0), context.getBean(DatabaseOperator.class).dml()
            .createReactiveRepository("fw_kb_audit").createQuery()
            .where("ownerId", rolledBack.getId()).count().block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(1), service.createQuery().count().block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(1), context.getBean(DatabaseOperator.class).dml()
            .createReactiveRepository("fw_kb_audit").createQuery().count().block(TIMEOUT));
        System.out.println("[验证通过] 模式=" + mode()
            + "，Service @Transactional 代理成功提交两张表；写入两表后抛错全部回滚，已提交数据保留");
    }

    @Test
    public void shouldReturnDuplicateKeyResponseForRealHttpDatabaseConflicts() {
        Integer port = context.getEnvironment().getProperty("local.server.port", Integer.class);
        Assert.assertNotNull(port);
        WebTestClient client = WebTestClient.bindToServer().responseTimeout(TIMEOUT)
            .baseUrl("http://127.0.0.1:" + port).build();
        KingbaseFrameworkEntity original = entity("http-original", "http-unique-code");
        original.setId("http-existing");
        client.post().uri("/kingbase-test/entities").bodyValue(original).exchange()
            .expectStatus().is2xxSuccessful();
        Assert.assertEquals("http-original", service.findById(original.getId()).block(TIMEOUT).getName());

        KingbaseFrameworkEntity duplicateId = entity("http-replacement", "http-other-code");
        duplicateId.setId(original.getId());
        client.post().uri("/kingbase-test/entities").bodyValue(duplicateId).exchange()
            .expectStatus().isBadRequest().expectBody()
            .jsonPath("$.status").isEqualTo(400)
            .jsonPath("$.code").isEqualTo("duplicate_key")
            .jsonPath("$.message").isNotEmpty();
        System.out.println("[主键冲突 HTTP] 模式=" + mode() + "，真实数据库异常返回 HTTP 400 / duplicate_key");

        KingbaseFrameworkEntity duplicateCode = entity("http-duplicate-code", original.getCode());
        duplicateCode.setId("http-new-id");
        client.post().uri("/kingbase-test/entities").bodyValue(duplicateCode).exchange()
            .expectStatus().isBadRequest().expectBody()
            .jsonPath("$.status").isEqualTo(400)
            .jsonPath("$.code").isEqualTo("duplicate_key")
            .jsonPath("$.message").isNotEmpty();
        Assert.assertNull(service.findById(duplicateCode.getId()).block(TIMEOUT));
        KingbaseFrameworkEntity retained = service.findById(original.getId()).block(TIMEOUT);
        Assert.assertEquals(original.getName(), retained.getName());
        Assert.assertEquals(original.getCode(), retained.getCode());
        Assert.assertEquals(Integer.valueOf(1), service.createQuery().count().block(TIMEOUT));
        System.out.println("[验证通过] 模式=" + mode()
            + "，HTTP→Controller→Service→真实数据库→ORM 异常转换→统一响应，主键/唯一键冲突及原数据保留通过");
    }

    private QueryParamEntity pageQuery(int index) {
        QueryParamEntity query = QueryParamEntity.of("name", "page");
        query.setOrderBy("priority desc");
        query.doPaging(index, 2);
        return query;
    }

}
