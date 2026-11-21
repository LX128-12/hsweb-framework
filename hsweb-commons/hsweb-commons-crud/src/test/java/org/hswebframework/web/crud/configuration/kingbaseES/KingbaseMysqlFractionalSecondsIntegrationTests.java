package org.hswebframework.web.crud.configuration.kingbaseES;

import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryProvider;
import io.r2dbc.spi.Parameters;
import io.r2dbc.spi.R2dbcType;
import org.hswebframework.ezorm.rdb.executor.SqlRequests;
import org.hswebframework.ezorm.rdb.executor.reactive.ReactiveSqlExecutor;
import org.hswebframework.ezorm.rdb.metadata.RDBTableMetadata;
import org.hswebframework.ezorm.rdb.operator.DatabaseOperator;
import org.hswebframework.web.crud.configuration.kingbaseES.fixture.KingbaseFrameworkEntity;
import org.junit.Assert;
import org.junit.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;

/** Strict fractional-second regression; opt in with kingbase.mysql.r2dbc.integration=true. */
public class KingbaseMysqlFractionalSecondsIntegrationTests extends KingbaseFrameworkTestSupport {
    @Override
    protected String mode() { return "mysql"; }

    @Override
    protected String defaultUrl() { return "r2dbc:kingbase://127.0.0.1:54321/test?mode=mysql"; }

    @Test
    public void shouldPreserveMillisecondsAcrossTypedAndTextBindings() {
        ConnectionFactory factory = context.getBean(ConnectionFactory.class);
        String driver = null;
        for (ConnectionFactoryProvider provider : ServiceLoader.load(ConnectionFactoryProvider.class)) {
            if ("kingbase".equals(provider.getDriver())) {
                driver = provider.getClass().getProtectionDomain().getCodeSource().getLocation().toString();
            }
        }
        Assert.assertNotNull("Kingbase SPI provider must be registered", driver);
        Assert.assertTrue("Expected the JitPack Kingbase driver: " + driver,
            driver.contains("/com/github/zz97523/r2dbc-kingbase/"));
        System.out.println("[小数秒驱动] " + driver);

        RDBTableMetadata table = context.getBean(DatabaseOperator.class).getMetadata().getCurrentSchema()
            .getTable("fw_kb_entity", false).orElseThrow(AssertionError::new);
        Integer precision = Mono.usingWhen(Mono.from(factory.create()), connection ->
            Flux.from(connection.createStatement("select datetime_precision from information_schema.columns"
                + " where table_schema = $1 and table_name = $2 and column_name = $3")
                .bind(0, schemaName).bind(1, table.getName()).bind(2, "created_at").execute())
                .concatMap(result -> result.map((row, metadata) -> row.get(0, Integer.class))).single(),
            connection -> Mono.from(connection.close())).block(TIMEOUT);
        Assert.assertEquals(Integer.valueOf(6), precision);
        System.out.println("[小数秒字段] DATETIME 精度=" + precision);

        String text = "2026-08-01 10:30:15.123";
        LocalDateTime expected = Timestamp.valueOf(text).toLocalDateTime();
        long expectedMillis = Timestamp.valueOf(expected).getTime();
        Map<String, String> ids = new LinkedHashMap<>();
        KingbaseFrameworkEntity date = entity("fractional-date", "fractional-date");
        date.setCreatedAt(new Date(expectedMillis));
        Assert.assertEquals(Integer.valueOf(1), service.insert(date).block(TIMEOUT));
        ids.put("Service Date 参数", date.getId());

        ReactiveSqlExecutor executor = context.getBean(ReactiveSqlExecutor.class);
        String update = "update " + table.getFullName() + " set "
            + table.getColumnNow("createdAt").getQuoteName() + " = ? where "
            + table.getColumnNow("id").getQuoteName() + " = ?";
        for (Map.Entry<String, Object> input : inputs(expected, text).entrySet()) {
            KingbaseFrameworkEntity row = entity("fractional-parameter", "fractional-" + ids.size());
            Assert.assertEquals(Integer.valueOf(1), service.insert(row).block(TIMEOUT));
            Assert.assertEquals(Integer.valueOf(1), executor.update(SqlRequests.of(update, input.getValue(), row.getId()))
                .block(TIMEOUT));
            ids.put(input.getKey(), row.getId());
        }
        KingbaseFrameworkEntity literal = entity("fractional-literal", "fractional-literal");
        Assert.assertEquals(Integer.valueOf(1), service.insert(literal).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(1), executor.update(SqlRequests.of("update " + table.getFullName()
            + " set " + table.getColumnNow("createdAt").getQuoteName() + " = '2026-08-01 10:30:15.123' where "
            + table.getColumnNow("id").getQuoteName() + " = ?", literal.getId())).block(TIMEOUT));
        ids.put("SQL 字面量", literal.getId());

        DateTimeFormatter format = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss.SSSSSS");
        List<String> failures = new ArrayList<>();
        // Gather every result before asserting so one failed binding cannot hide the controls.
        for (Map.Entry<String, String> input : ids.entrySet()) {
            String stored = Mono.usingWhen(Mono.from(factory.create()), connection ->
                Flux.from(connection.createStatement("select cast(" + table.getColumnNow("createdAt").getQuoteName()
                    + " as varchar(40)) as stored_text from " + table.getFullName() + " where "
                    + table.getColumnNow("id").getQuoteName() + " = $1").bind(0, input.getValue()).execute())
                    .concatMap(result -> result.map((row, metadata) -> row.get("stored_text", String.class))).single(),
                connection -> Mono.from(connection.close())).block(TIMEOUT);
            Assert.assertNotNull(stored);
            LocalDateTime actual = Timestamp.valueOf(stored).toLocalDateTime();
            Date mapped = service.findById(input.getValue()).block(TIMEOUT).getCreatedAt();
            Assert.assertNotNull(mapped);
            boolean correct = expected.equals(actual) && expectedMillis == mapped.getTime();
            System.out.println("[小数秒对照] " + input.getKey() + "，输入=" + expected.format(format)
                + "，数据库文本=" + actual.format(format) + "，实体毫秒差=" + (mapped.getTime() - expectedMillis)
                + "，精度保留=" + correct);
            if (!correct) failures.add(input.getKey() + " -> " + actual.format(format));
        }
        Assert.assertTrue("Fractional seconds were lost: " + failures, failures.isEmpty());
        System.out.println("[小数秒验证通过] 四种写入方式均保留 123 毫秒");
    }

    private Map<String, Object> inputs(LocalDateTime dateTime, String text) {
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("执行器 LocalDateTime 参数", dateTime);
        inputs.put("执行器字符串参数", text);
        return inputs;
    }

    @Test
    public void shouldPreserveMillisecondsWithExplicitTimestampParameterType() {
        LocalDateTime expected = Timestamp.valueOf("2026-08-01 10:30:15.123").toLocalDateTime();
        KingbaseFrameworkEntity row = entity("explicit-timestamp", "explicit-timestamp");
        Assert.assertEquals(Integer.valueOf(1), service.insert(row).block(TIMEOUT));
        RDBTableMetadata table = context.getBean(DatabaseOperator.class).getMetadata().getCurrentSchema()
            .getTable("fw_kb_entity", false).orElseThrow(AssertionError::new);
        Assert.assertEquals(Integer.valueOf(1), context.getBean(ReactiveSqlExecutor.class).update(SqlRequests.of(
            "update " + table.getFullName() + " set " + table.getColumnNow("createdAt").getQuoteName()
                + " = ? where " + table.getColumnNow("id").getQuoteName() + " = ?",
            Parameters.in(R2dbcType.TIMESTAMP, expected), row.getId())).block(TIMEOUT));
        ConnectionFactory factory = context.getBean(ConnectionFactory.class);
        String stored = Mono.usingWhen(Mono.from(factory.create()), connection ->
            Flux.from(connection.createStatement("select cast(" + table.getColumnNow("createdAt").getQuoteName()
                + " as varchar(40)) as stored_text from " + table.getFullName() + " where "
                + table.getColumnNow("id").getQuoteName() + " = $1").bind(0, row.getId()).execute())
                .concatMap(result -> result.map((value, metadata) -> value.get("stored_text", String.class))).single(),
            connection -> Mono.from(connection.close())).block(TIMEOUT);
        Assert.assertNotNull(stored);
        Assert.assertEquals(expected, Timestamp.valueOf(stored).toLocalDateTime());
        Assert.assertEquals(Timestamp.valueOf(expected).getTime(), service.findById(row.getId()).block(TIMEOUT)
            .getCreatedAt().getTime());
        System.out.println("[显式参数类型对照通过] R2dbcType.TIMESTAMP/OID 1114，目标 DATETIME(6)，数据库文本="
            + stored + "，实体回读保留 123 毫秒；未修改驱动或生产绑定逻辑");
    }
}
