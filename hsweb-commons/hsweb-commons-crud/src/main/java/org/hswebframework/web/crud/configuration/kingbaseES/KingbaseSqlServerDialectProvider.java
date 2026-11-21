package org.hswebframework.web.crud.configuration.kingbaseES;

import org.hswebframework.ezorm.rdb.metadata.RDBSchemaMetadata;
import org.hswebframework.ezorm.rdb.metadata.dialect.Dialect;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.mssql.KingbaseSqlServerDialect;
import org.hswebframework.ezorm.rdb.supports.kingbaseES.mssql.KingbaseSqlServerSchemaMetadata;
import org.hswebframework.web.crud.configuration.DialectProvider;

/**
 * Exposes KingbaseES SQL Server compatibility mode through the EasyORM dialect SPI.
 */
public class KingbaseSqlServerDialectProvider implements DialectProvider {

    @Override
    public String name() {
        return "kingbase-sqlserver";
    }

    @Override
    public Dialect getDialect() {
        return new KingbaseSqlServerDialect();
    }

    @Override
    public String getBindSymbol() {
        return "$";
    }

    @Override
    public RDBSchemaMetadata createSchema(String name) {
        return new KingbaseSqlServerSchemaMetadata(name);
    }
}
