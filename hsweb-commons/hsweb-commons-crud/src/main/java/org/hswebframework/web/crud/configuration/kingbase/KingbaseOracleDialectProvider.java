package org.hswebframework.web.crud.configuration.kingbase;

import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.metadata.dialect.Dialect;
import org.hswebframework.ezorm.rdb.supports.kingbase.oracle.KingbaseOracleDialect;
import org.hswebframework.ezorm.rdb.supports.kingbase.oracle.KingbaseOracleSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;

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
        return "?";
    }

    @Override
    public RDBSchemaMetadata createSchema(String name) {
        return new KingbaseOracleSchemaMetadata(name);
    }
}
