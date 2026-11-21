package org.hswebframework.web.crud.service;

import org.hswebframework.web.api.crud.entity.QueryParamEntity;
import org.hswebframework.web.crud.configuration.kingbaseES.KingbaseFrameworkTestSupport;
import org.hswebframework.web.crud.entity.TestTreeSortEntity;
import org.hswebframework.web.exception.ValidationException;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** R2DBC equivalents of ReactiveTreeSortEntityServiceTest using its actual entity and service. */
public abstract class AbstractKingbaseTreeServiceIntegrationTests extends KingbaseFrameworkTestSupport {
    private TestTreeSortEntityService trees;

    @Before
    public void resetTrees() {
        trees = context.getBean(TestTreeSortEntityService.class);
        trees.getRepository().createDelete().notNull("id").execute().block(TIMEOUT);
    }

    private TestTreeSortEntity node(String id, String name) {
        TestTreeSortEntity entity = new TestTreeSortEntity();
        entity.setId(id);
        entity.setName(name);
        return entity;
    }

    private void passed(String scene, Object actual) {
        System.out.println("[树形服务 验证通过] 模式=" + mode() + "，场景=" + scene + "，实际=" + actual);
    }

    @Test
    public void shouldCreateDefaultIdAndTreeMetadata() {
        TestTreeSortEntity root = node(null, "Simple-test");
        Assert.assertEquals(Integer.valueOf(1), trees.insert(root).block(TIMEOUT));
        Assert.assertNotNull(root.getId());
        TestTreeSortEntity actual = trees.findById(root.getId()).block(TIMEOUT);
        Assert.assertNotNull(actual);
        Assert.assertEquals("Simple-test", actual.getName());
        Assert.assertEquals("test", actual.getDefaultTest());
        Assert.assertNotNull(actual.getPath());
        Assert.assertNotNull(actual.getLevel());
        passed("testCreateDefaultId：自动主键及树元数据", "id=" + actual.getId() + ",path=" + actual.getPath()
            + ",level=" + actual.getLevel());
    }

    @Test
    public void shouldCrudNestedTreeAndIncludeParents() {
        TestTreeSortEntity root = node("Crud-test", "Crud-test");
        TestTreeSortEntity child = node(null, "Crud-test2");
        root.setChildren(Arrays.asList(child));
        Assert.assertEquals(Integer.valueOf(2), trees.insert(root).block(TIMEOUT));
        Assert.assertEquals(2, trees.save(root).block(TIMEOUT).getTotal());
        Assert.assertEquals(1, trees.queryResultToTree(QueryParamEntity.of().and("id", "like", "Crud-%"))
            .block(TIMEOUT).size());
        // 子节点使用自动主键，官方 ID 前缀条件不包含子节点；完整树需同时选中父子记录。
        List<TestTreeSortEntity> result = trees.queryResultToTree(QueryParamEntity.of().and("name", "like", "Crud-%"))
            .block(TIMEOUT);
        Assert.assertEquals(1, result.size());
        Assert.assertEquals(root.getId(), result.get(0).getId());
        Assert.assertEquals(1, result.get(0).getChildren().size());
        Assert.assertEquals(child.getId(), result.get(0).getChildren().get(0).getId());
        Assert.assertEquals(root.getId(), trees.findById(child.getId()).block(TIMEOUT).getParentId());
        List<String> parents = trees.queryIncludeParent(Arrays.asList(child.getId())).map(TestTreeSortEntity::getId)
            .collectList().block(TIMEOUT);
        Assert.assertEquals(2, parents.size());
        Assert.assertTrue(parents.containsAll(Arrays.asList(root.getId(), child.getId())));
        Assert.assertEquals(Integer.valueOf(2), trees.deleteById(root.getId()).block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(0), trees.createQuery().count().block(TIMEOUT));
        passed("testCrud：嵌套新增/save/树形回读/祖先查询/级联删除", "父子共 2 条，树 1 棵，删除 2 条");
    }

    @Test
    public void shouldMoveSubtreeAndRewriteDescendantPaths() {
        TestTreeSortEntity oldRoot = node("test_p1", "test1");
        TestTreeSortEntity newRoot = node("test_p0", "test0");
        TestTreeSortEntity child = node("test_p2", "test2");
        child.setParentId(oldRoot.getId());
        TestTreeSortEntity grandchild = node("test_p3", "test3");
        grandchild.setParentId(child.getId());
        Assert.assertEquals(4, trees.save(Arrays.asList(oldRoot, newRoot, child, grandchild)).block(TIMEOUT).getTotal());
        String previousPath = trees.findById(child.getId()).block(TIMEOUT).getPath();
        child.setChildren(null);
        child.setParentId(newRoot.getId());
        trees.save(Arrays.asList(child)).block(TIMEOUT);
        TestTreeSortEntity moved = trees.findById(child.getId()).block(TIMEOUT);
        TestTreeSortEntity descendant = trees.findById(grandchild.getId()).block(TIMEOUT);
        String newRootPath = trees.findById(newRoot.getId()).block(TIMEOUT).getPath();
        Assert.assertEquals(newRoot.getId(), moved.getParentId());
        Assert.assertNotEquals(previousPath, moved.getPath());
        Assert.assertTrue(moved.getPath().startsWith(newRootPath));
        Assert.assertTrue(descendant.getPath().startsWith(moved.getPath()));
        Assert.assertEquals(child.getId(), descendant.getParentId());
        List<String> descendants = trees.queryIncludeChildren(Arrays.asList(newRoot.getId()))
            .map(TestTreeSortEntity::getId).collectList().block(TIMEOUT);
        Assert.assertEquals(3, descendants.size());
        Assert.assertTrue(descendants.containsAll(Arrays.asList(newRoot.getId(), child.getId(), grandchild.getId())));
        Assert.assertEquals(Arrays.asList(oldRoot.getId()), trees.queryIncludeChildren(Arrays.asList(oldRoot.getId()))
            .map(TestTreeSortEntity::getId).collectList().block(TIMEOUT));
        passed("testChangeParent：移动子树和后代路径同步", descendants + ",新路径=" + moved.getPath());
    }

    @Test
    public void shouldPreserveExistingPathWhenSavingNullPath() {
        TestTreeSortEntity root = node("test_path", "test-path");
        trees.save(root).block(TIMEOUT);
        String original = root.getPath();
        Assert.assertNotNull(original);
        root.setPath(null);
        trees.save(root).block(TIMEOUT);
        Assert.assertEquals(original, trees.findById(root.getId()).block(TIMEOUT).getPath());
        Assert.assertEquals(Integer.valueOf(1), trees.createQuery().count().block(TIMEOUT));
        passed("testSave：保存空 path 保留已有路径", original);
    }

    @Test
    public void shouldRejectMissingParentAndAllowParentInSameBatch() {
        TestTreeSortEntity child = node("NotExistParentIdTest", "NotExistParentIdTest");
        child.setParentId("NotExistParentId");
        StepVerifier.create(trees.insert(child)).expectError(ValidationException.class).verify(TIMEOUT);
        Assert.assertEquals(Integer.valueOf(0), trees.createQuery().count().block(TIMEOUT));
        TestTreeSortEntity parent = node("NotExistParentId", "NotExistParentId");
        Assert.assertEquals(2, trees.save(Flux.just(child, parent)).block(TIMEOUT).getTotal());
        TestTreeSortEntity loaded = trees.findById(child.getId()).block(TIMEOUT);
        Assert.assertEquals(parent.getId(), loaded.getParentId());
        Assert.assertTrue(loaded.getPath().startsWith(trees.findById(parent.getId()).block(TIMEOUT).getPath()));
        passed("testNotExistParentId：父节点校验", "缺失父节点抛 ValidationException，不落库；同批父子保存 2 条");
    }

    @Test
    public void shouldRejectCyclicInsertAndSaveWithoutChangingExistingTree() {
        TestTreeSortEntity root = node("testCyclicDependency-root", "testCyclicDependency");
        TestTreeSortEntity child = node("testCyclicDependency-node1", "testCyclicDependency-node1");
        child.setParentId(root.getId());
        root.setParentId(child.getId());
        StepVerifier.create(trees.insert(Flux.just(root, child)))
            .expectErrorMatches(error -> error.getMessage().contains("tree_entity_cyclic_dependency")).verify(TIMEOUT);
        Assert.assertEquals(Integer.valueOf(0), trees.createQuery().count().block(TIMEOUT));
        root.setParentId(null);
        root.setChildren(null);
        child.setChildren(null);
        Assert.assertEquals(Integer.valueOf(2), trees.insert(Flux.just(root, child)).block(TIMEOUT));
        String originalRootPath = trees.findById(root.getId()).block(TIMEOUT).getPath();
        String originalChildPath = trees.findById(child.getId()).block(TIMEOUT).getPath();
        root.setParentId(child.getId());
        root.setChildren(null);
        child.setChildren(null);
        StepVerifier.create(trees.save(Flux.just(root)))
            .expectErrorMatches(error -> error.getMessage().contains("tree_entity_cyclic_dependency")).verify(TIMEOUT);
        TestTreeSortEntity retainedRoot = trees.findById(root.getId()).block(TIMEOUT);
        Assert.assertEquals(originalRootPath, retainedRoot.getPath());
        Assert.assertEquals(originalChildPath, trees.findById(child.getId()).block(TIMEOUT).getPath());
        Assert.assertNotEquals(child.getId(), retainedRoot.getParentId());
        Assert.assertEquals(Integer.valueOf(2), trees.createQuery().count().block(TIMEOUT));
        passed("testCyclicDependency：新增/保存循环依赖", "两次异常均包含 tree_entity_cyclic_dependency，合法树路径和数据保留");
    }

    @Test
    public void shouldCascadeDeleteThroughBothServiceEntryPoints() {
        TestTreeSortEntity root = node("delete-root", "deleteRoot");
        TestTreeSortEntity child = node("delete-node1", "delete-node1");
        child.setParentId(root.getId());
        Assert.assertEquals(2, trees.save(Flux.just(root, child)).block(TIMEOUT).getTotal());
        Assert.assertEquals(Integer.valueOf(2), trees.createDelete().where(TestTreeSortEntity::getId, root.getId())
            .execute().block(TIMEOUT));
        Assert.assertEquals(Integer.valueOf(0), trees.createQuery().count().block(TIMEOUT));
        Assert.assertEquals(2, trees.save(Flux.just(root, child)).block(TIMEOUT).getTotal());
        Assert.assertEquals(Integer.valueOf(2), trees.deleteById(root.getId()).block(TIMEOUT));
        Assert.assertNull(trees.findById(root.getId()).block(TIMEOUT));
        Assert.assertNull(trees.findById(child.getId()).block(TIMEOUT));
        passed("testDelete：两种级联删除入口", "createDelete 和 deleteById 均删除父子 2 条");
    }

    @Test
    public void shouldQueryChildrenWithOfficialCustomTermBuilder() {
        TestTreeSortEntity root = node("ChildQuery", "ChildQuery");
        TestTreeSortEntity child = node("ChildQuery2", "ChildQuery2");
        child.setParentId(root.getId());
        TestTreeSortEntity other = node("ChildQuery3", "ChildQuery3");
        Assert.assertEquals(3, trees.save(Flux.just(root, child, other)).block(TIMEOUT).getTotal());
        List<String> result = trees.createQuery().accept("id", "test-child", root.getId()).fetch()
            .map(TestTreeSortEntity::getId).collectList().block(TIMEOUT);
        Assert.assertEquals(2, result.size());
        Assert.assertTrue(result.containsAll(Arrays.asList(root.getId(), child.getId())));
        Assert.assertFalse(result.contains(other.getId()));
        passed("testChild：官方 test-child 自定义条件", result);
    }
}
