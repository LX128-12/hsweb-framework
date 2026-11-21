package org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture;

import org.hswebframework.web.crud.annotation.EnableEasyormRepository;
import org.hswebframework.web.crud.service.GenericCrudService;
import org.hswebframework.web.crud.service.GenericReactiveCrudService;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

@TestConfiguration(proxyBeanMethods = false)
@EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
@EnableEasyormRepository(value = "org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture", nonReactive = true)
public class FrameworkXaApplication {
    @Bean public UserService xaUserService() { return new UserService(); }
    @Bean public AuthorizationService xaAuthorizationService() { return new AuthorizationService(); }
    @Bean public ReactiveUserService xaReactiveUserService() { return new ReactiveUserService(); }
    @Bean public BusinessService xaBusinessService(UserService users, AuthorizationService authorizations,
                                                   ReactiveUserService reactiveUsers) {
        return new BusinessService(users, authorizations, reactiveUsers);
    }

    public static class UserService extends GenericCrudService<FrameworkXaUser, String> { }
    public static class AuthorizationService extends GenericCrudService<FrameworkXaAuthorization, String> { }
    public static class ReactiveUserService extends GenericReactiveCrudService<FrameworkXaUser, String> { }

    public static class BusinessService {
        private final UserService users;
        private final AuthorizationService authorizations;
        private final ReactiveUserService reactiveUsers;

        public BusinessService(UserService users, AuthorizationService authorizations, ReactiveUserService reactiveUsers) {
            this.users = users;
            this.authorizations = authorizations;
            this.reactiveUsers = reactiveUsers;
        }

        @Transactional(transactionManager = "xaTransactionManager", rollbackFor = Throwable.class)
        public void create(String userId, String authorizationId) {
            FrameworkXaUser user = new FrameworkXaUser();
            user.setId(userId);
            user.setUsername("framework_xa_user");
            users.insert(user);
            FrameworkXaAuthorization authorization = new FrameworkXaAuthorization();
            authorization.setId(authorizationId);
            authorization.setUserId(userId);
            authorizations.insert(authorization);
        }

        @Transactional(transactionManager = "transactionManager", rollbackFor = Throwable.class)
        public void businessFailure(String userId, String authorizationId) {
            create(userId, authorizationId);
            throw new IllegalStateException("模拟业务异常");
        }

        @Transactional(transactionManager = "xaTransactionManager", rollbackFor = Throwable.class, timeout = 1)
        public void timeout(String userId, String authorizationId) throws InterruptedException {
            create(userId, authorizationId);
            Thread.sleep(2500);
        }

        @Transactional(transactionManager = "connectionFactoryTransactionManager", rollbackFor = Throwable.class)
        public Mono<Void> reactiveFailure(String id) {
            FrameworkXaUser user = new FrameworkXaUser();
            user.setId(id);
            user.setUsername("reactive_rollback");
            return reactiveUsers.insert(user).then(Mono.error(new IllegalStateException("响应式业务异常")));
        }
    }
}
