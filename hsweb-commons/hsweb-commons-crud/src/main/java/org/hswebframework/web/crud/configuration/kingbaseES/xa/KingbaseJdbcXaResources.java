package org.hswebframework.web.crud.configuration.kingbaseES.xa;

import com.atomikos.jdbc.AtomikosDataSourceBean;
import org.hswebframework.ezorm.rdb.executor.SyncSqlExecutor;
import org.hswebframework.ezorm.rdb.executor.reactive.ReactiveSqlExecutor;
import org.hswebframework.ezorm.rdb.metadata.RDBDatabaseMetadata;
import org.hswebframework.ezorm.rdb.metadata.RDBTableMetadata;
import org.hswebframework.ezorm.rdb.mapping.jpa.JpaEntityTableMetadataParser;
import org.hswebframework.ezorm.rdb.operator.DatabaseOperator;
import org.hswebframework.ezorm.rdb.operator.DefaultDatabaseOperator;
import org.hswebframework.ezorm.rdb.xa.KingbaseXaJdbcExecutor;
import org.hswebframework.ezorm.rdb.xa.XADataSourceUtil;
import org.hswebframework.web.crud.configuration.EasyormProperties;
import org.hswebframework.web.crud.configuration.EasyormConfiguration;
import org.hswebframework.web.crud.configuration.TableMetadataCustomizer;
import org.hswebframework.web.api.crud.entity.EntityFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.util.Assert;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import java.sql.SQLException;

/** Each resource owns its pool, dialect, metadata and existing ORM synchronous executor. */
public final class KingbaseJdbcXaResources implements AutoCloseable {
    private final Map<String, Resource> resources = new LinkedHashMap<>();
    private final Map<String, String> entities = new LinkedHashMap<>();
    private final String defaultDatasource;
    private final ApplicationContext context;

    public KingbaseJdbcXaResources(KingbaseJdbcXaProperties properties, ApplicationContext context) {
        this.context = context;
        Assert.notEmpty(properties.getDatasources(), "easyorm.xa.datasources must not be empty");
        defaultDatasource = properties.getDefaultDatasource();
        Assert.isTrue(properties.getDatasources().containsKey(defaultDatasource),
            "easyorm.xa.default-datasource must name a configured XA resource");
        try {
            properties.getDatasources().forEach((name, config) -> {
                Assert.hasText(name, "XA resource name must not be blank");
                Assert.hasText(config.getSchema(), "XA schema must not be blank");
                Assert.isTrue(config.getDialect() != null && config.getDialect().matches("kingbase-(mysql|oracle|sqlserver)"),
                    "Each XA resource requires a Kingbase dialect");
                EasyormProperties easyorm = new EasyormProperties();
                easyorm.setDefaultSchema(config.getSchema());
                easyorm.setDialect(config.getDialect());
                RDBDatabaseMetadata metadata = easyorm.createDatabaseMetadata();
                AtomikosDataSourceBean pool = XADataSourceUtil.managed(name,
                    XADataSourceUtil.createKingbase(config.getUrl(), config.getUsername(), config.getPassword()),
                    config.getPoolSize());
                KingbaseXaJdbcExecutor executor = new KingbaseXaJdbcExecutor(pool);
                metadata.addFeature(executor);
                resources.put(name, new Resource(pool, executor, metadata));
                try {
                    pool.init();
                } catch (SQLException error) {
                    throw new IllegalStateException("Cannot initialize XA resource " + name, error);
                }
                for (String entity : config.getEntities()) {
                    Assert.hasText(entity, "XA entity name must not be blank");
                    Assert.isNull(entities.putIfAbsent(entity, name), "An entity must belong to only one XA resource: " + entity);
                }
            });
        } catch (RuntimeException | Error error) {
            close();
            throw error;
        }
    }

    public SyncSqlExecutor getExecutor(String name) {
        return resource(name).executor;
    }

    public DataSource getDataSource(String name) {
        return resource(name).pool;
    }

    SyncSqlExecutor defaultExecutor() {
        return getExecutor(defaultDatasource);
    }

    String datasourceFor(Class<?> entity) {
        return entities.getOrDefault(entity.getName(), defaultDatasource);
    }

    DatabaseOperator operatorFor(Class<?> entity) {
        return resource(datasourceFor(entity)).operator;
    }

    RDBTableMetadata tableFor(Class<?> entity) {
        Resource resource = resource(datasourceFor(entity));
        return resource.tables.computeIfAbsent(entity, type -> {
            // Reuse Framework's parser and customizers against this resource's own dialect.
            // Metadata contains builders/mappings bound to its table and cannot be shared across modes.
            JpaEntityTableMetadataParser parser = (JpaEntityTableMetadataParser)
                new EasyormConfiguration.EntityTableMetadataParserConfiguration().jpaEntityTableMetadataParser(
                    context, context.getBean(EntityFactory.class), context.getBeanProvider(TableMetadataCustomizer.class));
            parser.setDatabaseMetadata(resource.metadata);
            RDBTableMetadata table = parser.parseTableMetadata(type)
                .orElseThrow(() -> new IllegalArgumentException("No ORM metadata for XA entity " + type.getName()));
            context.getBean(RDBDatabaseMetadata.class).getFeatures().values().stream()
                .filter(feature -> !(feature instanceof SyncSqlExecutor) && !(feature instanceof ReactiveSqlExecutor))
                .forEach(resource.metadata::addFeature);
            resource.metadata.getCurrentSchema().addTable(table);
            return table;
        });
    }

    private Resource resource(String name) {
        Resource resource = resources.get(name);
        Assert.notNull(resource, "Unknown XA resource: " + name);
        return resource;
    }

    @Override
    public void close() {
        resources.values().forEach(resource -> resource.pool.close());
    }

    private static final class Resource {
        final AtomikosDataSourceBean pool;
        final KingbaseXaJdbcExecutor executor;
        final RDBDatabaseMetadata metadata;
        final DatabaseOperator operator;
        final Map<Class<?>, RDBTableMetadata> tables = new ConcurrentHashMap<>();

        Resource(AtomikosDataSourceBean pool, KingbaseXaJdbcExecutor executor, RDBDatabaseMetadata metadata) {
            this.pool = pool;
            this.executor = executor;
            this.metadata = metadata;
            operator = DefaultDatabaseOperator.of(metadata);
        }
    }
}
