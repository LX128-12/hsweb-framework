package org.hswebframework.web.crud.query;

import org.hswebframework.ezorm.rdb.executor.SqlRequests;
import org.hswebframework.ezorm.rdb.executor.reactive.ReactiveSqlExecutor;
import org.hswebframework.ezorm.rdb.mapping.ReactiveRepository;
import org.hswebframework.ezorm.rdb.mapping.defaults.record.Record;
import org.hswebframework.ezorm.rdb.operator.DatabaseOperator;
import org.hswebframework.web.api.crud.entity.PagerResult;
import org.hswebframework.web.api.crud.entity.QueryParamEntity;
import org.hswebframework.web.crud.configuration.kingbaseES.KingbaseFrameworkTestSupport;
import org.hswebframework.web.crud.entity.TestEntity;
import org.hswebframework.web.crud.entity.EventTestEntity;
import org.hswebframework.ezorm.core.param.Sort;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** R2DBC equivalents of DefaultQueryHelperTest, with actual values asserted. */
public abstract class AbstractKingbaseQueryHelperIntegrationTests extends KingbaseFrameworkTestSupport {
    protected DatabaseOperator database;
    protected QueryHelper helper;
    protected ReactiveRepository<Record, String> main;
    protected ReactiveRepository<Record, String> events;

    @Before
    public void resetQueryHelperTables() {
        database = context.getBean(DatabaseOperator.class);
        helper = context.getBean(QueryHelper.class);
        main = database.dml().createReactiveRepository("s_test");
        events = database.dml().createReactiveRepository("s_test_event");
        main.createDelete().notNull("id").execute().block(TIMEOUT);
        events.createDelete().notNull("id").execute().block(TIMEOUT);
    }

    protected String table(String name) {
        return database.getMetadata().getCurrentSchema().getTable(name, false)
            .orElseThrow(AssertionError::new).getFullName();
    }

    protected void insertMain(String id, String name, int age) {
        Assert.assertEquals(Integer.valueOf(1), main.insert(Record.newRecord().putValue("id", id)
            .putValue("name", name).putValue("age", age).putValue("testName", name)).block(TIMEOUT));
    }

    protected void passed(String scene, Object result) {
        System.out.println("[QueryHelper 验证通过] 模式=" + mode() + "，场景=" + scene + "，实际=" + result);
    }

    @Test
    public void shouldLoadNativeTableAndResolveMixedCaseColumns() {
        String nativeTable = database.getMetadata().getDialect().quote(schemaName, false) + "."
            + database.getMetadata().getDialect().quote("qh_native", false);
        ReactiveSqlExecutor executor = context.getBean(ReactiveSqlExecutor.class);
        String id = database.getMetadata().getDialect().quote("id", false);
        String mixed = database.getMetadata().getDialect().quote("testName", false);
        executor.execute(SqlRequests.of("create table " + nativeTable + " (" + id
            + " varchar(32) primary key, name varchar(32), " + mixed + " varchar(32))")).block(TIMEOUT);
        try {
            Assert.assertEquals(Integer.valueOf(1), database.dml().insert("qh_native")
                .value("id", "native").value("NAME", "native-name").value("testName", "mixed-value")
                .execute().reactive().block(TIMEOUT));
            List<Record> rows = helper.select("select id,name,testName from " + nativeTable)
                .fetch().collectList().block(TIMEOUT);
            Assert.assertEquals(1, rows.size());
            Assert.assertEquals("native", rows.get(0).getString("id").orElse(null));
            Assert.assertEquals("native-name", rows.get(0).getString("name").orElse(null));
            Assert.assertTrue(rows.get(0).values().contains("mixed-value"));
            passed("testLoadTable：原生表加载和混合大小写字段", rows);
        } finally {
            executor.execute(SqlRequests.of("drop table " + nativeTable)).block(TIMEOUT);
        }
    }

    @Test
    public void shouldBindNativeParametersInjectConditionsAndPage() {
        insertMain("page-1", "page", 22);
        insertMain("page-2", "page", 23);
        insertMain("excluded", "other", 99);
        PagerResult<Record> page = helper.select("select * from " + table("s_test") + " where name = ?", "page")
            .where(query -> query.gte("age", 22).orderByAsc("age").doPaging(1, 1))
            .fetchPaged().block(TIMEOUT);
        Assert.assertNotNull(page);
        Assert.assertEquals(2, page.getTotal());
        Assert.assertEquals(1, page.getPageIndex());
        Assert.assertEquals(1, page.getData().size());
        Assert.assertEquals("page-2", page.getData().get(0).getString("id").orElse(null));
        passed("testPage：原生参数、动态条件、排序、分页和总数", page.getData());
    }

    @Test
    public void shouldAggregateWithInjectedConditions() {
        insertMain("agg-1", "agg", 111);
        insertMain("agg-2", "agg", 9);
        insertMain("excluded", "other", 999);
        List<Record> rows = helper.select("select sum(age) num from " + table("s_test") + " t")
            .where(query -> query.is("name", "agg")).fetch().collectList().block(TIMEOUT);
        Assert.assertEquals(1, rows.size());
        Assert.assertEquals(120, ((Number) rows.get(0).get("num").orElseThrow(AssertionError::new)).intValue());
        passed("testAgg：动态 WHERE 过滤后 SUM", rows);
    }

    @Test
    public void shouldGroupHavingAndMapTypedResult() {
        insertMain("group-1", "group", 31);
        insertMain("group-2", "group", 31);
        insertMain("excluded", "other", 32);
        String alias = database.getMetadata().getDialect().quote("name", false);
        List<DefaultQueryHelperTest.GroupResult> rows = helper.select("select name as " + alias
            + ",count(1) totalResult from " + table("s_test") + " group by name having count(1) > ?",
            DefaultQueryHelperTest.GroupResult::new, 1)
            .where(query -> query.is("age", "31").orderByAsc(DefaultQueryHelperTest.GroupResult::getTotalResult))
            .fetch().collectList().block(TIMEOUT);
        Assert.assertEquals(1, rows.size());
        Assert.assertEquals("group", rows.get(0).getName());
        Assert.assertEquals(2, rows.get(0).getTotalResult().intValue());
        passed("testGroup：GROUP BY/HAVING 参数、动态过滤和 DTO", rows.get(0).getName() + "/2");
    }

    @Test
    public void shouldDistinctAndRefactorPagedCount() {
        insertMain("distinct-1", "same", 1);
        insertMain("distinct-2", "same", 2);
        insertMain("distinct-3", "other", 3);
        PagerResult<Record> result = helper.select("select distinct name from " + table("s_test"))
            .where(query -> query.orderByAsc("name")).fetchPaged(0, 1).block(TIMEOUT);
        Assert.assertEquals(2, result.getTotal());
        Assert.assertEquals(1, result.getData().size());
        Assert.assertEquals("other", result.getData().get(0).getString("name").orElse(null));
        passed("testDistinct：DISTINCT 总数不按原始行计数", result.getTotal() + "/" + result.getData());
    }

    @Test
    public void shouldInjectConditionsIntoDerivedTableAndGroup() {
        insertMain("inner-1", "inner", 31);
        insertMain("inner-2", "inner", 31);
        insertMain("excluded", "other", 31);
        PagerResult<Record> result = helper.select("select age,count(1) c from (select *,'1' as x from "
            + table("s_test") + ") a group by age")
            .where(query -> query.is("x", "1").is("name", "inner").is("a.testName", "inner").is("age", 31))
            .fetchPaged(0, 10).block(TIMEOUT);
        Assert.assertEquals(1, result.getTotal());
        Assert.assertEquals(1, result.getData().size());
        Assert.assertEquals(31, ((Number) result.getData().get(0).get("age").orElseThrow(AssertionError::new)).intValue());
        Assert.assertEquals(2, ((Number) result.getData().get(0).get("c").orElseThrow(AssertionError::new)).intValue());
        passed("testInner：派生表动态条件、常量列、分组与计数", result.getData());
    }

    @Test
    public void shouldBindParametersInJoinedSubquery() {
        insertMain("join-sub", "join_sub", 31);
        insertMain("excluded", "other", 32);
        List<Record> rows = helper.select("select t1.id,t2.name from " + table("s_test")
            + " t1 join (select * from " + table("s_test") + " s where name = ?) t2 on t2.id=t1.id", "join_sub")
            .fetch().collectList().block(TIMEOUT);
        Assert.assertEquals(1, rows.size());
        Assert.assertEquals("join-sub", rows.get(0).getString("id").orElse(null));
        Assert.assertEquals("join_sub", rows.get(0).getString("name").orElse(null));
        passed("testJoinSubQuery：关联子查询中的参数", rows);
    }

    @Test
    public void shouldQueryNativeJoinAndUnionWithDynamicConditions() {
        insertMain("helper-native", "main2", 20);
        insertMain("excluded", "other", 30);
        Assert.assertEquals(Integer.valueOf(1), events.insert(Record.newRecord().putValue("id", "helper-native")
            .putValue("name", "Ename2").putValue("age", 20)).block(TIMEOUT));
        QueryParamEntity parameter = QueryParamEntity.newQuery().is("e.id", "helper-native")
            .is("t.age", "20").orderByAsc("t.age").getParam();
        for (String id : Arrays.asList("helper-native", "excluded")) {
            Sort sort = new Sort();
            sort.setName("t.id");
            sort.setValue(id);
            parameter.getSorts().add(sort);
        }
        String nestedAlias = database.getMetadata().getDialect().quote("x.id", false);
        PagerResult<Record> joined = helper.select("select t.*,e.name ename,e.id " + nestedAlias + " from "
            + table("s_test") + " t left join " + table("s_test_event") + " e on e.id=t.id where t.age=?", 20)
            .where(parameter).fetchPaged().block(TIMEOUT);
        Assert.assertEquals(1, joined.getTotal());
        Assert.assertEquals("Ename2", joined.getData().get(0).getString("ename").orElse(null));
        Assert.assertEquals("helper-native", joined.getData().get(0).getString("x.id").orElse(null));
        PagerResult<Record> union = helper.select("select id,name from " + table("s_test")
            + " t union all select id,name from " + table("s_test_event"))
            .where(query -> query.is("id", "helper-native").orderByAsc("name"))
            .fetchPaged().block(TIMEOUT);
        Assert.assertEquals(2, union.getTotal());
        Assert.assertEquals(Arrays.asList("Ename2", "main2"), union.getData().stream()
            .map(row -> row.getString("name").orElse(null)).collect(Collectors.toList()));
        passed("testNative：LEFT JOIN/UNION ALL、嵌套别名及动态参数", joined.getData() + "/" + union.getData());
    }

    @Test
    public void shouldMapTypedJoinAndNestedResult() {
        insertMain("typed", "main", 10);
        Assert.assertEquals(Integer.valueOf(1), events.insert(Record.newRecord().putValue("id", "typed")
            .putValue("name", "event").putValue("age", 10)).block(TIMEOUT));
        PagerResult<DefaultQueryHelperTest.TestInfo> result = helper.select(DefaultQueryHelperTest.TestInfo.class)
            .all("e2", DefaultQueryHelperTest.TestInfo::setEvent)
            .as("e2.name", DefaultQueryHelperTest.TestInfo::setE2Name).all(TestEntity.class).from(TestEntity.class)
            .leftJoin(EventTestEntity.class, join -> join.alias("e2")
                .is(EventTestEntity::getId, TestEntity::getId).nest()
                .is(EventTestEntity::getId, TestEntity::getId).is(EventTestEntity::getAge, 10).end())
            .where(query -> query.is(TestEntity::getId, "typed").nest()
                .is(TestEntity::getName, "missing").or().is("e2Name", "event").end())
            .orderByAsc(TestEntity::getAge).orderByDesc(EventTestEntity::getAge)
            .fetchPaged(0, 10).block(TIMEOUT);
        Assert.assertEquals(1, result.getTotal());
        DefaultQueryHelperTest.TestInfo row = result.getData().get(0);
        Assert.assertEquals("typed", row.getId());
        Assert.assertEquals("main", row.getName());
        Assert.assertEquals("event", row.getE2Name());
        Assert.assertNotNull(row.getEvent());
        Assert.assertEquals("typed", row.getEvent().getId());
        Assert.assertEquals("event", row.getEvent().getName());
        passed("test：类型化关联、嵌套条件及嵌套 DTO 映射", row);
    }

    @Test
    public void shouldRespectCustomFirstPageIndexForTypedAndNativeQueries() {
        // 官方用例过滤不到记录，rePaging(0) 会回到第一页，外部页码为 1。
        QueryParamEntity missing = QueryParamEntity.of("id", "testCustomFirstPageIndex");
        missing.setFirstPageIndex(1);
        missing.setPageIndex(2);
        PagerResult<DefaultQueryHelperTest.TestInfo> typedEmpty = helper.select(DefaultQueryHelperTest.TestInfo.class)
            .from(TestEntity.class).where(missing).fetchPaged().block(TIMEOUT);
        PagerResult<Record> nativeEmpty = helper.select("select * from " + table("s_test"))
            .where(missing).fetchPaged().block(TIMEOUT);
        Assert.assertEquals(0, typedEmpty.getTotal());
        Assert.assertEquals(1, typedEmpty.getPageIndex());
        Assert.assertTrue(typedEmpty.getData().isEmpty());
        Assert.assertEquals(0, nativeEmpty.getTotal());
        Assert.assertEquals(1, nativeEmpty.getPageIndex());
        Assert.assertTrue(nativeEmpty.getData().isEmpty());
        for (int i = 0; i < 3; i++) {
            insertMain("custom-" + i, "custom", i);
        }
        QueryParamEntity param = QueryParamEntity.of("name", "custom");
        param.setFirstPageIndex(1);
        param.setPageIndex(2);
        param.setPageSize(1);
        param.setOrderBy("age asc");
        PagerResult<DefaultQueryHelperTest.TestInfo> typed = helper.select(DefaultQueryHelperTest.TestInfo.class)
            .all(TestEntity.class).from(TestEntity.class).where(param).fetchPaged().block(TIMEOUT);
        PagerResult<Record> nativeResult = helper.select("select * from " + table("s_test"))
            .where(param).fetchPaged().block(TIMEOUT);
        Assert.assertEquals(3, typed.getTotal());
        Assert.assertEquals(2, typed.getPageIndex());
        Assert.assertEquals("custom-1", typed.getData().get(0).getId());
        Assert.assertEquals(3, nativeResult.getTotal());
        Assert.assertEquals(2, nativeResult.getPageIndex());
        Assert.assertEquals("custom-1", nativeResult.getData().get(0).getString("id").orElse(null));
        passed("testCustomFirstPageIndex：空结果回第 1 页，有数据时第 2 页取第二条", typed.getPageIndex() + "/custom-1");
    }
}
