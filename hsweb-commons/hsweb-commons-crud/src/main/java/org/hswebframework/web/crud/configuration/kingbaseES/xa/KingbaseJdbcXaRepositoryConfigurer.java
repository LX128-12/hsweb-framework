package org.hswebframework.web.crud.configuration.kingbaseES.xa;

import org.hswebframework.web.crud.configuration.SyncRepositoryFactoryBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;

/** Only changes optional JDBC XA wiring; repository and SQL execution implementations are reused. */
public final class KingbaseJdbcXaRepositoryConfigurer implements BeanPostProcessor {
    private final ObjectProvider<KingbaseJdbcXaResources> resources;

    public KingbaseJdbcXaRepositoryConfigurer(ObjectProvider<KingbaseJdbcXaResources> resources) {
        this.resources = resources;
    }

    @Override
    public Object postProcessBeforeInitialization(Object bean, String name) {
        if (bean instanceof SyncRepositoryFactoryBean<?, ?>) {
            SyncRepositoryFactoryBean<?, ?> factory = (SyncRepositoryFactoryBean<?, ?>) bean;
            KingbaseJdbcXaResources xa = resources.getObject();
            factory.setOperator(xa.operatorFor(factory.getEntityType()));
            factory.setResolver(xa::tableFor);
        }
        return bean;
    }
}
