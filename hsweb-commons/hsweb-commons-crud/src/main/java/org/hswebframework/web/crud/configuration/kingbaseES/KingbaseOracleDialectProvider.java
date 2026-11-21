package org.hswebframework.web.crud.configuration.kingbaseES;

import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.metadata.dialect.Dialect;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.oracle.KingbaseOracleDialect;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.oracle.KingbaseOracleSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;

/**
 * Exposes KingbaseES Oracle compatibility mode through the EasyORM dialect SPI.
 */
public class KingbaseOracleDialectProvider implements DialectProvider {

    @Override
    public String name() {
        return "kingbase-oracle";
    }

    @Override
    public Dialect getDialect() {
        return new KingbaseOracleDialect();
    }

    @Override
    public String getBindSymbol() {
        return "$";
    }

    @Override
    public String getValidationSql() {
        return "select 1 from dual";
    }

    @Override
    public RDBSchemaMetadata createSchema(String name) {
        return new KingbaseOracleSchemaMetadata(name);
    }
}
