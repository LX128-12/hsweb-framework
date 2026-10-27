# Kingbase MySQL 模式时间参数小数秒丢失问题

- 记录日期：2026-10-26。
- 最后复测：2026-10-27。
- 状态：根因已定位为驱动的同名类型 OID 选择/覆盖问题，尚未修改驱动。
- 范围：当前本地 framework、EasyORM 和 Kingbase R2DBC 驱动组合下的 MySQL 兼容模式。
- 首次复现驱动：`1.2.0.BUILD-SNAPSHOT`；ORM 构建版本：本地适配的 `4.2.1`。
- 最新复测驱动：`com.github.zz97523:r2dbc-kingbase:main-SNAPSHOT`，实际构建版本 `main-be49b83f35-1`，提交 `be49b83f35063d0266ca335333a0f518b112cc23`。

## 问题现象

向 `DATETIME(6)` 字段写入 `2026-08-01 10:30:15.123` 时，使用 Java `Date` 或 `LocalDateTime` 作为预编译参数，数据库原始回读为 `2026-08-01 10:30:15.000000`，丢失 123 毫秒。通过字符串参数或 SQL 字面量写入同一时间，可以回读 `.123000`。

| 写入方式 | 输入值 | 实际回读 |
|---|---|---|
| framework Service 写入 Date，执行器转换为 LocalDateTime 后绑定 | 2026-08-01 10:30:15.123 | 2026-08-01 10:30:15.000000 |
| 执行器直接绑定 LocalDateTime | 2026-08-01 10:30:15.123 | 2026-08-01 10:30:15.000000 |
| SQL 字面量写入 | 2026-08-01 10:30:15.123 | 2026-08-01 10:30:15.123000 |
| 字符串参数写入 | 2026-08-01 10:30:15.123 | 2026-08-01 10:30:15.123000 |

诊断日志保留位置：`/tmp/hsweb-framework-fractional-binding-diagnostic-mysql.log`。该路径为临时日志，可能被系统清理；关键结果已记录在本文件中。

## 2026-10-27 最新驱动实库复测

已刷新 JitPack 元数据，并通过 GitHub main 分支提交号和运行时 SPI 提供者的 JAR 路径确认实际使用最新提交 `be49b83f35`。从 `information_schema.columns` 核对字段小数秒精度为 6，写入后在数据库端将时间列转换为 VARCHAR，再通过原始 R2DBC 读取文本，同时核对 Service 实体回读值。

| 写入方式 | 数据库文本值 | 实体回读与输入的毫秒差 | 结果 |
|---|---|---:|---|
| Service Date 参数 | 2026-08-01 10:30:15.000000 | -123 | 仍丢失毫秒 |
| 执行器 LocalDateTime 参数 | 2026-08-01 10:30:15.000000 | -123 | 仍丢失毫秒 |
| 执行器字符串参数 | 2026-08-01 10:30:15.123000 | 0 | 保留毫秒 |
| SQL 字面量 | 2026-08-01 10:30:15.123000 | 0 | 保留毫秒 |

专项测试执行 1 项，失败 1 项、错误 0、跳过 0；失败来自要求四种方式均保留毫秒的严格精度断言，确认旧问题在新驱动组合下仍然存在。临时 Schema 已清理。日志：`/tmp/hsweb-framework-jitpack-fractional-mysql.log`。

本节是首次复测结果；后续绕过 framework/ORM 的对照已将原因定位到驱动参数类型选择，见下一节。未修改生产代码或驱动。

## 根因定位：驱动误选零精度 datetime 域类型

实例恢复后，在 KingbaseES `V009R001C010`、MySQL 模式上继续排查，使用同一 JitPack 提交 `be49b83f35`。已确认：**目标字段是 DATETIME(6)，驱动却将 LocalDateTime 参数绑定为 pg_catalog.datetime（OID 4189）；该同名域类型的底层定义是 timestamp(0) without time zone，接收参数时就丢失小数秒。**这是驱动类型选择的兼容缺陷，数据库按零精度参数类型进行转换，目标 DATETIME(6) 列本身可以正常保存毫秒。

### 数据库类型定义

本实例同时存在以下类型（OID 为本环境实测值，不应作为跨版本通用常量硬编码）：

| 类型 | OID | 类型定义/性质 |
|---|---:|---|
| pg_catalog.datetime | 4189 | 域类型，typtype=d，底层 timestamp(0) without time zone，typtypmod=0 |
| sys.datetime | 7952 | MySQL 模式原生时间类型，支持 DATETIME(6) |
| pg_catalog.timestamp | 1114 | PostgreSQL 协议 timestamp without time zone，可保留小数秒 |
| sys.timestamp | 7954 | MySQL 模式原生 timestamp 类型 |

### 绕过 framework/ORM 的原始驱动对照

直接用 R2DBC 建立连接，在连接专属临时表的 `DATETIME(6)` 字段中写入。读取连接实际使用的 Codec 编码结果，所有 LocalDateTime 测例的文本载荷均为 `2026-08-01 10:30:15.123`，只改变绑定参数的类型编号：

| 绑定方式 | 实际参数类型 | 数据库收到参数后的文本 | 写入 DATETIME(6) 后的文本 |
|---|---|---|---|
| 默认 LocalDateTime | pg_catalog.datetime / 4189 | 2026-08-01 10:30:15 | 2026-08-01 10:30:15 |
| 显式标准 TIMESTAMP | timestamp without time zone / 1114 | 2026-08-01 10:30:15.123000 | 2026-08-01 10:30:15.123000 |
| 显式 MySQL 原生 datetime | datetime / 7952 | 2026-08-01 10:30:15.123000 | 2026-08-01 10:30:15.123000 |
| 显式 MySQL 原生 timestamp | timestamp / 7954 | 2026-08-01 10:30:15.123000 | 2026-08-01 10:30:15.123000 |
| 显式 VARCHAR | varchar / 1043 | 2026-08-01 10:30:15.123 | 2026-08-01 10:30:15.123000 |
| 默认字符串 | text / 25 | 2026-08-01 10:30:15.123 | 2026-08-01 10:30:15.123000 |

默认绑定在 `SELECT pg_typeof($1), CAST($1 AS VARCHAR(40))` 阶段即显示整秒，再 `CAST($1 AS DATETIME(6))` 不能恢复已经丢失的小数秒。SQL 单独转换为 `pg_catalog.datetime` 也截为整秒，而转换为 `pg_catalog.timestamp(6)` 或 `sys.datetime(6)` 保留 `.123000`，与其类型定义一致。

另用独立的 PostgreSQL JDBC Driver `42.7.11` 连接同一 Kingbase 实例，分别使用 `setObject(LocalDateTime)`、`setTimestamp(Timestamp)`、`setString(String)` 写入 DATETIME(6)，三者均保存 `.123000`。这里是 PostgreSQL JDBC 对照，不是 Kingbase 官方 JDBC 驱动测试。

### 驱动源码中的选择过程

1. [KingbaseMysqlTypeOids.load()][driver-oids] 调用 `PostgresTypes.lookupTypes()`，逐条执行 `accept(typeName, oid, arrayOid)`。
2. 当前实例查询返回的关键顺序为 `sys.timestamp/7954`、`sys.datetime/7952`、`pg_catalog.datetime/4189`、`pg_catalog.timestamp/1114`。
3. `accept()` 只按类型名处理，`case "datetime"` 每次都执行 `this.encodeTimestamp = oid`，因此先选到的 7952 被后到的 4189 覆盖。
4. [LocalDateTimeCodec.encode()][driver-temporal] 使用 `typeOids.encodeTimestamp()` 作为绑定 OID。其文本编码 `ldt.toString().replace('T', ' ')` 保留 `.123`，错误来自选中的参数类型。
5. [PostgresTypes.lookupTypes()][driver-types] 会返回多个 Schema 中的同名类型；当前调用方没有区分原生类型、域类型及优先级，最终绑定落到零精度域类型。

因此实际链路为：`Java 时间 .123 → 完整文本 .123 + 错误类型 OID 4189 → timestamp(0) 转换为整秒 → DATETIME(6) 保存已经截断的值`。framework 的 Date → LocalDateTime 转换已通过独立检查，保留 `123000000` 纳秒；原始驱动直接绑定也复现，排除了本次现象由 framework/ORM 转换造成。

原始 R2DBC、编码、类型定义及 JDBC 对照日志：`/tmp/hsweb-time-diagnosis/boundary-probe.log`；离线编码检查：`/tmp/hsweb-time-diagnosis/codec-probe.log`。诊断程序位于同一临时目录，不修改业务表，使用连接专属临时表并在关闭连接时清理。临时日志可能被系统清理，关键结果已保存在本节。

新增 framework 对照方法 `shouldPreserveMillisecondsWithExplicitTimestampParameterType()`：仅在测试调用中用 `Parameters.in(R2dbcType.TIMESTAMP, expected)` 显式声明参数类型，经原有 framework 执行器写入同一 DATETIME(6) 字段，数据库文本及 Date 实体回读均保留 123 毫秒。它验证修改参数类型的效果，不代表默认驱动逻辑已经修复。

最终执行 [小数秒测试类][fractional] 的两个用例：显式参数类型对照通过，默认参数绑定的严格精度断言失败；合计执行 2 项、通过 1 项、失败 1 项、错误 0、跳过 0。临时 Schema 已删除。日志：`/tmp/hsweb-time-diagnosis/framework-comparison.log`。

## 已确认与待确认

已确认字段具有保存小数秒的能力，字符串方式写入后的 ORM/framework 实体回读也能保留毫秒。因此不能将此现象解释为字段仅支持整秒。

现已区分三个环节：Date 转换保留毫秒、驱动编码文本保留毫秒、错误的 OID 4189 触发数据库零精度域类型转换。修正方向在驱动的绑定类型选择，尚未修改同伴维护的驱动。

可能影响需要毫秒精度的时间排序、时间比较及审计记录；本次没有验证这些业务场景是否实际受到影响。

## 源码与复现方法

- [类型与空值集成测试][tests]：`shouldBindAndReadEntityTypesAndExplicitNulls()`。
- [MySQL 测试入口][mysql]。
- [framework 执行器][executor]：`bind()` 将 Date 转换为 LocalDateTime 后绑定参数。
- [小数秒专项测试][fractional]：`shouldPreserveMillisecondsAcrossTypedAndTextBindings()`，四种方式全部输出对照结果后统一断言。

当前基础类型测试使用整秒 Date 验证参数绑定，并另外通过字符串参数写入小数秒验证回读。其通过结果不能证明 Date/LocalDateTime 小数秒参数绑定正确。

现可直接运行新增的专项测试复现，无需修改原有基础类型测试输入。在 framework 项目根目录执行以下命令，预先通过环境变量 `KINGBASE_MYSQL_R2DBC_PASSWORD` 提供密码；不要将实际密码写入代码或文档。Kingbase 驱动 Profile 已默认启用：

```bash
mvn -pl hsweb-commons/hsweb-commons-crud \
  -Dtest=KingbaseMysqlFractionalSecondsIntegrationTests \
  -Dkingbase.mysql.r2dbc.integration=true \
  test
```

显式启用实库后，该严格回归测试目前会因 Date、LocalDateTime 两项精度不符而失败；未启用时按现有实库开关跳过。测试使用独立临时 Schema，结束后清理。

## 与原生 MySQL 的区别

原生 MySQL 支持 `DATETIME(fsp)`、`TIMESTAMP(fsp)` 的 0～6 位小数秒精度：未指定精度时默认为 0；`DATETIME(3)` 能保存毫秒，`DATETIME(6)` 能保存六位小数秒。精度不足时可能发生舍入或按 SQL 模式截断，属于字段定义及配置行为。[MySQL 官方说明](https://dev.mysql.com/doc/refman/8.0/en/fractional-seconds.html)

本次字段为 `DATETIME(6)`。原生 MySQL 在时间参数正确传输时具有保存 `.123000` 的能力，但尚未对本项目的原生 MySQL 驱动路径执行同样的实库对照测试，不能宣称两条驱动路径的行为已经实测一致或不一致。

## 后续处理建议

1. 在驱动中区分同名类型的 Schema、原生/域类型及绑定优先级，避免后来的零精度域类型覆盖 MySQL 原生 datetime；用于读取的 OID 集合可以保留多个类型。
2. 已实测的可行绑定类型为本实例的原生 datetime/7952 或标准 PostgreSQL 协议 TIMESTAMP/1114。应根据驱动设计选择方案，不将本实例全部 OID 硬编码为通用映射。
3. 驱动修复后保持严格断言，重新验证 Date、LocalDateTime、字符串参数、SQL 字面量、整秒、NULL，并覆盖数据库中存在多个同名类型的情况。
4. 在两个兼容模式重新执行相关类型和业务回归；本次未验证 Oracle 模式是否存在同类类型覆盖问题，不据此作推断。

本次新增专项复现测试并更新记录；未修改原有基础测试输入、生产代码或驱动。

[tests]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/AbstractKingbaseFrameworkIntegrationTests.java
[mysql]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/KingbaseMysqlFrameworkIntegrationTests.java
[executor]: hsweb-commons/hsweb-commons-crud/src/main/java/org/hswebframework/web/crud/sql/DefaultR2dbcExecutor.java
[fractional]: hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/KingbaseMysqlFractionalSecondsIntegrationTests.java
[driver-oids]: https://github.com/zz97523/r2dbc-kingbase/blob/be49b83f35063d0266ca335333a0f518b112cc23/src/main/java/io/r2dbc/kingbase/mysql/KingbaseMysqlTypeOids.java#L173
[driver-temporal]: https://github.com/zz97523/r2dbc-kingbase/blob/be49b83f35063d0266ca335333a0f518b112cc23/src/main/java/io/r2dbc/kingbase/mysql/KingbaseMysqlTemporalCodecs.java#L139
[driver-types]: https://github.com/zz97523/r2dbc-kingbase/blob/be49b83f35063d0266ca335333a0f518b112cc23/src/main/java/io/r2dbc/postgresql/codec/PostgresTypes.java#L85
