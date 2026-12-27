package com.minibank.concurrency;

import com.minibank.model.Account;
import java.io.File;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConcurrencyDemoTest {
    @Test
    void oppositeTransfers() throws Exception {
        run(OppositeTransfer.class, "before");
        run(OppositeTransfer.class, "after");
    }

    @Test
    void flagVisibility() throws Exception {
        run(RunningFlag.class, "before");
        run(RunningFlag.class, "after");
    }

    private void run(Class<?> demo, String stage) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = location(demo) + File.pathSeparator + location(Account.class);
        Process child = new ProcessBuilder(java, "-cp", classpath, demo.getName(), stage)
                .redirectErrorStream(true).start();
        try {
            assertTrue(child.waitFor(15, TimeUnit.SECONDS), "Child JVM timeout: " + demo.getName());
            String output = new String(child.getInputStream().readAllBytes());
            System.out.print(output);
            assertEquals(0, child.exitValue(), output);
        } finally {
            if (child.isAlive()) child.destroyForcibly().waitFor();
        }
    }

    private String location(Class<?> type) throws Exception {
        return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
    }
}
