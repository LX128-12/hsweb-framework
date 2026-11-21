package org.hswebframework.web.crud.configuration.kingbaseES.xa;

import com.atomikos.icatch.config.Configuration;
import com.atomikos.jdbc.AtomikosDataSourceBean;
import org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture.FrameworkXaApplication;
import org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture.FrameworkXaApplication.*;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import javax.sql.XAConnection;
import javax.sql.XADataSource;
import javax.transaction.xa.XAResource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

/** Separate JVM exercising the real auto-configuration and annotated Framework CRUD. */
public final class FrameworkXaRecoveryProcess {
    public static void main(String[] args) {
        try {
            run(args);
            System.exit(0);
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }

    private static void run(String[] args) throws Exception {
        String stage = args[0], logs = args[1], name = args[2], id = args[3];
        System.setProperty("com.atomikos.icatch.threaded_2pc", "false");
        System.setProperty("com.atomikos.icatch.default_jta_timeout", "3000");
        System.setProperty("com.atomikos.icatch.max_timeout", "3000");
        System.setProperty("com.atomikos.icatch.recovery_delay", "500");
        System.setProperty("com.atomikos.icatch.checkpoint_interval", "1");
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(FrameworkXaApplication.class)
            .web(WebApplicationType.NONE).run(
                "--spring.r2dbc.url=r2dbc:h2:mem:///framework_recovery_" + name,
                "--spring.r2dbc.username=sa", "--spring.r2dbc.password=",
                "--easyorm.dialect=h2", "--easyorm.default-schema=PUBLIC", "--easyorm.auto-ddl=false",
                "--easyorm.xa.enabled=true", "--easyorm.xa.default-datasource=users",
                "--easyorm.xa.transaction-manager-id=" + name, "--easyorm.xa.log-directory=" + logs,
                "--easyorm.xa.datasources.users.url=" + args[4],
                "--easyorm.xa.datasources.users.username=system", "--easyorm.xa.datasources.users.password=1234",
                "--easyorm.xa.datasources.users.dialect=kingbase-mysql",
                "--easyorm.xa.datasources.authorizations.url=" + args[5],
                "--easyorm.xa.datasources.authorizations.username=system", "--easyorm.xa.datasources.authorizations.password=1234",
                "--easyorm.xa.datasources.authorizations.dialect=kingbase-oracle",
                "--easyorm.xa.datasources.authorizations.entities[0]="
                    + "org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture.FrameworkXaAuthorization")) {
            KingbaseJdbcXaResources resources = context.getBean(KingbaseJdbcXaResources.class);
            if (stage.startsWith("crash-")) {
                AtomicInteger prepared = new AtomicInteger(), committed = new AtomicInteger();
                for (String resource : new String[]{"users", "authorizations"}) {
                    AtomikosDataSourceBean pool = (AtomikosDataSourceBean) resources.getDataSource(resource);
                    XADataSource delegate = pool.getXaDataSource();
                    pool.close();
                    pool.setXaDataSource((XADataSource) Proxy.newProxyInstance(XADataSource.class.getClassLoader(),
                        new Class<?>[]{XADataSource.class}, (proxy, method, parameters) -> {
                            Object result = invoke(delegate, method, parameters);
                            if (!(result instanceof XAConnection)) return result;
                            XAConnection connection = (XAConnection) result;
                            XAResource original = connection.getXAResource();
                            XAResource observed = (XAResource) Proxy.newProxyInstance(XAResource.class.getClassLoader(),
                                new Class<?>[]{XAResource.class}, (p, operation, values) -> {
                                    Object value = invoke(original, operation, values);
                                    if ("prepare".equals(operation.getName()) && prepared.incrementAndGet() == 2
                                        && "crash-prepared".equals(stage)) {
                                        System.out.println("HALT: both real Kingbase branches prepared");
                                        System.out.flush();
                                        Runtime.getRuntime().halt(74);
                                    }
                                    if ("commit".equals(operation.getName()) && Boolean.FALSE.equals(values[1])
                                        && committed.incrementAndGet() == 1 && "crash-commit".equals(stage)) {
                                        System.out.println("HALT: first real Kingbase branch committed");
                                        System.out.flush();
                                        Runtime.getRuntime().halt(73);
                                    }
                                    return value;
                                });
                            return Proxy.newProxyInstance(XAConnection.class.getClassLoader(), new Class<?>[]{XAConnection.class},
                                (p, operation, values) -> "getXAResource".equals(operation.getName())
                                    ? observed : invoke(connection, operation, values));
                        }));
                    pool.init();
                }
                context.getBean(BusinessService.class).create(id, id);
                throw new AssertionError("The requested crash point was not reached");
            }

            boolean shouldExist = "recover-commit".equals(stage);
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
            while (System.nanoTime() < deadline) {
                Configuration.getRecoveryService().performRecovery();
                boolean user = context.getBean(UserService.class).findById(id).isPresent();
                boolean authorization = context.getBean(AuthorizationService.class).findById(id).isPresent();
                boolean pending = false;
                for (String resource : new String[]{"users", "authorizations"}) {
                    pending |= ((Number) resources.getExecutor(resource).select(
                        "SELECT count(*) AS total FROM pg_prepared_xacts").get(0).values().iterator().next()).intValue() != 0;
                }
                if (user == shouldExist && authorization == shouldExist && !pending) {
                    System.out.println("RECOVERED Framework XA: records present=" + shouldExist);
                    return;
                }
                Thread.sleep(250);
            }
            throw new AssertionError("Framework XA recovery did not finish within 20 seconds");
        }
    }

    private static Object invoke(Object target, Method method, Object[] values) throws Throwable {
        try {
            return method.invoke(target, values);
        } catch (InvocationTargetException failure) {
            throw failure.getCause();
        }
    }
}
