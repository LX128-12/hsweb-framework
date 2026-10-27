# framework Kingbase 适配已知问题记录

记录日期：2026-10-26。

## 验证范围与处理约定

本轮以此前逐项核对的官方 R2DBC 测试功能场景为对齐依据，覆盖 Kingbase MySQL、Oracle 两个兼容模式。已有专项测试结果及官方用例对应关系见 [framework_Kingbase补测清单.md](framework_Kingbase补测清单.md)。

按当前要求，以下内容仅记录，暂不修改生产代码、驱动或测试，也不追加扩展测试要求。已通过的官方对齐场景与已知问题分别记录；不将专项测试通过表述为整个官方测试套件或所有代码路径均已覆盖。

后续按要求新增了最新驱动复测和参数类型诊断测试，时间精度问题的根因已定位；生产代码和驱动尚未修改。

## 一、已知问题

### 1. MySQL 模式时间参数丢失小数秒

- **状态：**根因已定位为驱动同名 datetime 类型 OID 选择/覆盖问题，尚未修复驱动。
- **最新驱动复测：**2026-10-27，JitPack `main-SNAPSHOT` 对应提交 `be49b83f35` 下仍复现；Date、LocalDateTime 写入后数据库文本均为 `.000000`，字符串和字面量均为 `.123000`。专项严格断言执行 1 项、失败 1 项，非连接或初始化错误，详见 [问题复测记录](Kingbase_MySQL_时间参数小数秒丢失问题.md)。
- **范围：**当前本地 framework、适配 ORM 与 Kingbase R2DBC 驱动组合下的 MySQL 兼容模式。
- **现象：**向 `DATETIME(6)` 字段绑定 Java `Date` 或 `LocalDateTime`，输入 `2026-08-01 10:30:15.123`，实际回读 `2026-08-01 10:30:15.000000`。相同值通过字符串参数或 SQL 字面量写入，可以保留 `.123000`。
- **影响：**需要毫秒精度的时间往返不正确；对具体业务排序、比较等功能的影响尚未逐项验证。
- **定位结论：**原始 R2DBC 绕过 framework/ORM 后仍复现。驱动编码文本保留 `.123`，但默认选用 `pg_catalog.datetime/4189`，该域类型底层为 `timestamp(0)`；后读到的同名类型覆盖了原生 `sys.datetime/7952` 的绑定 OID。只将参数类型改为 7952 或标准 TIMESTAMP/1114，即可在同一 DATETIME(6) 字段保存毫秒；独立 PostgreSQL JDBC 三种写入方式也均保留。修正方向在驱动参数类型选择，目标字段存储精度正常。
- **现有测试边界：**基础类型测试使用整秒 Date，另以字符串参数验证小数秒回读；这些测试通过不代表带小数秒的 Date/LocalDateTime 参数绑定正确。
- **源码位置：**[DefaultR2dbcExecutor.java](hsweb-commons/hsweb-commons-crud/src/main/java/org/hswebframework/web/crud/sql/DefaultR2dbcExecutor.java) 的 `bind()`；[类型集成测试](hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/configuration/kingbase/AbstractKingbaseFrameworkIntegrationTests.java) 的 `shouldBindAndReadEntityTypesAndExplicitNulls()`。
- **详细复现：**见 [Kingbase_MySQL_时间参数小数秒丢失问题.md](Kingbase_MySQL_时间参数小数秒丢失问题.md)。

### 2. 数据字典部分重载不触发缓存清理

- **状态：**已复现直接调用 `save(entity)` 后缓存仍保留旧值；未修改原有业务实现。
- **范围：**framework 通用业务逻辑，当前没有证据表明是 Kingbase 特有问题。
- **原因：**通用服务的 `save(entity)` 直接调用仓储；`DefaultDictionaryService` 
- 发布缓存清理事件的是 `save(Publisher)` 重载。直接 ID 删除与 Publisher 删除入口也存在相同的调用路径差异，直接 ID 路径尚未单独验证缓存行为。
- **影响：**已加载字典缓存后，使用不触发清理的入口修改数据，可能继续读取旧的字典定义。
- **当前已验证入口：**`save(Mono.just(entity))`、`deleteById(Mono.just(id))` 及 `createUpdate()` 路径的缓存刷新已通过两个模式实库测试；不能将结果扩展为全部重载均已通过。
- **源码位置：**[DefaultDictionaryService.java](hsweb-system/hsweb-system-dictionary/src/main/java/org/hswebframework/web/dictionary/service/DefaultDictionaryService.java)、[ReactiveCrudService.java](hsweb-commons/hsweb-commons-crud/src/main/java/org/hswebframework/web/crud/service/ReactiveCrudService.java)。
- **测试位置：**[字典集成测试](hsweb-system/hsweb-system-dictionary/src/test/java/org/hswebframework/web/dictionary/service/kingbase/AbstractKingbaseDictionaryIntegrationTests.java) 的 `shouldReadSortedDetailsUpdateDeleteAndRefreshDictionaryCache()`。

### 3. ORM 普通实体包装器的枚举数组二次解码

- **状态：**此前 ORM 排查已发现，公共实现未修改；本条作为关联依赖问题留档。
- **现象：**普通 `EntityResultWrapper` 与查询层同时解码时，非空枚举数组可能被二次解码为空。
- **范围：**ORM 公共包装器路径，不能直接归因于 Kingbase 方言。
- **framework 当前路径：**默认工厂使用 `NestedEntityResultWrapper`，
- 本轮 framework 类型及实体回读测试验证的是该默认路径；不将普通包装器问题计为默认路径已经失败。
- **源码位置：**[framework 默认包装器工厂](hsweb-commons/hsweb-commons-crud/src/main/java/org/hswebframework/web/crud/configuration/DefaultEntityResultWrapperFactory.java)。
- **既有记录：**见相邻 ORM 项目的 [ORM_测试缺失场景.md](../hsweb-easy-orm/ORM_测试缺失场景.md)“数据类型映射”部分。

## 二、依赖复现事项

本项是构建和交付前提，尚无证据表明它本身是运行时缺陷。

- 2026-10-26 的实库验证使用本地包含 Kingbase 适配及后续修复的 ORM `4.2.1` 构建产物，以及同伴适配的 R2DBC 驱动 `1.2.0.BUILD-SNAPSHOT`。
- 相同的 ORM 版本号不保证构建内容相同，官方原始 `4.2.1` 不能直接视为本轮已验证的本地适配产物。
- 2026-10-27 按后续要求将两个项目的 `kingbase-r2dbc` Profile 切换为 `com.github.zz97523:r2dbc-kingbase:main-SNAPSHOT`，通过 JitPack 自动获取驱动；本次解析到提交 `be49b83f35063d0266ca335333a0f518b112cc23`。
- 新驱动的依赖解析、SPI 及非实库相关测试已通过；后续 MySQL 时间精度专项实库测试确认问题仍存在，并定位到驱动 OID 选择。尚未重新执行两个模式的完整实库回归，已知问题不因更换驱动自动认定为已修复。
- 按后续要求，两个项目默认自动激活唯一的 `kingbase-r2dbc` 驱动 Profile，已移除旧 PostgreSQL 驱动回退配置，不再需要显式添加 `-Pkingbase-r2dbc`。ORM 配套构建产物的获取和版本内容仍需在后续提交或合并时明确。
- 配置位置：[根 POM](pom.xml) 的 `hsweb.ezorm.version`、`kingbase.r2dbc.driver.version` 和 `kingbase-r2dbc` Profile。

## 三、未测与范围边界

以下内容仅留档，不等同于已知缺陷，也不作为本轮新增补测任务。

| 项目 | 当前状态与边界 |
|---|---|
| Redis 缓存 | 按此前要求未执行。独立 Guava/Caffeine 专项测试及新增缓存 POM 依赖已按后续要求删除，历史结果仅留档；详见 [缓存历史与 Redis 未测记录](framework_缓存测试与Redis未测记录.md)。 |
| 独立鉴权拦截、Token 存储、OAuth2 | 本轮用户与权限测试覆盖用户服务、认证、权限加载和关联清理；权限统计接口验证 Controller → Service → ORM → 实库及统一响应，不代表这些独立模块均已验证。 |
| 官方忽略的事件用例 | `EntityEventListenerTest.testInsertError` 标记为 `@Ignore`，未计为本轮已覆盖或已通过；事务回滚后的全部事件发送时机不作完整覆盖声明。 |
| 同步 JDBC | 已约定本次连接与数据库访问验证范围为 R2DBC，不追加 JDBC 场景。 |
| 全量套件与分支覆盖率 | 已完成所列官方功能场景的对比验证，未执行整个 framework 全量测试，未统计代码分支覆盖率。 |

## 四、记录结论

当前已对齐的主要 R2DBC 功能场景均有两个模式的测试通过证据。
上述已知问题继续保留，原有业务逻辑差异、依赖复现事项及未测范围分别说明；后续有修复或新增验证时，再更新对应状态。
