package org.hswebframework.web.crud.configuration.kingbaseES;

import org.hswebframework.ezorm.rdb.metadata.DataType;
import org.hswebframework.ezorm.rdb.metadata.RDBColumnMetadata;
import org.hswebframework.ezorm.rdb.metadata.RDBTableMetadata;
import org.hswebframework.web.crud.annotation.EnableEasyormRepository;
import org.hswebframework.web.crud.configuration.TableMetadataCustomizer;
import org.hswebframework.web.crud.configuration.kingbaseES.fixture.KingbaseFrameworkEntity;
import org.hswebframework.web.crud.configuration.kingbaseES.fixture.KingbaseFrameworkService;
import org.hswebframework.web.crud.events.KingbaseTestEntityListener;
import org.hswebframework.web.crud.service.TestTreeSortEntityService;
import org.hswebframework.web.crud.service.TestTreeChildTermBuilder;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.beans.PropertyDescriptor;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.sql.JDBCType;
import java.util.Set;

@TestConfiguration(proxyBeanMethods = false)
@EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
@EnableEasyormRepository("org.hswebframework.web.crud.configuration.kingbaseES.fixture")
public class KingbaseFrameworkTestConfiguration {
    @Bean
    public TestTreeSortEntityService kingbaseTreeSortEntityService() {
        return new TestTreeSortEntityService();
    }

    @Bean
    public TestTreeChildTermBuilder kingbaseTreeChildTermBuilder() {
        return new TestTreeChildTermBuilder();
    }

    @Bean
    public KingbaseTestEntityListener kingbaseTestEntityListener() {
        return new KingbaseTestEntityListener();
    }

    @Bean
    public KingbaseFrameworkService kingbaseFrameworkService() {
        return new KingbaseFrameworkService();
    }

    @RestController
    @TestComponent
    public static class EntityController {
        private final KingbaseFrameworkService service;

        public EntityController(KingbaseFrameworkService service) {
            this.service = service;
        }

        @PostMapping("/kingbase-test/entities")
        public Mono<Integer> insert(@RequestBody KingbaseFrameworkEntity entity) {
            return service.insert(entity);
        }
    }

    @Bean
    public TableMetadataCustomizer kingbaseTestMetadataCustomizer(Environment environment) {
        return new TableMetadataCustomizer() {
            @Override
            public void customColumn(Class<?> type, PropertyDescriptor descriptor, Field field,
                                     Set<Annotation> annotations, RDBColumnMetadata column) {
                if (type == KingbaseFrameworkEntity.class && "name".equals(column.getName())
                    && environment.getProperty("kingbase.test.evolved", Boolean.class, false)) {
                    column.setLength(128);
                }
            }

            @Override
            public void customTable(Class<?> type, RDBTableMetadata table) {
                if (type != KingbaseFrameworkEntity.class) {
                    return;
                }
                RDBColumnMetadata extension = table.newColumn();
                extension.setName("ext_name");
                extension.setAlias("extName");
                extension.setLength(64);
                extension.setType(DataType.jdbc(JDBCType.VARCHAR, String.class));
                table.addColumn(extension);
                if (environment.getProperty("kingbase.test.evolved", Boolean.class, false)) {
                    RDBColumnMetadata added = table.newColumn();
                    added.setName("added_note");
                    added.setLength(64);
                    added.setType(DataType.jdbc(JDBCType.VARCHAR, String.class));
                    table.addColumn(added);
                }
            }
        };
    }
}
