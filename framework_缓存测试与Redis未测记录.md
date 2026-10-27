# framework 缓存测试历史与 Redis 未测记录

记录日期：2026-10-26。

## 当前状态

按用户要求，已删除本轮新增的独立缓存专项测试及对应新增 POM 缓存依赖。缓存专项不再作为当前保留的适配测试范围；本文件仅保存历史结果和未测事项，不要求继续补测。

已移除的测试为 `AbstractKingbaseCacheServiceIntegrationTests` 及 MySQL/Oracle × Guava/Caffeine 四个入口，共 5 个新增 Java 文件；同时移除共用测试配置中的缓存 Service Bean 和仅供缓存专项使用的属性扩展入口。CRUD 模块新增的 Caffeine、字典和权限模块新增的 Guava 测试依赖已删除。

官方原有缓存生产代码、测试及 POM 依赖保留。字典、权限服务的业务测试仍通过实际服务执行，保留其必要的初始化与缓存清理逻辑。

## 历史执行结果

删除之前，四个模式/缓存组合各 2 项，共 8 项 Kingbase 实库测试通过，另直接执行官方 Guava、Caffeine 管理器测试各 1 项通过。该阶段还回归了框架必测 12 项，合计 22 项通过、0 失败、0 错误、0 跳过。

这些是历史执行记录，不代表对应新增缓存测试文件仍然保留。历史日志为 `/tmp/hsweb-framework-local-cache-service-final.log` 和 `/tmp/hsweb-framework-local-cache-managers.log`；临时日志可能被系统清理。

## 官方原有测试位置

- [GuavaReactiveCacheManagerTest](hsweb-concurrent/hsweb-concurrent-cache/src/test/java/org/hswebframework/web/cache/GuavaReactiveCacheManagerTest.java)。
- [CaffeineReactiveCacheManagerTest](hsweb-concurrent/hsweb-concurrent-cache/src/test/java/org/hswebframework/web/cache/CaffeineReactiveCacheManagerTest.java)。
- [GenericReactiveCacheSupportCrudServiceTest](hsweb-commons/hsweb-commons-crud/src/test/java/org/hswebframework/web/crud/service/GenericReactiveCacheSupportCrudServiceTest.java)。
- [RedisReactiveCacheManagerTest](hsweb-concurrent/hsweb-concurrent-cache/src/test/java/org/hswebframework/web/cache/RedisReactiveCacheManagerTest.java)。

## Redis 未测事项

按此前要求未执行 Redis 测试，未为本轮配置或验证专用 Redis 实例。Redis 后端读写、本地组合缓存行为和数据库修改后的缓存一致性没有本轮验证证据；未测不等于已知缺陷，也不计为通过。

## 后续完整测试更新（2026-10-27）

按后续“所有测试”的要求，完整 Maven 测试已尝试执行官方 RedisReactiveCacheManagerTest，但当前本机 Redis 要求认证，测试返回 NOAUTH，执行 1 项、错误 1 项。因此官方 Redis 测试已执行但未通过，不能据此认为 Redis 缓存行为已验证。本轮没有恢复已删除的 Kingbase 缓存专项测试、没有重新增加缓存依赖，也未修改 Redis 服务配置。详细结果见 [完整测试报告](ORM_framework_全量测试结果_2026-10-27.md)。
