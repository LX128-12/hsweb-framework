package org.hswebframework.web.crud.configuration.kingbaseES;

import io.r2dbc.spi.ConnectionFactory;
import org.hswebframework.ezorm.rdb.executor.SqlRequests;
import org.hswebframework.ezorm.rdb.executor.reactive.ReactiveSqlExecutor;
import org.hswebframework.ezorm.rdb.executor.wrapper.ResultWrappers;
import org.hswebframework.ezorm.rdb.metadata.RDBDatabaseMetadata;
import org.hswebframework.ezorm.rdb.metadata.RDBTableMetadata;
import org.hswebframework.ezorm.rdb.operator.DatabaseOperator;
import org.hswebframework.ezorm.rdb.operator.dml.query.SortOrder;
import org.hswebframework.web.crud.sql.DefaultR2dbcExecutor;
import org.junit.After;
import org.junit.Assert;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.hswebframework.ezorm.rdb.executor.wrapper.ResultWrappers.lowerCase;

/**
 * Shared real-database regression coverage for the Kingbase R2DBC Boot path.
 * Credentials are read from system properties or environment variables only.
 */
public abstract class AbstractKingbaseR2dbcIntegrationTests {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private ConnectionFactory connectionFactory;

    @Autowired
    private ReactiveSqlExecutor executor;

    @Autowired
    private DatabaseOperator operator;

    @Autowired
    private RDBDatabaseMetadata databaseMetadata;

    @Autowired
    private TransactionalOperator transactionalOperator;

    private RDBTableMetadata table;

    private String tableName;

    protected abstract String mode();

    protected abstract String dialectId();

    @Before
    public void setUp() {
        Assume.assumeTrue(
            "Set the Kingbase " + mode() + " R2DBC password before enabling this suite",
            hasText(configuration("password"))
        );

        Assert.assertEquals(dialectId(), databaseMetadata.getDialect().getId());
        Assert.assertTrue(executor instanceof DefaultR2dbcExecutor);
        Assert.assertEquals("$", ((DefaultR2dbcExecutor) executor).getBindSymbol());

        tableName = "fw_kb_" + mode().substring(0, 1) + "_"
            + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        operator.ddl()
                .createOrAlter(tableName)
                .addColumn("id").varchar(32).primaryKey().commit()
                .addColumn("name").varchar(64).notNull().commit()
                .addColumn("position_no").integer().notNull().commit()
                .addColumn("nullable_text").varchar(64).commit()
                .addColumn("created_at").datetime().commit()
                .commit()
                .reactive()
                .block(TIMEOUT);

        table = databaseMetadata
            .getCurrentSchema()
            .getTable(tableName, false)
            .orElseThrow(() -> new AssertionError("EasyORM did not retain the created table metadata"));
    }

    @After
    public void tearDown() {
        if (table != null) {
            executor.execute(SqlRequests.of("drop table " + table.getFullName()))
                    .onErrorResume(error -> Mono.empty())
                    .block(TIMEOUT);
        }
    }

    @Test
    public void shouldCreateKingbaseConnectionFactoryForConfiguredMode() {
        Assert.assertEquals("KingbaseES", connectionFactory.getMetadata().getName());

        String databaseMode = Mono.usingWhen(
                Mono.from(connectionFactory.create()),
                connection -> Flux.from(connection.createStatement("show database_mode").execute())
                                  .flatMap(result -> result.map((row, metadata) -> row.get(0, String.class)))
                                  .single(),
                connection -> Mono.from(connection.close())
            )
            .map(value -> value.toLowerCase(Locale.ROOT))
            .block(TIMEOUT);

        Assert.assertEquals(mode(), databaseMode);
    }

    @Test
    public void shouldExecuteDdlCrudBatchPagingNullAndTimeWithDollarBinding() {
        Integer bound = executor.update(
                "insert into " + table.getFullName() + " (id, name, position_no) values (?, ?, ?)",
                "bound", "from-executor", -1
            )
            .block(TIMEOUT);
        Assert.assertEquals(Integer.valueOf(1), bound);

        Map<String, Object> parameterRow = executor.select(
                SqlRequests.of(
                    "select id, name from " + table.getFullName() + " where id = ?",
                    "bound"
                ),
                lowerCase(ResultWrappers.map())
            )
            .single()
            .block(TIMEOUT);
        Assert.assertEquals("from-executor", parameterRow.get("name"));

        executor.update("delete from " + table.getFullName() + " where id = ?", "bound")
                .block(TIMEOUT);

        LocalDateTime createdAt = LocalDateTime.of(2026, 7, 27, 10, 30, 15);
        Integer inserted = operator.dml()
                                   .insert(tableName)
                                   .columns("id", "name", "position_no", "nullable_text", "created_at")
                                   .values("one", "before", 1, null, createdAt)
                                   .values("two", "second", 2, "not-null", createdAt.plusSeconds(1))
                                   .execute()
                                   .reactive()
                                   .block(TIMEOUT);
        Assert.assertEquals(Integer.valueOf(2), inserted);

        Integer updated = operator.dml()
                                  .update(tableName)
                                  .set("name", "after")
                                  .where(where -> where.is("id", "one"))
                                  .execute()
                                  .reactive()
                                  .block(TIMEOUT);
        Assert.assertEquals(Integer.valueOf(1), updated);

        Map<String, Object> row = operator.dml()
                                           .query(tableName)
                                           .select("id", "name", "nullable_text", "created_at")
                                           .where(where -> where.is("id", "one"))
                                           .fetch(lowerCase(ResultWrappers.map()))
                                           .reactive()
                                           .single()
                                           .block(TIMEOUT);
        Assert.assertEquals("after", row.get("name"));
        Assert.assertNull(row.get("nullable_text"));
        Assert.assertEquals(createdAt, localDateTime(row.get("created_at")));

        for (int i = 3; i <= 12; i++) {
            Integer batchInserted = operator.dml()
                                              .insert(tableName)
                                              .columns("id", "name", "position_no")
                                              .values("batch-" + i, "batch", i)
                                              .execute()
                                              .reactive()
                                              .block(TIMEOUT);
            Assert.assertEquals(Integer.valueOf(1), batchInserted);
        }

        List<Map<String, Object>> page = operator.dml()
                                                 .query(tableName)
                                                 .select("id", "position_no")
                                                 .orderBy(SortOrder.asc("position_no"))
                                                 .paging(1, 3)
                                                 .fetch(lowerCase(ResultWrappers.map()))
                                                 .reactive()
                                                 .collectList()
                                                 .block(TIMEOUT);
        Assert.assertNotNull(page);
        Assert.assertEquals(3, page.size());
        Assert.assertEquals(4, ((Number) page.get(0).get("position_no")).intValue());

        Integer deleted = operator.dml()
                                  .delete(tableName)
                                  .where(where -> where.is("id", "two"))
                                  .execute()
                                  .reactive()
                                  .block(TIMEOUT);
        Assert.assertEquals(Integer.valueOf(1), deleted);
    }

    @Test
    public void shouldRollbackWithSpringR2dbcTransactionManager() {
        transactionalOperator.transactional(
                executor.update(
                        "insert into " + table.getFullName() + " (id, name, position_no) values (?, ?, ?)",
                        "rollback", "rollback", 99
                    )
                    .then(Mono.error(new ExpectedRollbackException()))
            )
            .onErrorResume(ExpectedRollbackException.class, ignore -> Mono.empty())
            .block(TIMEOUT);

        Long count = executor.select(
                SqlRequests.of(
                    "select count(1) as total from " + table.getFullName() + " where id = ?",
                    "rollback"
                ),
                lowerCase(ResultWrappers.map())
            )
            .single()
            .map(row -> ((Number) row.get("total")).longValue())
            .block(TIMEOUT);
        Assert.assertEquals(Long.valueOf(0), count);
    }

    private String configuration(String name) {
        String property = "kingbase." + mode() + ".r2dbc." + name;
        String value = System.getProperty(property);
        if (!hasText(value)) {
            value = System.getenv(("KINGBASE_" + mode() + "_R2DBC_" + name)
                                      .toUpperCase(Locale.ROOT)
                                      .replace('.', '_'));
        }
        return value;
    }

    private static LocalDateTime localDateTime(Object value) {
        Assert.assertNotNull("The R2DBC driver returned a null timestamp", value);
        if (value instanceof LocalDateTime) {
            return (LocalDateTime) value;
        }
        if (value instanceof OffsetDateTime) {
            return ((OffsetDateTime) value).toLocalDateTime();
        }
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toLocalDateTime();
        }
        if (value instanceof Date) {
            return new Timestamp(((Date) value).getTime()).toLocalDateTime();
        }
        throw new AssertionError("Unsupported R2DBC timestamp type: " + value.getClass().getName());
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static final class ExpectedRollbackException extends RuntimeException {
    }
}
