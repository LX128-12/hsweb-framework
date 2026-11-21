# hsweb-framework 5.0.1 KingbaseES 适配

迁移基线：官方 `5.0.1` 标签（`97f7cb7d9`），分支 `kingbase-compatibility-5.0.1`。
来源为独立的 `hsweb-framework` 仓库当前适配代码；迁移过程未修改来源仓库。
框架及各子模块版本保持 `5.0.1`，ORM 依赖使用包含三种模式适配的 `4.2.3-SNAPSHOT`。

## 目录与配置

仅将原来存在的 `kingbase` 目录及对应包名改为 `kingbaseES`：

- CRUD 生产代码：`configuration/kingbaseES`。
- CRUD 配置与接入测试：`configuration/kingbaseES`，测试实体仍位于其 `fixture` 子包。
- 数据字典测试：`dictionary/service/kingbaseES`。
- 用户权限测试：`authorization/defaults/service/kingbaseES`。

原有 `events`、`query`、`service`、`web` 测试继续保留在各自目录，
仅同步其对上述包的引用。测试代码均位于对应模块的 `src/test/java`。

迁移的 5 个生产类为 MySQL、Oracle、SQL Server 方言 Provider，
Spring Data R2DBC 方言 Provider 及绑定符 Provider。
JDK SPI 服务文件、`spring.factories` 及测试实体扫描路径已同步到新包名。

配置名不随 Java 包名更改：

| 模式 | easyorm.dialect | 测试数据库 URL |
|---|---|---|
| MySQL | kingbase-mysql | r2dbc:kingbase://127.0.0.1:54321/test?mode=mysql |
| Oracle | kingbase-oracle | r2dbc:kingbase://127.0.0.1:54322/test?mode=oracle |
| SQL Server | kingbase-sqlserver | r2dbc:kingbase://127.0.0.1:54323/test?mode=sqlserver |

## 迁移边界

生产代码仅迁移已有 Provider、注册配置以及原有 WebFlux / MVC 的 ORM 重复键异常处理。
后者是在 `CommonErrorControllerAdvice`、`CommonWebMvcErrorControllerAdvice` 中各增加
一个原有适配方法，统一返回 HTTP 400 / `duplicate_key`。
未迁移 5.0.1 标签之后的公共查询、事务、连接管理及业务实现变更。

构建配置迁移了 Kingbase R2DBC 驱动 Profile、相关测试依赖及 JUnit 4 测试执行配置。
未执行框架 `install` 或 `deploy`，也未改动来源仓库及其构建结果。

## 验证命令

在本仓库根目录运行；先将当前 `hsweb-easy-orm` 的 `4.2.3-SNAPSHOT` 安装到本地 Maven 仓库。

```bash
mvn -o -B \
  -pl hsweb-commons/hsweb-commons-crud,hsweb-system/hsweb-system-dictionary,hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default \
  -am '-Dtest=Kingbase*ProviderTest,EasyOrmDuplicateKeyExceptionControllerAdviceTest' \
  -Dsurefire.failIfNoSpecifiedTests=false -DfailIfNoTests=false test
```

设置 `KINGBASE_MYSQL_R2DBC_PASSWORD`、`KINGBASE_ORACLE_R2DBC_PASSWORD`、
`KINGBASE_SQLSERVER_R2DBC_PASSWORD` 后，执行三模式接入和实体业务验证，
并验证改包后的 SQL Server 用户权限、数据字典测试：

```bash
mvn -o -B \
  -pl hsweb-commons/hsweb-commons-crud,hsweb-system/hsweb-system-dictionary,hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default \
  -am \
  '-Dtest=Kingbase*R2dbcIntegrationTests,Kingbase*FrameworkIntegrationTests,KingbaseSqlServerAuthorizationIntegrationTests,KingbaseSqlServerDictionaryIntegrationTests' \
  -Dsurefire.failIfNoSpecifiedTests=false -DfailIfNoTests=false \
  -Dkingbase.mysql.r2dbc.integration=true \
  -Dkingbase.oracle.r2dbc.integration=true \
  -Dkingbase.sqlserver.r2dbc.integration=true -Duser.timezone=Asia/Shanghai test
```

集成测试默认关闭，启用后使用随机命名的测试表或独立 Schema，结束时清理。
上述命令不执行迁移过来的所有测试：QueryHelper、树形服务、实体事件及 MySQL
小数秒专项用例已迁移并参与编译，需另行选取对应测试类执行。

公共 `QueryAnalyzerImpl` 保持 5.0.1 源码，SQL Server 模式 QueryHelper
对包含 `[]` 标识符的原生 SQL 的解析限制仍保留，相关复现测试也已迁移。

## 本次验证结果

2026-11-12，迁移后实际运行 13 个测试类，共 47 项，全部通过，失败、错误和跳过均为 0。
已逐类核对本仓库 Surefire XML 与日志，不使用来源仓库的历史测试结果。

| 范围 | 数量 | 结果 |
|---|---:|---|
| SPI 注册、方言配置、协议绑定及 WebFlux / MVC 重复键响应单元测试 | 9 | 通过 |
| MySQL、Oracle、SQL Server 三模式实库接入、DDL / CRUD、分页及事务回滚 | 9 | 通过 |
| 三模式框架自动建表、结构升级、实体操作、Service 事务及真实 HTTP 异常响应 | 18 | 通过 |
| 改包后的 SQL Server 用户权限与认证授权 | 7 | 通过 |
| 改包后的 SQL Server 数据字典 | 4 | 通过 |

结果文件：

- `/tmp/hsweb-framework-5.0.1-kingbaseES-unit.log`：9 项，构建成功。
- `/tmp/hsweb-framework-5.0.1-kingbaseES-integration.log`：38 项，构建成功。
- `/tmp/hsweb-framework-5.0.1-kingbaseES-results.json`：测试类、统计及报告路径。

另已核对迁移的 45 个 Java 文件：与来源相比仅调整 `kingbase` 包段及其引用，
没有混入 5.0.1 之后的公共实现；原有两个重复键异常处理方法按原适配增量迁移。
