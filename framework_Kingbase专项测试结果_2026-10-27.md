# framework Kingbase 专项测试结果

测试日期：2026-10-27。仅运行 framework 中 Kingbase 适配相关的单元测试及 MySQL / Oracle 两种兼容模式的 R2DBC 实库测试，另补跑重复键异常响应单元测试。未运行原生数据库、Redis 及其他无关业务测试。

## 测试结论

**共 98 项，97 项通过，1 项失败，错误 0、跳过 0。唯一失败为此前已确认的 MySQL 模式驱动时间参数毫秒丢失问题，本轮未发现其他测试失败。**

| 测试范围 | 总数 | 通过 | 失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|---:|
| 单元测试 | 8 | 8 | 0 | 0 | 0 |
| MySQL 模式实库测试 | 46 | 45 | 1 | 0 | 0 |
| Oracle 模式实库测试 | 44 | 44 | 0 | 0 | 0 |
| 合计 | 98 | 97 | 1 | 0 | 0 |

按本次开始时间筛选并核对 20 个测试类的 Surefire XML，未将历史报告计入。本次不是全部通过。

## 覆盖范围

| 功能 | 单元测试 | MySQL 实库 | Oracle 实库 | 结果 |
|---|---:|---:|---:|---|
| SPI 方言接入、Spring Data 方言及参数占位符 | 5 | — | — | 通过 |
| Kingbase JDBC URL 及驱动信息识别 | 1 | — | — | 通过，仅校验识别逻辑，不建立 JDBC 连接 |
| ORM 重复键异常的 WebFlux / MVC 响应 | 2 | — | — | 通过，响应状态字段为 400、code 为 duplicate_key |
| R2DBC 接入、DDL / CRUD、参数绑定及事务回滚 | — | 3 | 3 | 通过 |
| 框架初始化、结构升级、实体操作及真实 HTTP 异常响应 | — | 6 | 6 | 通过 |
| 查询与分页辅助功能 | — | 10 | 10 | 通过 |
| 实体事件 | — | 6 | 6 | 通过 |
| 树形服务 | — | 8 | 8 | 通过 |
| 数据字典 | — | 4 | 4 | 通过 |
| 用户与权限服务 | — | 7 | 7 | 通过 |
| 时间参数小数秒及显式参数类型对照 | — | 2 | — | 1 项通过、1 项失败 |

## 唯一失败及对照结果

文件：`hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/KingbaseMysqlFractionalSecondsIntegrationTests.java`。

失败方法：`shouldPreserveMillisecondsAcrossTypedAndTextBindings()`。

目标字段为 `DATETIME(6)`，写入 `2026-08-01 10:30:15.123`：

| 写入方式 | 数据库文本回读 | 结果 |
|---|---|---|
| Service 的 Java Date 参数 | 2026-08-01 10:30:15.000000 | 丢失 123 毫秒 |
| 执行器的 LocalDateTime 参数 | 2026-08-01 10:30:15.000000 | 丢失 123 毫秒 |
| 执行器的字符串参数 | 2026-08-01 10:30:15.123000 | 保留精度 |
| SQL 字面量 | 2026-08-01 10:30:15.123000 | 保留精度 |

同一测试类的 `shouldPreserveMillisecondsWithExplicitTimestampParameterType()` 通过，显式指定 `R2dbcType.TIMESTAMP` 时，数据库及实体回读均保留 123 毫秒。

这是此前已定位的驱动参数类型选择问题，本次仅复测，未修复驱动或调整生产绑定逻辑。问题说明见 [驱动时间精度问题反馈](Kingbase_R2DBC时间精度问题反馈.md)。

## 驱动与实库配置

- 默认启用 `kingbase-r2dbc` Profile。
- Maven 坐标为 `com.github.zz97523:r2dbc-kingbase:main-SNAPSHOT`，本次实际加载 JAR 版本为 `main-be49b83f35-1`。
- MySQL URL：`r2dbc:kingbase://127.0.0.1:54321/test?mode=mysql`。
- Oracle URL：`r2dbc:kingbase://127.0.0.1:54322/test?mode=oracle`。
- 两个模式的实库开关均显式开启，密码通过环境变量提供。

## 执行命令

在 framework 项目根目录执行，预先设置 `KINGBASE_MYSQL_R2DBC_PASSWORD`、`KINGBASE_ORACLE_R2DBC_PASSWORD` 环境变量：

```bash
mvn -B --fail-never \
  -pl hsweb-datasource/hsweb-datasource-api,hsweb-commons/hsweb-commons-crud,hsweb-system/hsweb-system-dictionary,hsweb-system/hsweb-system-authorization/hsweb-system-authorization-default \
  -am \
  '-Dtest=*Kingbase*Test,*Kingbase*Tests' \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Dkingbase.mysql.r2dbc.integration=true \
  -Dkingbase.oracle.r2dbc.integration=true \
  -Duser.timezone=Asia/Shanghai \
  test

mvn -B -pl hsweb-commons/hsweb-commons-crud \
  -Dtest=EasyOrmDuplicateKeyExceptionControllerAdviceTest \
  test
```

第一条命令执行 96 项，95 项通过、1 项失败；第二条补跑名称不含 Kingbase 的异常响应单元测试，2 项全部通过。`--fail-never` 用于在一个模块失败后继续测试后续模块，因此不以该命令退出码判断通过；本次主命令日志为 **BUILD FAILURE**，CRUD 模块因毫秒精度断言失败，其余所选模块通过。

## 结果文件

- 主测试日志：`/tmp/hsweb-framework-kingbase-20261027-163105/test.log`。
- 异常单元测试日志：`/tmp/hsweb-framework-kingbase-20261027-163105/exception-unit.log`。
- 本次 XML 报告快照：`/tmp/hsweb-framework-kingbase-20261027-163105/reports/`。
- 汇总数据：`/tmp/hsweb-framework-kingbase-20261027-163105/results.json`。
- 原始 XML 位于各测试模块的 `target/surefire-reports/`。

本轮未修改适配源码、测试代码或 POM，也未恢复此前删除的缓存专项测试。测试结果仅反映上述现有测试场景。
