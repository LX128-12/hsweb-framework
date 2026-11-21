package org.hswebframework.web.crud.configuration.kingbaseES.xa;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@ConfigurationProperties("easyorm.xa")
public class KingbaseJdbcXaProperties {
    private boolean enabled;
    private String transactionManagerId = "hsweb-kingbase-xa";
    private String logDirectory = "./data/kingbase-xa";
    private String defaultDatasource;
    private Map<String, Resource> datasources = new LinkedHashMap<>();

    @Getter
    @Setter
    public static class Resource {
        private String url;
        private String username;
        private String password;
        private String dialect;
        private String schema = "public";
        private int poolSize = 2;
        /** Fully qualified entity names; unmapped synchronous entities use the default resource. */
        private List<String> entities = new ArrayList<>();
    }
}
