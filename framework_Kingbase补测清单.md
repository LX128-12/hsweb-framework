# framework Kingbase 兼容补测清单

核对日期：2026-10-26。范围：Kingbase MySQL、Oracle 兼容模式，使用 Kingbase R2DBC 驱动。

## 2026-10-27 完整测试及补充发现

已执行两个项目当前 Maven 模块的完整测试，开启两个 Kingbase 实库开关；另补跑旧 Surefire 默认遗漏的 ORM `*Tests` 类和 framework 7 个 JUnit 5 类。最终 ORM 441 项：222 通过、0 断言失败、217 错误、2 跳过；framework 404 项：389 通过、2 断言失败、9 错误、4 跳过。

按测试类名含 Kingbase 单独统计：ORM 73/73 通过，framework 95/96 通过，唯一失败为已知 MySQL 时间参数精度断言。统计包含单元和实库用例，不将全部数量称为实库测试。其余问题包括旧 Testcontainers/Docker API 不兼容、Redis 缺少认证配置，以及原有测试中的 Bean 装配、数据源切换和空属性处理问题；尚未与官方基线做同环境复核，不直接归因于本轮适配。业务、公共解码及驱动均未修改。

完整命令、发现范围、各模块统计和失败清单见 [ORM_framework_全量测试结果_2026-10-27.md](ORM_framework_全量测试结果_2026-10-27.md)。下文保留各阶段历史记录，最新整体状态以本节和完整报告为准。

## 2026-10-27 驱动依赖切换

ORM、framework 只保留一个 `kingbase-r2dbc` 驱动 Profile，并默认自动激活，驱动为 `com.github.zz97523:r2dbc-kingbase:main-SNAPSHOT`，仓库为 `https://jitpack.io`。本次解析到提交 `be49b83f35063d0266ca335333a0f518b112cc23`，实际构建版本为 `main-be49b83f35-1`。旧 PostgreSQL 驱动回退配置已移除，相关模块只选择 JitPack 驱动；运行命令不再需要显式指定 `-Pkingbase-r2dbc`，原有 `release` Profile 同时启用时也保留 Kingbase 驱动配置。

本次仅完成依赖切换和非实库验证：framework 方言/SPI 5 项、重复键响应 2 项通过；使用实际 framework 测试 classpath 加载 Kingbase SPI，MySQL、Oracle 两种 URL 均可创建 ConnectionFactory，元数据名为 KingbaseES，全程未建立数据库连接。字典、权限模块依赖树也已确认选择相同的 JitPack 驱动。

以下 2026-10-26 的实库结果仍对应当时的本地驱动，不据此声明 JitPack 新驱动已通过全部实库测试。联网使用 Profile 时会检查 SNAPSHOT 更新；首次下载或需要获取最新提交时不要使用 `-o`。

只运行方言、SPI 和重复键响应单元测试，不连接数据库：

```bash
mvn -pl hsweb-commons/hsweb-commons-crud \
  '-Dtest=Kingbase*ProviderTest,EasyOrmDuplicateKeyExceptionControllerAdviceTest' test
```

本次日志：`/tmp/hsweb-framework-jitpack-dependencies.log`、`/tmp/hsweb-framework-jitpack-unit-tests.log`、`/tmp/hsweb-framework-jitpack-exception-tests.log`、`/tmp/hsweb-framework-jitpack-spi.log`。

默认激活调整后，不添加 `-Pkingbase-r2dbc` 重新验证：framework 7 项通过，ORM 19 项通过、2 项真实连接用例跳过，0 失败、0 错误。默认依赖树及独立 Maven 模型中的 `release` 组合均选择 JitPack 驱动。完整 `release` 依赖检查因本地缺少原有发布扩展 `central-publishing-maven-plugin:0.8.0`、离线无法下载而未完成；未执行发布。日志为 `/tmp/hsweb-framework-default-kingbase-tests.log`、`/tmp/hsweb-orm-default-kingbase-tests.log`、`/tmp/hsweb-framework-default-kingbase-dependencies.log`，组合激活核对见 `/tmp/hsweb-framework-kingbase-profile-activation.log`、`/tmp/hsweb-easy-orm-kingbase-profile-activation.log`。

## 已有验证

2026-10-27 已单独对 JitPack 最新提交 `be49b83f35` 执行 MySQL 小数秒专项实库复测：Date、LocalDateTime 参数仍丢失 123 毫秒，字符串参数和字面量保留。新增 [严格回归测试](hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/KingbaseMysqlFractionalSecondsIntegrationTests.java) 本次执行 1 项、失败 1 项、错误 0、跳过 0，原因是精度断言不符；不计为通过。详见 [问题记录](Kingbase_MySQL_时间参数小数秒丢失问题.md)，日志为 `/tmp/hsweb-framework-jitpack-fractional-mysql.log`。该测试使用既有实库开关，默认不开启连接。

实例恢复后的进一步定位已确认是驱动同名类型 OID 覆盖：默认绑定选到 `pg_catalog.datetime/4189`（底层 timestamp(0)），覆盖了 MySQL 原生 `sys.datetime/7952`。原始 R2DBC 绕过框架仍复现；只改为 7952 或标准 TIMESTAMP/1114 即保留毫秒，独立 PostgreSQL JDBC 对照也正常。测试类新增显式 TIMESTAMP 参数的正向对照后，最终 2 项中 1 项通过、1 项因原问题失败，0 错误、0 跳过；未修改驱动或业务源码。证据和驱动源码位置已更新到上述问题记录，日志为 `/tmp/hsweb-time-diagnosis/framework-comparison.log`。

已有测试覆盖方言 SPI、Schema 装配、非法方言名称、Spring R2DBC 方言和占位符、数据库连接及模式确认、手动 DDL、基础 CRUD、分页、空值与时间回读、TransactionalOperator 回滚，以及 MVC/WebFlux 重复键异常处理器。现有实库测试关闭 auto-ddl，不能替代实体自动建表和 Service 集成测试；循环单行插入也不能替代实体 insertBatch。

## 必须补充

下列六类测试已新增并在两个模式实库执行。未启用时的跳过不计为通过；日期小数秒绑定另有已确认限制，见下文。

| 功能 | 必须验证的行为 | 当前状态 |
|---|---|---|
| 自动建表与仓储注册 | 启用 auto-ddl；注解扫描注册实体仓储；创建表、主键、索引；关闭后重新启动读取已有结构；name 长度从 32 增至 128、新增 added_note 后再次启动完成同步并保留数据；实际写入并回读 100 字符名称 | 两个模式通过 |
| 实体 Service 操作 | Spring 注入 Service 和仓储；新增、回读、更新、删除；自动主键、priority 默认值 7、扩展字段；insertBatch 分两批写入六条，逐条回读；混合新增更新 save 校验 total 与实际数据 | 两个模式通过 |
| 框架分页接口 | QueryParamEntity、queryPager 的动态条件、排序、总数、页码和页大小、携带 total 的后续页、空结果；并行越界页返回空数据，默认串行分页纠正到末页 | 两个模式通过 |
| 参数绑定与实体回读 | framework 执行器下的秒级 Date、Boolean true→false、Long/Double/Decimal、枚举及数组、中文 JSON 往返；八种字段显式 setNull 后校验回读及 SQL IS NULL；字符串参数写入小数秒后准确回读 | 基础测试两个模式通过；Date/LocalDateTime 小数秒参数绑定存在下述未解决限制 |
| Service 事务 | 确认 Service 为 Spring AOP 代理；@Transactional 方法跨两张表成功提交；写入两表后抛错，两表均回滚，之前已提交的数据保留 | 两个模式通过 |
| 异常完整链路 | 启动真实 Netty HTTP 服务，POST 成功写入；再次 POST 触发真实主键和唯一键冲突，经 ORM 转换和 framework 处理器返回 HTTP 400、duplicate_key 及非空消息；冲突记录不落库、原数据保留 | 两个模式通过 |

### 测试源码

所有新增 Java 文件位于 hsweb-commons-crud 的 `src/test/java`，没有修改生产代码或原有测试。

- [共用测试基类][tests]：包含下表六个测试。
- [MySQL 模式入口][mysql]、[Oracle 模式入口][oracle]：分别继承共用测试，显式启用后连接对应模式。
- [独立测试配置][config]：开启 Spring Boot 自动装配，注册测试 Service、实体元数据扩展及 HTTP Controller；使用 TestConfiguration/TestComponent，避免被普通应用测试扫描。
- [主实体][entity]、[事务审计实体][audit]、[带事务的 Service][service]：复用 framework 的仓储工厂、结果包装器、默认主键生成器和通用服务，没有手工 new 仓储来替代 Spring 注册路径。

| 测试方法 | 对应功能 |
|---|---|
| shouldAutoCreateRegisterRestartAndEvolveEntitySchema | 自动建表、仓储注册、两次重启及结构同步 |
| shouldExecuteEntityServiceCrudBatchAndMixedSave | Service CRUD、默认值、扩展字段、批次和混合保存 |
| shouldQueryPagerThroughFrameworkService | framework 分页和三种分页分支 |
| shouldBindAndReadEntityTypesAndExplicitNulls | 类型绑定、实体回读和显式空值 |
| shouldCommitAndRollbackAcrossRepositoriesThroughServiceProxy | Service 注解事务、两表提交和回滚 |
| shouldReturnDuplicateKeyResponseForRealHttpDatabaseConflicts | 真实 HTTP 主键/唯一键冲突及统一响应 |

### 运行命令

在项目根目录运行。先通过环境变量设置数据库密码：`KINGBASE_MYSQL_R2DBC_PASSWORD`、`KINGBASE_ORACLE_R2DBC_PASSWORD`，不要将实际密码提交到仓库。URL 和用户名可通过同前缀的 `_URL`、`_USERNAME` 覆盖，也支持 `kingbase.<模式>.r2dbc.<配置项>` 系统属性。

```bash
mvn -Pkingbase-r2dbc -pl hsweb-commons/hsweb-commons-crud \
  -Dtest=KingbaseMysqlFrameworkIntegrationTests,KingbaseOracleFrameworkIntegrationTests \
  -Dkingbase.mysql.r2dbc.integration=true \
  -Dkingbase.oracle.r2dbc.integration=true \
  test
```

未设置 integration=true 时，测试在建立连接前跳过；显式启用却未提供密码时会失败并提示配置。默认 URL 为本机 54321/MySQL、54322/Oracle，数据库 test，用户名 system。每个模式创建唯一临时 Schema，启动应用使用该 Schema，最终关闭应用并删除 Schema。HTTP 服务仅绑定 127.0.0.1 随机端口。

### 实际执行结果

2026-10-26 使用本地最新 ORM 4.2.1 构建产物和 Kingbase R2DBC 1.2.0.BUILD-SNAPSHOT 执行：

| 测试范围 | 执行数 | 失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|
| 新增 MySQL framework 集成测试 | 6 | 0 | 0 | 0 |
| 新增 Oracle framework 集成测试 | 6 | 0 | 0 | 0 |
| 已有两个模式 R2DBC 集成测试 | 6 | 0 | 0 | 0 |
| 方言 SPI、占位符和 Spring R2DBC 方言测试 | 5 | 0 | 0 | 0 |
| MVC/WebFlux ORM 重复键处理器测试 | 2 | 0 | 0 | 0 |
| 合计 | 25 | 0 | 0 | 0 |

最终统一执行日志：`/tmp/hsweb-framework-required-regression.log`。Surefire XML 报告位于 `hsweb-commons/hsweb-commons-crud/target/surefire-reports/`。这不是整个 framework 的全量测试。

### 已确认但未修复：MySQL 模式小数秒参数绑定

开发类型测试时，写入 `Date("2026-08-01 10:30:15.123")`，底层执行器将其转换为 LocalDateTime 后绑定，数据库原始回读为 `2026-08-01 10:30:15.000000`。直接绑定 LocalDateTime 也得到相同结果；使用 SQL 字面量或字符串参数写入同一时间则能正确回读 `.123000`。因此数据库有保存小数秒的能力，问题位于当前时间参数绑定链路，尚未进一步区分驱动编码与数据库对该参数类型的转换。本轮未修改同伴维护的驱动，也没有通过放宽毫秒断言声称该能力已通过。

基础类型测试明确使用整秒 Date 验证绑定，并另用字符串参数写入小数秒验证 ORM/framework 回读。它不能证明 Date/LocalDateTime 小数秒绑定正确。诊断日志保留在 `/tmp/hsweb-framework-fractional-binding-diagnostic-mysql.log`。

复现时，在 `shouldBindAndReadEntityTypesAndExplicitNulls()` 中将初始 Date 改为下值，保留原有 `getTime()` 相等断言，单独运行该方法即可复现失败：

```java
row.setCreatedAt(new Date(Timestamp.valueOf("2026-08-01 10:30:15.123").getTime()));
```

```bash
mvn -Pkingbase-r2dbc -pl hsweb-commons/hsweb-commons-crud \
  '-Dtest=KingbaseMysqlFrameworkIntegrationTests#shouldBindAndReadEntityTypesAndExplicitNulls' \
  -Dkingbase.mysql.r2dbc.integration=true test
```

当前通过结果不能作为“所有时间精度和 framework 全部业务都完全适配”的结论；此问题应在需要毫秒精度的使用场景验收前解决。

## 框架能力与业务回归

| 功能 | 建议验证内容 | 可参考的已有测试 | 当前状态 |
|---|---|---|---|
| QueryHelper | SQL 参数、动态条件注入、分页和总数改写、聚合及关联 | DefaultQueryHelperTest | 已完成，两个模式共 20 项通过 |
| 实体事件 | 新增、修改事件；修改前数据；显式设 NULL；批量及表达式更新 | EntityEventListenerTest | 已完成，两个模式共 12 项通过；不含官方 Ignore 用例 |
| 数据字典 | 字典与字典项 CRUD、详情组合、排序、唯一约束、缓存刷新 | DefaultDictionaryItemServiceTest | 已完成，两个模式共 8 项通过；缓存限定 Publisher 重载 |
| 树形服务 | 父子查询、移动节点、树形保存及删除 | ReactiveTreeSortEntityServiceTest | 已完成，两个模式共 16 项通过；Oracle 祖先查询需本轮 ORM 空字符串修复 |
| 缓存服务 | 本轮不保留独立缓存专项测试 | GenericReactiveCacheSupportCrudServiceTest | 已按要求删除新增的 5 个测试文件及新增缓存 POM 依赖；官方原有内容保留 |
| 用户与权限 | 用户保存、并发冲突、认证、权限关联、维度绑定及删除清理 | DefaultReactiveUserServiceTest 等 | 已完成，两个模式共 14 项实库测试通过；对应官方 7 个测试场景 |

### QueryHelper 官方用例对应关系

测试位于 [QueryHelper 共用测试][query-tests]，入口为 [MySQL QueryHelper][query-mysql] 和 [Oracle QueryHelper][query-oracle]。基于 [官方 DefaultQueryHelperTest][query-official] 的十个测试编写，复用官方实体及 DTO，使用实际 Spring QueryHelper Bean 和 Kingbase R2DBC 执行；SQL 按当前模式处理标识符和临时 Schema。

| 官方测试 | Kingbase 测试方法 | 主要断言 |
|---|---|---|
| testLoadTable | shouldLoadNativeTableAndResolveMixedCaseColumns | 原生建表后自动加载元数据，大小写字段插入，回读 id/name/混合名称字段值 |
| testPage | shouldBindNativeParametersInjectConditionsAndPage | 原生 WHERE 参数与动态条件共同生效，排序、第二页数据及总数准确 |
| testAgg | shouldAggregateWithInjectedConditions | 动态过滤排除对照记录，SUM 结果为 120 |
| testGroup | shouldGroupHavingAndMapTypedResult | GROUP BY、HAVING 参数、动态条件及官方 GroupResult 映射，分组数值为 2 |
| testDistinct | shouldDistinctAndRefactorPagedCount | 三条原始记录去重为两组，总数为 2，分页只返回一组 |
| testInner | shouldInjectConditionsIntoDerivedTableAndGroup | 派生表、常量列、别名字段及动态条件，分组年龄 31、数量 2 |
| testJoinSubQuery | shouldBindParametersInJoinedSubquery | 关联子查询的参数过滤有效，返回对应 id 和 name |
| testNative | shouldQueryNativeJoinAndUnionWithDynamicConditions | LEFT JOIN、UNION ALL、原生/动态参数、指定值排序、带点别名及实际结果；UNION 总数为 2 |
| test | shouldMapTypedJoinAndNestedResult | 类型化关联、嵌套 AND/OR、字段别名、排序、分页及嵌套 EventTestEntity 映射 |
| testCustomFirstPageIndex | shouldRespectCustomFirstPageIndexForTypedAndNativeQueries | 复现官方空结果时纠正到外部第 1 页；增加有数据时外部第 2 页返回第二条记录，类型化/原生两条路径均验证 |

官方自定义起始页码用例过滤不到记录，不能将该场景的返回页码 1 直接套用于有数据的第二页。类型化查询需要回读 DTO 字段时，按官方关联查询的方式显式使用 all(TestEntity.class) 注册字段映射。

### 实体事件官方用例对应关系

测试位于 [实体事件共用测试][event-tests]，入口为 [MySQL 实体事件][event-mysql] 和 [Oracle 实体事件][event-oracle]。覆盖 [官方 EntityEventListenerTest][event-official] 全部六个启用用例。复用官方 EventTestEntity 和 TestEntityListener，[测试监听器扩展][event-listener] 仅增加修改前数据快照，不修改官方监听器。

| 官方测试 | Kingbase 测试方法 | 主要断言 |
|---|---|---|
| test | shouldPublishBeforeCreateAndCreatedEvents | 新增前/后事件各 1，主键生成且数据可回读 |
| testPrepareModifySetNull | shouldPreserveExplicitNullAndReadBeforeModifyData | 修改前 name/age 正确，显式 setNull 后字段为空，修改前/后事件各 1 |
| testPrepareModify | shouldApplyPrepareModifyListenerChanges | 官方 prepare 监听器将 prepare-xx 修改为 prepare-0 并实际落库，修改前快照为 prepare/10 |
| testUpdateNative | shouldPublishModifyEventForNativeExpressionUpdate | coalesce(age+1,?) 表达式将 NULL 改为 10，修改前/后事件各 1 |
| testInsertBatch | shouldPublishBatchQueryCreateModifyDeleteAndSaveEvents | 查询前事件 1；批量新增/修改/删除前后各 2；save 前后各 1，并核对数据、修改前快照及删除结果 |
| testDoNotFire | shouldSuppressEntityEventsWithoutSuppressingPersistence | setDoNotFireEvent 后新增前/后事件均为 0，数据仍正常落库 |

官方 testInsertError 标记为 @Ignore，本轮没有将它计为已覆盖或已通过。因此上述结果不证明事务回滚时所有事件发送时机均已验证。

### 本轮执行结果与运行命令

2026-10-26 实库执行结果：

| 范围 | 执行数 | 失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|
| MySQL QueryHelper | 10 | 0 | 0 | 0 |
| Oracle QueryHelper | 10 | 0 | 0 | 0 |
| MySQL 实体事件 | 6 | 0 | 0 | 0 |
| Oracle 实体事件 | 6 | 0 | 0 | 0 |
| 此前六类必测在两个模式的回归 | 12 | 0 | 0 | 0 |
| 合计 | 44 | 0 | 0 | 0 |

测试校验结果已输出当前控制台，完整日志为 `/tmp/hsweb-framework-queryhelper-events-regression.log`，XML 报告位于 hsweb-commons-crud 的 `target/surefire-reports`。

本轮将已有 Spring 启动、临时 Schema 和清理逻辑提取到 [KingbaseFrameworkTestSupport][support]，供三组测试共用；测试配置增加官方实体监听器 Bean。此前六类必测均已回归。没有修改生产代码、官方测试、驱动或已记录的时间精度问题，没有运行 framework 全量测试。

仅运行本轮新增的两类测试：

```bash
mvn -Pkingbase-r2dbc -pl hsweb-commons/hsweb-commons-crud \
  '-Dtest=KingbaseMysqlQueryHelperIntegrationTests,KingbaseOracleQueryHelperIntegrationTests,KingbaseMysqlEntityEventIntegrationTests,KingbaseOracleEntityEventIntegrationTests' \
  -Dkingbase.mysql.r2dbc.integration=true \
  -Dkingbase.oracle.r2dbc.integration=true \
  test
```

密码仍通过前述环境变量配置。两类新增测试共 32 项，默认未显式启用时跳过；不得将默认跳过当作实库通过。

## 数据字典与树形服务官方用例对应关系

### 数据字典

测试位于字典模块的 [共用测试][dict-tests]，入口为 [MySQL 字典测试][dict-mysql]、[Oracle 字典测试][dict-oracle]，基于 [官方 DefaultDictionaryItemServiceTest][dict-official] 的三个实际用例编写。使用真实 DictionaryEntity、DictionaryItemEntity、Spring 注入的服务及仓储、Guava 缓存和 Kingbase R2DBC，测试自动建表并在每个用例前初始化 demo 字典。

| 官方测试 | Kingbase 测试方法 | 主要断言 |
|---|---|---|
| save | shouldMergeSameOrdinalAndRejectMixedNullOrdinals | 同字典相同 ordinal 生成相同主键，两条 save 合并为一条，后值正确；混合空序号报 error.ordinal_can_not_null，原数据保留 |
| testErrorOrdinal | shouldTranslateDuplicateOrdinalInsertAndKeepExistingItem | 再次 insert 相同字典和序号触发实际主键冲突，转换为 ORM DuplicateKeyException，记录数和原值不变 |
| testAutoOrdinal | shouldAssignAndContinueAutomaticOrdinals | 两条空序号自动分配 0/1，生成不同且正确的主键；后续追加分配 2，实际共三条 |
| 额外业务验证 | shouldReadSortedDetailsUpdateDeleteAndRefreshDictionaryCache | 字典详情按 ordinal 排序；国际化 JSON 回读；组合查询过滤空字典；字典和字典项修改、删除后缓存失效并从实库重载 |

官方测试混用了 JUnit4 的 @Test 和 JUnit5 的 @BeforeEach；新增测试使用 JUnit4 @Before 显式初始化，避免准备逻辑未执行。

字典模块 POM 仅保留新增的 test 范围 R2DBC 驱动依赖；本轮新增的 Guava 测试依赖已删除。驱动坐标由父 POM 统一选择，当前 kingbase-r2dbc Profile 使用 JitPack 驱动，没有添加 test-jar 或跨模块引用其他模块测试类。

**缓存验证边界：**本轮复现了直接调用 save(entity) 后缓存仍有旧值的情况。该重载来自通用 ReactiveCrudService，直接调用仓储；DefaultDictionaryService 在 save(Publisher) 中发布缓存清理事件。新增缓存测试明确使用 save(Mono.just(entity))、deleteById(Mono.just(id)) 以及 createUpdate() 路径，验证这些实际发布事件的重载，不宣称直接实体/ID 重载已验证或已修复。该差异是 framework 通用业务逻辑，与 Kingbase 模式无关，本轮没有修改业务生产源码。

### 树形服务

测试位于 CRUD 模块的 [共用测试][tree-tests]，入口为 [MySQL 树形测试][tree-mysql]、[Oracle 树形测试][tree-oracle]。覆盖 [官方 ReactiveTreeSortEntityServiceTest][tree-official] 的全部八个用例，复用官方 TestTreeSortEntity、TestTreeSortEntityService、TestTreeChildTermBuilder，由独立测试配置注册服务和条件构造器。

| 官方测试 | Kingbase 测试方法 | 主要断言 |
|---|---|---|
| testCreateDefaultId | shouldCreateDefaultIdAndTreeMetadata | 自动主键、默认字段、path、level 实际回读 |
| testCrud | shouldCrudNestedTreeAndIncludeParents | 嵌套父子新增/save、树形查询、父子关系、包含自身的祖先查询及级联删除；额外查询同时包含父子记录的完整树 |
| testChangeParent | shouldMoveSubtreeAndRewriteDescendantPaths | 移动子树后 parentId、子孙路径正确，新父下三条、旧父下仅原父节点 |
| testSave | shouldPreserveExistingPathWhenSavingNullPath | 再次 save 时 path=null，数据库已有路径保留，记录不重复 |
| testNotExistParentId | shouldRejectMissingParentAndAllowParentInSameBatch | 单条缺失父节点抛 ValidationException 且不落库；同批保存父子允许父节点尚未落库，实际两条、路径关系正确 |
| testCyclicDependency | shouldRejectCyclicInsertAndSaveWithoutChangingExistingTree | 循环依赖新增和保存均报 tree_entity_cyclic_dependency，失败后记录及合法路径不变 |
| testDelete | shouldCascadeDeleteThroughBothServiceEntryPoints | createDelete 和 deleteById 两个入口均删除父子两条，实际无残留 |
| testChild | shouldQueryChildrenWithOfficialCustomTermBuilder | 官方 test-child 自定义条件返回自身和子节点，排除另一棵树 |

官方 CRUD 用例以 id LIKE 'Crud-%' 查询，但自动生成的子节点 ID 不满足此前缀。本轮保留该查询的一棵树断言，并用 name LIKE 'Crud-%' 额外选中父子两条，校验完整嵌套结果。

### 实库发现及修复：Oracle 空字符串条件

Oracle 模式祖先查询原本生成 `? LIKE CONCAT(PATH,'%') AND PATH != '' AND PATH IS NOT NULL`。由于该模式把空字符串视为 NULL，PATH != '' 不能筛出有效记录，导致 queryIncludeParent 返回零条。保持数据不变，仅去掉该比较，反向 LIKE 和 IS NOT NULL 即可返回两条父子记录，已通过实库对照确认。

修复位于 ORM 的 [KingbaseOracleSchemaMetadata][orm-oracle-schema]：复用 NullTermFragmentBuilder，将 empty 注册为 IS NULL，将 notempty/nempty 注册为 IS NOT NULL。未修改 framework 业务服务、原生 Oracle Schema 或公共 EmptyTermFragmentBuilder。

[ORM 回归单元测试][orm-oracle-schema-test] 新增 shouldUseNullPredicatesForOracleEmptyStringConditions，覆盖三种条件名的 SQL，并断言 Kingbase MySQL 仍使用 != ''。修复前单元测试及 Oracle 祖先查询实库测试均失败，修复后均通过。修复构建已重新安装至本地 Maven 仓库供 framework 使用。

### 本轮最终执行结果

2026-10-26 使用包含空字符串修复的 ORM 重新执行：

| 范围 | 执行数 | 失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|
| MySQL 数据字典 | 4 | 0 | 0 | 0 |
| Oracle 数据字典 | 4 | 0 | 0 | 0 |
| MySQL 树形服务 | 8 | 0 | 0 | 0 |
| Oracle 树形服务 | 8 | 0 | 0 | 0 |
| 此前六类必测在两个模式的回归 | 12 | 0 | 0 | 0 |
| ORM Oracle Schema 单元回归（含 MySQL SQL 保留断言） | 4 | 0 | 0 | 0 |
| 合计 | 40 | 0 | 0 | 0 |

新增业务测试共 24 项，连同必测回归共 36 项实库测试；另外 4 项是 ORM 单元测试，不能计为实库测试。所有临时 Schema 已清理。

控制台已输出逐项校验结果。完整日志：`/tmp/hsweb-framework-dictionary-final.log`、`/tmp/hsweb-framework-tree-required-final.log`；ORM 单元日志：`/tmp/hsweb-orm-oracle-empty-after.log`。没有执行两个项目的全量测试；已记录的小数秒绑定问题未处理。

运行本轮业务测试（先通过环境变量配置两个模式密码，并安装含修复的本地 ORM）：

```bash
mvn -Pkingbase-r2dbc -pl hsweb-commons/hsweb-commons-crud \
  '-Dtest=KingbaseMysqlTreeServiceIntegrationTests,KingbaseOracleTreeServiceIntegrationTests' \
  -Dkingbase.mysql.r2dbc.integration=true \
  -Dkingbase.oracle.r2dbc.integration=true test

mvn -Pkingbase-r2dbc -pl hsweb-system/hsweb-system-dictionary \
  '-Dtest=KingbaseMysqlDictionaryIntegrationTests,KingbaseOracleDictionaryIntegrationTests' \
  -Dkingbase.mysql.r2dbc.integration=true \
  -Dkingbase.oracle.r2dbc.integration=true test
```

## 缓存专项测试已移除

2026-10-26 按要求删除独立缓存专项测试基类及 MySQL/Oracle × Guava/Caffeine 四个入口，共 5 个新增文件，同时删除共用测试配置中的缓存 Service Bean、仅供这些测试使用的缓存配置扩展入口，以及本轮新增的 Caffeine、Guava 测试依赖。官方已有缓存测试、生产代码及原有 POM 依赖保留。字典与权限服务本身使用的框架缓存行为仍属于其业务测试调用链。

此前执行结果仅作为历史记录，不再计入当前保留的专项测试数量；详见 [framework_缓存测试与Redis未测记录.md](framework_缓存测试与Redis未测记录.md)。Redis 未测，也不作为本轮新增补测要求。

移除后使用原有依赖链重新执行两个模式的框架必测 12 项、用户与权限 14 项、数据字典 8 项，共 **34 项通过、0 失败、0 错误、0 跳过**，`BUILD SUCCESS`。CRUD 模块 POM 已恢复为当前 Git 基线内容；字典和权限模块 POM 仅保留新增的 R2DBC 驱动测试依赖。回归日志：`/tmp/hsweb-framework-remove-cache-regression.log`。

## 用户与权限服务验证

测试位于授权默认实现模块的 `src/test/java/org/hswebframework/web/system/authorization/defaults/service/kingbase` 目录。使用实际 Spring 用户、权限、维度及认证服务，通过 `r2dbc:kingbase` 连接两个兼容模式；缓存使用框架已有的 Guava 实现。未修改官方测试及 framework 生产 Java 代码，POM 仅保留新增的 test 范围驱动依赖，新增 Guava 测试依赖已删除。

- [共用测试及断言][auth-tests]
- [Kingbase MySQL 入口][auth-mysql]
- [Kingbase Oracle 入口][auth-oracle]

| 官方测试 | 对应的 Kingbase 测试方法 | 主要断言 |
|---|---|---|
| [DefaultReactiveUserServiceTest][auth-user-official].testCrud | shouldCreateUpdateEnableChangePasswordAndDeleteUser | 新建后回读；密码加密、盐值非空；姓名可修改、用户名不可修改；启用、修改密码和删除成功，旧密码失效 |
| [DefaultReactiveUserServiceTest][auth-user-official].testParallel | shouldRejectParallelSavesOfSameUsername | 两个并发保存全部结束后，一个成功、一个返回 ValidationException/error.user_already_exists；仅保留一个可认证的用户 |
| [DefaultReactiveAuthenticationManagerTest][auth-manager-official].test | shouldLoadUserPermissionsAndDeleteSettingsWithUser | 权限动作与授权动作 JSON 回读；正确密码认证成功，已授权动作可用、未授权动作不可用；错误密码返回空；删除用户清理其直接授权并使认证缓存失效 |
| [DefaultDimensionUserServiceTest][auth-dimension-official].testDeleteBind | shouldRemoveRoleBindingAndKeepDimensionSettings | 先验证角色及授权并预热缓存；删除绑定后角色与权限消失，维度及维度授权设置保留 |
| [DefaultDimensionUserServiceTest][auth-dimension-official].testDeleteDimension | shouldDeleteDimensionWithBindingsAndSettings | 删除维度同时清理绑定、授权设置；重新获取认证不再包含该角色与权限，用户保留 |
| [DefaultDimensionUserServiceTest][auth-dimension-official].testDeleteUser | shouldDeleteUserWithBindingsAndInvalidateAuthentication | 删除用户后用户与绑定不存在，认证查询返回空；维度及维度授权设置保留 |
| [WebFluxPermissionControllerTest][auth-web-official].test | shouldCountPermissionsThroughRealHttpEndpoint | 真实 HTTP GET /permission/_count，校验 HTTP 200、统一响应 status=200、result=1，与实际权限数量一致 |

官方并发用例通过 `zip` 收到一个错误后结束；新增用例将两个结果 `materialize` 后等待两者完成，再校验成功数、错误数与最终记录数，避免一方报错取消另一方后影响清理。官方接口用例只打印响应，新增用例进一步断言状态和统计值。权限及维度类型使用固定的初始化数据，使每个方法清理数据库后，仍与生产实现内部一秒缓存的数据一致；用户和维度目标按场景区分，用户授权缓存逐例清理。

执行命令（先在终端设置两个密码环境变量）：

```bash
mvn -o -Pkingbase-r2dbc \
  -pl hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default \
  -Dtest=KingbaseMysqlAuthorizationIntegrationTests,KingbaseOracleAuthorizationIntegrationTests \
  -Dkingbase.mysql.r2dbc.integration=true \
  -Dkingbase.oracle.r2dbc.integration=true test
```

使用前文的 `KINGBASE_MYSQL_R2DBC_PASSWORD`、`KINGBASE_ORACLE_R2DBC_PASSWORD` 等配置；没有显式启用时在创建连接前跳过，显式启用但缺少密码会失败。每个模式创建独立临时 Schema，逐例清理业务记录，完成后删除 Schema。接口仅监听本机随机端口。断言通过后输出 `[用户与权限 验证通过]`，不打印数据库连接密码。

2026-10-26 最终联合执行结果：MySQL **7/7**、Oracle **7/7**，合计 **14 项通过、0 失败、0 错误、0 跳过**，`BUILD SUCCESS`。控制台日志保存在 `/tmp/hsweb-framework-authorization-final.log`；并发冲突可能输出预期的数据库 ERROR 日志，以断言及最终测试统计判断结果。

本轮覆盖该默认授权模块现有四个官方测试类的七个场景；权限接口验证范围为 Controller → Service → ORM → 实库查询与统一响应，不代表另外的鉴权拦截模块、Token 存储、OAuth2 或 Redis 已得到验证。

[auth-tests]: hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default/src/test/java/org/hswebframework/web/system/authorization/defaults/service/kingbase/AbstractKingbaseAuthorizationIntegrationTests.java
[auth-mysql]: hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default/src/test/java/org/hswebframework/web/system/authorization/defaults/service/kingbase/KingbaseMysqlAuthorizationIntegrationTests.java
[auth-oracle]: hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default/src/test/java/org/hswebframework/web/system/authorization/defaults/service/kingbase/KingbaseOracleAuthorizationIntegrationTests.java
[auth-user-official]: hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default/src/test/java/org/hswebframework/web/system/authorization/defaults/service/reactive/DefaultReactiveUserServiceTest.java
[auth-manager-official]: hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default/src/test/java/org/hswebframework/web/system/authorization/defaults/service/reactive/DefaultReactiveAuthenticationManagerTest.java
[auth-dimension-official]: hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default/src/test/java/org/hswebframework/web/system/authorization/defaults/service/DefaultDimensionUserServiceTest.java
[auth-web-official]: hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default/src/test/java/org/hswebframework/web/system/authorization/defaults/service/reactive/WebFluxPermissionControllerTest.java

## 运行前提与边界

- framework 依赖必须使用含最新 Kingbase 修复的 ORM 构建产物，不能仅凭相同的 4.2.1 版本号判断。
- 实库测试显式启用并提供连接配置；密码通过环境变量或系统属性提供，不能写入测试代码或文档。
- 使用独立临时 Schema，测试完成后清理，避免影响业务表。
- 本清单验证 framework 集成能力；不代表 JDBC、全部业务模块或代码分支覆盖率达到 100%。

[tests]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/AbstractKingbaseFrameworkIntegrationTests.java
[mysql]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/KingbaseMysqlFrameworkIntegrationTests.java
[oracle]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/KingbaseOracleFrameworkIntegrationTests.java
[config]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/KingbaseFrameworkTestConfiguration.java
[entity]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/fixture/KingbaseFrameworkEntity.java
[audit]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/fixture/KingbaseFrameworkAuditEntity.java
[service]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/fixture/KingbaseFrameworkService.java
[support]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/KingbaseFrameworkTestSupport.java
[query-tests]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/query/AbstractKingbaseQueryHelperIntegrationTests.java
[query-mysql]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/query/KingbaseMysqlQueryHelperIntegrationTests.java
[query-oracle]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/query/KingbaseOracleQueryHelperIntegrationTests.java
[query-official]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/query/DefaultQueryHelperTest.java
[event-tests]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/events/AbstractKingbaseEntityEventIntegrationTests.java
[event-mysql]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/events/KingbaseMysqlEntityEventIntegrationTests.java
[event-oracle]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/events/KingbaseOracleEntityEventIntegrationTests.java
[event-official]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/events/EntityEventListenerTest.java
[event-listener]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/events/KingbaseTestEntityListener.java
[dict-tests]: hsweb-system/hsweb-system-dictionary/src/test/java/org/hswebframework/web/dictionary/service/kingbase/AbstractKingbaseDictionaryIntegrationTests.java
[dict-mysql]: hsweb-system/hsweb-system-dictionary/src/test/java/org/hswebframework/web/dictionary/service/kingbase/KingbaseMysqlDictionaryIntegrationTests.java
[dict-oracle]: hsweb-system/hsweb-system-dictionary/src/test/java/org/hswebframework/web/dictionary/service/kingbase/KingbaseOracleDictionaryIntegrationTests.java
[dict-official]: hsweb-system/hsweb-system-dictionary/src/test/java/org/hswebframework/web/dictionary/service/DefaultDictionaryItemServiceTest.java
[tree-tests]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/service/AbstractKingbaseTreeServiceIntegrationTests.java
[tree-mysql]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/service/KingbaseMysqlTreeServiceIntegrationTests.java
[tree-oracle]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/service/KingbaseOracleTreeServiceIntegrationTests.java
[tree-official]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/service/ReactiveTreeSortEntityServiceTest.java
[orm-oracle-schema]: ../hsweb-easy-orm/hsweb-easy-orm-rdb/src/main/java/org/hswebframework/ezorm/rdb/supports/kingbase/oracle/KingbaseOracleSchemaMetadata.java
[orm-oracle-schema-test]: ../hsweb-easy-orm/hsweb-easy-orm-rdb/src/test/java/org/hswebframework/ezorm/rdb/supports/kingbase/oracle/KingbaseOracleSchemaMetadataTest.java
