package org.hswebframework.web.crud.configuration.kingbase;

import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.metadata.dialect.Dialect;
import org.hswebframework.ezorm.rdb.supports.kingbase.mssql.KingbaseMssqlDialect;
import org.hswebframework.ezorm.rdb.supports.kingbase.mssql.KingbaseMssqlSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;

public class KingbaseSqlServerDialectProvider implements DialectProvider {

    @Override
    public String name() {
        return "kingbase-sqlserver";
    }

    @Override
    public Dialect getDialect() {
        return new KingbaseMssqlDialect();
    }

    @Override
    public String getBindSymbol() {
        return "@arg";
    }

    @Override
    public RDBSchemaMetadata createSchema(String name) {
        return new KingbaseMssqlSchemaMetadata(name);
    }
}
