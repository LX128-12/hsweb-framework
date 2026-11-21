package org.hswebframework.web.crud.configuration.kingbaseES.xa;

import com.kingbase8.xa.KBXADataSource;
import org.hswebframework.ezorm.rdb.xa.XADataSourceUtil;
import org.junit.Before;
import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/** Real process termination and restart; no successful demo records are removed. */
public class KingbaseFrameworkXaRecoveryIT {
    private final String[] urls = {
        System.getProperty("kingbase.xa.mysql.url", "jdbc:kingbase8://127.0.0.1:54321/test"),
        System.getProperty("kingbase.xa.oracle.url", "jdbc:kingbase8://127.0.0.1:54322/test")
    };
    private final String[] tables = {"fw_xa_user", "fw_xa_authorization"};

    @Before
    public void prepareTables() throws Exception {
        for (int i = 0; i < urls.length; i++) {
            try (Connection connection = source(i).getConnection(); var statement = connection.createStatement()) {
                statement.execute("CREATE TABLE IF NOT EXISTS public.\"" + tables[i] + "\" "
                    + "(id varchar(64) PRIMARY KEY, " + (i == 0 ? "username" : "user_id") + " varchar(64))");
            }
        }
    }

    @Test
    public void restartCompletesCommitAfterOneFrameworkDatabaseCommitted() throws Exception {
        recover("crash-commit", "recover-commit", 73, 1);
    }

    @Test
    public void restartRollsBackPreparedFrameworkWritesWithoutCommitDecision() throws Exception {
        recover("crash-prepared", "recover-rollback", 74, 0);
    }

    private void recover(String crash, String recovery, int expectedExit, int expectedRows) throws Exception {
        String id = "fw-recovery-" + UUID.randomUUID();
        String manager = "fwrec-" + UUID.randomUUID().toString().substring(0, 8);
        Path directory = Files.createDirectories(Path.of("target", "framework-xa-recovery", manager));
        assertEquals(expectedExit, process(crash, directory, manager, id));
        int pending = pending(0) + pending(1);
        if (expectedRows == 1) {
            assertEquals("One real branch must remain prepared", 1, pending);
            assertEquals("One real database must have committed before the crash", 1, count(0, id) + count(1, id));
        } else {
            assertEquals("Both real branches must be prepared before the crash", 2, pending);
            assertEquals(0, count(0, id) + count(1, id));
        }
        assertEquals(0, process(recovery, directory, manager, id));
        for (int i = 0; i < urls.length; i++) {
            assertEquals(expectedRows, count(i, id));
            assertEquals("Recovery must leave no prepared branches", 0, pending(i));
        }
        System.out.println("Framework XA 重启恢复通过：" + recovery + "，ID=" + id);
    }

    private int process(String stage, Path directory, String manager, String id) throws Exception {
        Path log = directory.resolve(stage + ".log");
        Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp", System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
            FrameworkXaRecoveryProcess.class.getName(), stage, directory.resolve("transactions").toAbsolutePath().toString(),
            manager, id, urls[0], urls[1])
            .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if (!process.waitFor(45, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            fail("Recovery subprocess timed out: " + log.toAbsolutePath());
        }
        int exit = process.exitValue();
        if (exit != 0 && exit != 73 && exit != 74) fail(Files.readString(log));
        return exit;
    }

    private KBXADataSource source(int database) {
        return XADataSourceUtil.createKingbase(urls[database], "system", "1234");
    }

    private int count(int database, String id) throws Exception {
        try (Connection connection = source(database).getConnection(); var statement = connection.prepareStatement(
            "SELECT count(*) FROM public.\"" + tables[database] + "\" WHERE id = ?")) {
            statement.setString(1, id);
            try (var result = statement.executeQuery()) { result.next(); return result.getInt(1); }
        }
    }

    private int pending(int database) throws Exception {
        try (Connection connection = source(database).getConnection(); var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT count(*) FROM pg_prepared_xacts")) {
            result.next(); return result.getInt(1);
        }
    }
}
