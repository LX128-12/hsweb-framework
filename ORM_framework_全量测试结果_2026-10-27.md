# ORM 与 framework 全量测试结果

状态：执行结束。

开始时间：2026-10-27T15:29:04.867483+08:00。本轮按要求不修复业务逻辑、公共枚举解码或驱动，仅执行测试并记录结果。

## 执行范围与命令

分别在 hsweb-easy-orm、hsweb-framework 根目录执行完整 Maven test，未用 -Dtest 筛选。Kingbase MySQL、Oracle 实库开关均开启；密码由环境变量 KINGBASE_MYSQL_R2DBC_PASSWORD、KINGBASE_ORACLE_R2DBC_PASSWORD 提供。

```bash
mvn -o -B --fail-never \
  -Dkingbase.mysql.r2dbc.integration=true \
  -Dkingbase.oracle.r2dbc.integration=true \
  -Duser.timezone=Asia/Shanghai test
```

Kingbase 驱动 Profile 默认激活，使用已下载的 JitPack main-SNAPSHOT（提交 be49b83f35063d0266ca335333a0f518b112cc23）。-o 仅表示 Maven 使用本地已解析依赖；--fail-never 用于遇到失败后继续尝试后续模块，不忽略 XML 中的失败，也不以进程退出码 0 判断测试通过。

### 补足测试发现范围

ORM 使用的 Surefire 2.12.4 默认未发现以 Tests 结尾的类，因此另外执行以下命令，补跑原生响应式类和两个模式的 Kingbase 实库测试入口；补跑结果与第一轮按测试类合并，不重复累计旧报告。

```bash
mvn -o -B --fail-never -pl hsweb-easy-orm-rdb \
  '-Dtest=*Tests' \
  -Dkingbase.mysql.r2dbc.integration=true \
  -Dkingbase.oracle.r2dbc.integration=true \
  -Duser.timezone=Asia/Shanghai test
```

framework 当前 Surefire 配置使用 JUnit 4 provider，另有 7 个使用 JUnit 5 @Test 的官方测试类未被发现。因此使用本地已缓存的 JUnit Platform Launcher 1.11.4、各模块真实测试 classpath 和本次 reactor 编译产物，在独立 JVM 中补跑这 7 个类，共 63 项：62 项通过、1 项错误。没有修改 POM、生产代码或原测试；临时启动器及执行日志位于本轮日志目录，JUnit 5 XML 写入对应模块的 target/surefire-reports 并纳入下表。

## 本轮实际报告统计

只统计本轮开始后生成的 Surefire XML，排除先前运行留下的旧报告。跳过不计为通过。

| 项目 | 执行数 | 通过 | 断言失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|---:|
| hsweb-easy-orm | 441 | 222 | 0 | 217 | 2 |
| hsweb-framework | 404 | 389 | 2 | 9 | 4 |

### Kingbase 命名测试

此处按测试类全名含 kingbase 单独统计，包含相关单元及实库用例；不能将这里的全部用例都称为实库测试。

| 项目 | 执行数 | 通过 | 断言失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|---:|
| hsweb-easy-orm | 73 | 73 | 0 | 0 | 0 |
| hsweb-framework | 96 | 95 | 1 | 0 | 0 |

## 已观察到的失败与环境问题

- **已知驱动时间精度问题：**默认 LocalDateTime/Date 绑定仍丢失毫秒；显式 TIMESTAMP 参数对照保留毫秒。本轮未修复。
- **原生数据库测试容器不可用：**ORM 当前 Testcontainers 为 1.17.1，使用 Docker API 1.32；本机 Docker 29.1.3 最低支持 API 1.44，返回 client version 1.32 is too old。因此相关原生数据库测试未能正常建立测试容器。SQL Server 提供者在容器启动失败后仍尝试连接，产生重复连接等待。该环境失败不能作为原生数据库功能或 Kingbase 适配失败的证据。
- **Redis 官方测试认证失败：**RedisReactiveCacheManagerTest 返回 NOAUTH，当前服务要求认证而官方测试没有提供对应认证配置。原有 Redis 测试由此次完整测试命令执行，没有恢复此前删除的 Kingbase 缓存专项测试或缓存 POM 依赖。
- **数据源切换测试断言失败：**DefaultSwitcherTest 预期 null，实际为 test。仅记录，未修改。
- **授权模块原有测试启动冲突：**部分原有测试同时注册 defaultReactiveUserService 与 reactiveUserService，发生 NoUniqueBeanDefinitionException，后续同配置测试受 ApplicationContext 失败阈值影响。新增 Kingbase 用户权限测试的结果单独统计。上述非 Kingbase 测试失败尚未与未修改的官方基线做同环境复核，不直接断言由本轮适配新增。

- **权限控制器原有测试缺少 Bean：**WebFluxPermissionControllerTest 缺少 EntityFactory，测试上下文未启动。
- **JUnit 5 授权测试错误：**SimpleAuthenticationTest.testNullAttributes() 出现 NullPointerException（Map 参数为 null）。仅记录，未修复业务逻辑。

## 各模块统计

| 项目/模块 | 执行数 | 通过 | 断言失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|---:|
| hsweb-easy-orm/hsweb-easy-orm-core | 20 | 20 | 0 | 0 | 0 |
| hsweb-easy-orm/hsweb-easy-orm-rdb | 421 | 202 | 0 | 217 | 2 |
| hsweb-framework/hsweb-starter | 10 | 10 | 0 | 0 | 0 |
| hsweb-framework/hsweb-core | 63 | 63 | 0 | 0 | 0 |
| hsweb-framework/hsweb-authorization/hsweb-authorization-api | 59 | 57 | 0 | 1 | 1 |
| hsweb-framework/hsweb-authorization/hsweb-authorization-basic | 4 | 4 | 0 | 0 | 0 |
| hsweb-framework/hsweb-authorization/hsweb-authorization-oauth2 | 16 | 14 | 0 | 0 | 2 |
| hsweb-framework/hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default | 21 | 14 | 0 | 7 | 0 |
| hsweb-framework/hsweb-system/hsweb-system-authorization/hsweb-system-authorization-oauth2 | 2 | 2 | 0 | 0 | 0 |
| hsweb-framework/hsweb-system/hsweb-system-file | 8 | 8 | 0 | 0 | 0 |
| hsweb-framework/hsweb-system/hsweb-system-dictionary | 11 | 11 | 0 | 0 | 0 |
| hsweb-framework/hsweb-datasource/hsweb-datasource-api | 3 | 2 | 1 | 0 | 0 |
| hsweb-framework/hsweb-commons/hsweb-commons-crud | 177 | 175 | 1 | 0 | 1 |
| hsweb-framework/hsweb-commons/hsweb-commons-api | 27 | 27 | 0 | 0 | 0 |
| hsweb-framework/hsweb-concurrent/hsweb-concurrent-cache | 3 | 2 | 0 | 1 | 0 |

## 失败测试类

按测试类汇总，原因摘自本轮报告；相同初始化失败会影响多个用例。

| 测试类 | 失败/错误数 | 原因摘要 |
|---|---:|---|
| org.hswebframework.ezorm.rdb.executor.reactive.r2dbc.R2dbcReactiveSqlExecutorTest | 2 | java.net.ConnectException: finishConnect(..) failed: 连接被拒绝 |
| org.hswebframework.ezorm.rdb.supports.mssql.MSSQLBasic2Test | 9 | The TCP/IP connection to the host 127.0.0.1, port 1433 has failed. Error: "连接被拒绝. Verify the connection properties. Make sure that an instance of SQL Server is running on the host and accepting TCP/IP connections at the port. Make sure that TCP connections to the port are not blocked by a firewall." |
| org.hswebframework.ezorm.rdb.supports.mssql.MSSQLBasicTest | 9 | The TCP/IP connection to the host 127.0.0.1, port 1433 has failed. Error: "连接被拒绝. Verify the connection properties. Make sure that an instance of SQL Server is running on the host and accepting TCP/IP connections at the port. Make sure that TCP connections to the port are not blocked by a firewall." |
| org.hswebframework.ezorm.rdb.supports.mssql.MSSQLReactiveTests | 12 | java.net.ConnectException: finishConnect(..) failed: 连接被拒绝 |
| org.hswebframework.ezorm.rdb.supports.mssql.MSSQLTableMetaParserTest | 1 | The TCP/IP connection to the host 127.0.0.1, port 1433 has failed. Error: "连接被拒绝. Verify the connection properties. Make sure that an instance of SQL Server is running on the host and accepting TCP/IP connections at the port. Make sure that TCP connections to the port are not blocked by a firewall." |
| org.hswebframework.ezorm.rdb.supports.mysql.Mysql57BasicTest | 18 | java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration |
| org.hswebframework.ezorm.rdb.supports.mysql.Mysql8BasicTest | 18 | java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration |
| org.hswebframework.ezorm.rdb.supports.mysql.MysqlIndexMetadataParserTest | 1 | java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration [in thread "main"] |
| org.hswebframework.ezorm.rdb.supports.mysql.MysqlReactiveTests | 26 | java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration |
| org.hswebframework.ezorm.rdb.supports.mysql.MysqlTableMetaParserTest | 1 | java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration [in thread "main"] |
| org.hswebframework.ezorm.rdb.supports.oracle.OracleBasicTest | 18 | java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration |
| org.hswebframework.ezorm.rdb.supports.oracle.OracleIndexMetadataParserTest | 1 | java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration [in thread "main"] |
| org.hswebframework.ezorm.rdb.supports.oracle.OracleReactiveTests | 24 | java.lang.IllegalStateException: Could not find a valid Docker environment. Please see logs and check configuration |
| org.hswebframework.ezorm.rdb.supports.oracle.OracleTableMetaParserTest | 3 | java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration [in thread "main"] |
| org.hswebframework.ezorm.rdb.supports.postgres.ErrorTests | 1 | java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration [in thread "main"] |
| org.hswebframework.ezorm.rdb.supports.postgres.Postgresql12ReactiveTests | 26 | java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration |
| org.hswebframework.ezorm.rdb.supports.postgres.PostgresqlBasicTest | 18 | java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration [in thread "main"] |
| org.hswebframework.ezorm.rdb.supports.postgres.PostgresqlIndexMetadataParserTest | 1 | java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration [in thread "main"] |
| org.hswebframework.ezorm.rdb.supports.postgres.PostgresqlReactiveTests | 26 | java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration |
| org.hswebframework.ezorm.rdb.supports.postgres.PostgresqlTableMetaParserTest | 2 | java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: Previous attempts to find a Docker environment failed. Will not retry. Please see logs and check configuration [in thread "main"] |
| org.hswebframework.web.authorization.simple.SimpleAuthenticationTest | 1 | Cannot invoke "java.util.Map.size()" because "m" is null |
| org.hswebframework.web.cache.RedisReactiveCacheManagerTest | 1 | io.lettuce.core.RedisCommandExecutionException: NOAUTH HELLO must be called with the client already authenticated, otherwise the HELLO AUTH <user> <pass> option can be used to authenticate the client and select the RESP protocol version at the same time |
| org.hswebframework.web.crud.configuration.kingbase.KingbaseMysqlFractionalSecondsIntegrationTests | 1 | Fractional seconds were lost: [Service Date 参数 -> 2026-08-01 10:30:15.000000, 执行器 LocalDateTime 参数 -> 2026-08-01 10:30:15.000000] |
| org.hswebframework.web.datasource.switcher.DefaultSwitcherTest | 1 | expected:<null> but was:<test> |
| org.hswebframework.web.system.authorization.defaults.service.DefaultDimensionUserServiceTest | 3 | org.springframework.beans.factory.NoUniqueBeanDefinitionException: No qualifying bean of type 'org.hswebframework.web.system.authorization.api.service.reactive.ReactiveUserService' available: expected single matching bean but found 2: defaultReactiveUserService,reactiveUserService |
| org.hswebframework.web.system.authorization.defaults.service.reactive.DefaultReactiveAuthenticationManagerTest | 1 | ApplicationContext failure threshold (1) exceeded: skipping repeated attempt to load context for [ReactiveWebMergedContextConfiguration@62d6caf9 testClass = org.hswebframework.web.system.authorization.defaults.service.reactive.DefaultReactiveAuthenticationManagerTest, locations = [], classes = [org. |
| org.hswebframework.web.system.authorization.defaults.service.reactive.DefaultReactiveUserServiceTest | 2 | ApplicationContext failure threshold (1) exceeded: skipping repeated attempt to load context for [ReactiveWebMergedContextConfiguration@78633092 testClass = org.hswebframework.web.system.authorization.defaults.service.reactive.DefaultReactiveUserServiceTest, locations = [], classes = [org.hswebframe |
| org.hswebframework.web.system.authorization.defaults.service.reactive.WebFluxPermissionControllerTest | 1 | org.springframework.beans.factory.NoSuchBeanDefinitionException: No qualifying bean of type 'org.hswebframework.web.api.crud.entity.EntityFactory' available: expected at least 1 bean which qualifies as autowire candidate. Dependency annotations: {} |

## 日志与报告

- 本轮日志目录：`/tmp/hsweb-all-tests-20261027-152904`。
- 完整日志：`orm.log`、`framework.log`，ORM 补跑为 `orm-plural-tests.log`。
- JUnit 5 补跑日志：`jupiter-hsweb-starter.log`、`jupiter-hsweb-core.log`、`jupiter-hsweb-authorization-api.log`、`jupiter-hsweb-commons-crud.log`；临时启动器为 `JupiterSupplement.java`。
- 结构化统计与失败方法明细：该目录下 `results.json`。
- 原始 XML：两个项目各模块的 `target/surefire-reports/`，本轮时间戳之前的报告未参与统计。
- 本轮不以全部成功作为前提，不删除失败测试、不改断言、不修复业务实现。
