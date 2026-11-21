package org.hswebframework.web.crud.configuration.kingbaseES;

import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.metadata.dialect.Dialect;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.mysql.KingbaseMysqlDialect;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.mysql.KingbaseMysqlSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;

/**
 * Exposes KingbaseES MySQL compatibility mode through the EasyORM dialect SPI.
 */
public class KingbaseMysqlDialectProvider implements DialectProvider {

    @Override
    public String name() {
        return "kingbase-mysql";
    }

    @Override
    public Dialect getDialect() {
        return new KingbaseMysqlDialect();
    }

    @Override
    public String getBindSymbol() {
        return "$";
    }

    @Override
    public RDBSchemaMetadata createSchema(String name) {
        return new KingbaseMysqlSchemaMetadata(name);
    }
}
