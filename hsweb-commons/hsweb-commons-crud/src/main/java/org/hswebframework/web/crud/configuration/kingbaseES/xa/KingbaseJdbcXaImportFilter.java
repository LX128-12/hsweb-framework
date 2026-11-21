package org.hswebframework.web.crud.configuration.kingbaseES.xa;

import org.springframework.boot.autoconfigure.AutoConfigurationImportFilter;
import org.springframework.boot.autoconfigure.AutoConfigurationMetadata;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;

/** Selects the optional XA configuration without editing the upstream JDBC configuration. */
public class KingbaseJdbcXaImportFilter implements AutoConfigurationImportFilter, EnvironmentAware {
    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public boolean[] match(String[] names, AutoConfigurationMetadata metadata) {
        boolean enabled = environment.getProperty("easyorm.xa.enabled", Boolean.class, false);
        boolean[] matches = new boolean[names.length];
        for (int i = 0; i < names.length; i++) {
            matches[i] = !enabled || !"org.hswebframework.web.crud.configuration.JdbcSqlExecutorConfiguration".equals(names[i]);
            if (enabled && !environment.containsProperty("spring.r2dbc.url")
                && "org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration".equals(names[i])) {
                // JDBC-only XA must not try to create an unconfigured reactive connection factory.
                // Explicit user ConnectionFactory beans and reactive transaction configuration remain available.
                matches[i] = false;
            }
        }
        return matches;
    }
}
