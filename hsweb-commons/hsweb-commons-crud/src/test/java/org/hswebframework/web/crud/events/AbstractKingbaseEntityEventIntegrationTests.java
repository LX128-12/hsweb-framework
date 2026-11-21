package org.hswebframework.web.crud.events;

import org.hswebframework.ezorm.rdb.mapping.ReactiveRepository;
import org.hswebframework.ezorm.rdb.operator.builder.fragments.NativeSql;
import org.hswebframework.web.crud.configuration.kingbaseES.KingbaseFrameworkTestSupport;
import org.hswebframework.web.crud.entity.EventTestEntity;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import reactor.core.publisher.Flux;

/** R2DBC equivalents of all six enabled EntityEventListenerTest cases. */
public abstract class AbstractKingbaseEntityEventIntegrationTests extends KingbaseFrameworkTestSupport {
    private ReactiveRepository<EventTestEntity, String> repository;
    private KingbaseTestEntityListener listener;

    @Before
    @SuppressWarnings("unchecked")
    public void resetEntityEvents() {
        repository = context.getBean("EventTestEntityReactiveRepository", ReactiveRepository.class);
        listener = context.getBean(KingbaseTestEntityListener.class);
        repository.createDelete().notNull("id").execute().block(TIMEOUT);
        listener.reset();
    }

    private void passed(String scene, String result) {
        System.out.println("[实体事件 验证通过] 模式=" + mode() + "，场景=" + scene + "，实际=" + result);
    }

    @Test
    public void shouldPublishBeforeCreateAndCreatedEvents() {
        EventTestEntity entity = EventTestEntity.of("test", 1);
        Assert.assertEquals(Integer.valueOf(1), repository.insert(entity).block(TIMEOUT));
        Assert.assertNotNull(entity.getId());
        Assert.assertEquals(1, listener.created.get());
        Assert.assertEquals(1, listener.beforeCreate.get());
        Assert.assertEquals("test", repository.findById(entity.getId()).block(TIMEOUT).getName());
        passed("test：新增事件", "beforeCreate=1，created=1，数据已落库");
    }

    @Test
    public void shouldPreserveExplicitNullAndReadBeforeModifyData() {
        EventTestEntity entity = EventTestEntity.of("prepare-setNull", 20);
        Assert.assertEquals(Integer.valueOf(1), repository.insert(entity).block(TIMEOUT));
        Assert.assertEquals(1, listener.created.get());
        Assert.assertEquals(Integer.valueOf(1), repository.createUpdate().set("name", "prepare-setNull-set")
            .setNull("age").where("id", entity.getId()).execute().block(TIMEOUT));
        Assert.assertEquals(1, listener.beforeModify.get());
        Assert.assertEquals(1, listener.modified.get());
        EventTestEntity before = listener.beforeById.get(entity.getId());
        Assert.assertNotNull(before);
        Assert.assertEquals("prepare-setNull", before.getName());
        Assert.assertEquals(Integer.valueOf(20), before.getAge());
        EventTestEntity loaded = repository.findById(entity.getId()).block(TIMEOUT);
        Assert.assertEquals("prepare-setNull-set", loaded.getName());
        Assert.assertNull(loaded.getAge());
        passed("testPrepareModifySetNull：修改前数据及显式 NULL", "before.age=20，after.age=NULL，修改前/后事件各 1");
    }

    @Test
    public void shouldApplyPrepareModifyListenerChanges() {
        EventTestEntity entity = EventTestEntity.of("prepare", 10);
        Assert.assertEquals(Integer.valueOf(1), repository.insert(entity).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(1), repository.createUpdate().set("name", "prepare-xx").set("age", 20)
            .where("id", entity.getId()).execute().block(TIMEOUT));
        // 官方 TestEntityListener 在 prepare 阶段将 prepare-xx 改为 prepare-0。
        EventTestEntity loaded = repository.findById(entity.getId()).block(TIMEOUT);
        Assert.assertEquals("prepare-0", loaded.getName());
        Assert.assertEquals("prepare", listener.beforeById.get(entity.getId()).getName());
        Assert.assertEquals(Integer.valueOf(10), listener.beforeById.get(entity.getId()).getAge());
        Assert.assertEquals(1, listener.beforeModify.get());
        Assert.assertEquals(1, listener.modified.get());
        passed("testPrepareModify：监听器修改待更新数据", "before=prepare/10，最终 name=prepare-0");
    }

    @Test
    public void shouldPublishModifyEventForNativeExpressionUpdate() {
        EventTestEntity entity = EventTestEntity.of("test-update-native", null);
        Assert.assertEquals(Integer.valueOf(1), repository.insert(entity).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(1), repository.createUpdate()
            .set(EventTestEntity::getAge, NativeSql.of("coalesce(age+1,?)", 10))
            .where().is(entity::getName).execute().block(TIMEOUT));
        Assert.assertEquals(1, listener.modified.get());
        Assert.assertEquals(1, listener.beforeModify.get());
        Assert.assertNull(listener.beforeById.get(entity.getId()).getAge());
        Assert.assertEquals(Integer.valueOf(10), repository.findById(entity.getId()).block(TIMEOUT).getAge());
        passed("testUpdateNative：表达式更新事件", "NULL→10，beforeModify=1，modified=1");
    }

    @Test
    public void shouldPublishBatchQueryCreateModifyDeleteAndSaveEvents() {
        Assert.assertTrue(repository.createQuery().where("id", "test").fetch().collectList().block(TIMEOUT).isEmpty());
        Assert.assertEquals(1, listener.beforeQuery.getAndSet(0));
        EventTestEntity first = EventTestEntity.of("test2", 1);
        EventTestEntity second = EventTestEntity.of("test3", 2);
        Assert.assertEquals(Integer.valueOf(2), repository.insert(Flux.just(first, second)).block(TIMEOUT));
        Assert.assertEquals(2, listener.created.getAndSet(0));
        Assert.assertEquals(2, listener.beforeCreate.getAndSet(0));
        Assert.assertEquals(Integer.valueOf(2), repository.createUpdate().set("age", 3)
            .where().in("name", "test2", "test3").execute().block(TIMEOUT));
        Assert.assertEquals(2, listener.modified.getAndSet(0));
        Assert.assertEquals(2, listener.beforeModify.getAndSet(0));
        Assert.assertEquals(Integer.valueOf(1), listener.beforeById.get(first.getId()).getAge());
        Assert.assertEquals(Integer.valueOf(2), listener.beforeById.get(second.getId()).getAge());
        Assert.assertEquals(Integer.valueOf(3), repository.findById(first.getId()).block(TIMEOUT).getAge());
        Assert.assertEquals(Integer.valueOf(3), repository.findById(second.getId()).block(TIMEOUT).getAge());
        Assert.assertEquals(Integer.valueOf(2), repository.createDelete().where()
            .in("name", "test2", "test3").execute().block(TIMEOUT));
        Assert.assertEquals(2, listener.deleted.getAndSet(0));
        Assert.assertEquals(2, listener.beforeDelete.getAndSet(0));
        Assert.assertEquals(Integer.valueOf(0), repository.createQuery().count().block(TIMEOUT));
        EventTestEntity saved = EventTestEntity.of("test2", 1);
        Assert.assertEquals(1, repository.save(saved).block(TIMEOUT).getTotal());
        Assert.assertEquals(1, listener.saved.getAndSet(0));
        Assert.assertEquals(1, listener.beforeSave.getAndSet(0));
        Assert.assertEquals("test2", repository.findById(saved.getId()).block(TIMEOUT).getName());
        passed("testInsertBatch：查询/批量新增/更新/删除/save 事件", "查询前=1；新增/修改/删除前后各=2；save 前后各=1");
    }

    @Test
    public void shouldSuppressEntityEventsWithoutSuppressingPersistence() {
        EventTestEntity entity = EventTestEntity.of("test", 1);
        Assert.assertEquals(Integer.valueOf(1), repository.insert(entity)
            .as(EntityEventHelper::setDoNotFireEvent).block(TIMEOUT));
        Assert.assertEquals(0, listener.created.get());
        Assert.assertEquals(0, listener.beforeCreate.get());
        Assert.assertNotNull(repository.findById(entity.getId()).block(TIMEOUT));
        passed("testDoNotFire：禁用事件", "beforeCreate=0，created=0，数据仍正常落库");
    }
}
