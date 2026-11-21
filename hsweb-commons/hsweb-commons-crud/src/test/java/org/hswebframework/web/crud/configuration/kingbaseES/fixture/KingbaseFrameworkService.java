package org.hswebframework.web.crud.configuration.kingbaseES.fixture;

import org.hswebframework.ezorm.rdb.mapping.ReactiveRepository;
import org.hswebframework.web.api.crud.entity.TransactionManagers;
import org.hswebframework.web.crud.service.GenericReactiveCrudService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

public class KingbaseFrameworkService extends GenericReactiveCrudService<KingbaseFrameworkEntity, String> {
    @Autowired
    private ReactiveRepository<KingbaseFrameworkAuditEntity, String> auditRepository;

    @Transactional(rollbackFor = Throwable.class, transactionManager = TransactionManagers.reactiveTransactionManager)
    public Mono<Void> writeBoth(KingbaseFrameworkEntity entity, boolean fail) {
        return insert(entity)
            .flatMap(count -> {
                KingbaseFrameworkAuditEntity audit = new KingbaseFrameworkAuditEntity();
                audit.setOwnerId(entity.getId());
                return auditRepository.insert(audit);
            })
            .then(Mono.defer(() -> fail ? Mono.error(new ExpectedRollbackException()) : Mono.empty()));
    }

    public static class ExpectedRollbackException extends RuntimeException { }
}
