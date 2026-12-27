package com.minibank.concurrency;

import com.minibank.model.Account;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BalanceRaceTest {
    private static final int THREADS = 64;
    private static final BigDecimal START = BigDecimal.valueOf(1000);
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal EXPECTED = START.add(BigDecimal.valueOf(THREADS));

    static class UnsafeAccount extends Account {
        UnsafeAccount() {
            super(null, "DEMO");
            setBalance(START);
        }

        void deposit(BigDecimal amount) {
            setBalance(getBalance().add(amount));
        }

        void withdraw(BigDecimal amount) {
            setBalance(getBalance().subtract(amount));
        }
    }

    static final class SynchronizedAccount extends UnsafeAccount {
        @Override
        synchronized void deposit(BigDecimal amount) {
            super.deposit(amount);
        }

        @Override
        synchronized void withdraw(BigDecimal amount) {
            super.withdraw(amount);
        }
    }

    @Test
    void reproduceLostUpdatesAndCheckSynchronizedBalance() throws Exception {
        try (var pool = Executors.newFixedThreadPool(THREADS)) {
            var reads = new CyclicBarrier(THREADS);
            var unsafe = new UnsafeAccount() {
                @Override
                public BigDecimal getBalance() {
                    BigDecimal snapshot = super.getBalance();
                    await(reads);
                    return snapshot;
                }

                BigDecimal result() {
                    return super.getBalance();
                }
            };
            runTransfers(pool, unsafe);
            System.out.printf("Race before: threads=%d expected=%s actual=%s%n",
                    THREADS, EXPECTED, unsafe.result());
            assertEquals(START.add(BigDecimal.ONE), unsafe.result());

            for (int round = 1; round <= 10; round++) {
                var safe = new SynchronizedAccount();
                runTransfers(pool, safe);
                System.out.printf("Race after: round=%d threads=%d expected=%s actual=%s%n",
                        round, THREADS, EXPECTED, safe.getBalance());
                assertEquals(EXPECTED, safe.getBalance());
            }
        }
    }

    private void runTransfers(ExecutorService pool, UnsafeAccount account) throws Exception {
        var phase = new CyclicBarrier(THREADS);
        var tasks = new ArrayList<Future<?>>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(pool.submit(() -> {
                await(phase);
                account.deposit(TWO);
                await(phase);
                account.withdraw(BigDecimal.ONE);
            }));
        }
        for (var task : tasks) task.get(20, TimeUnit.SECONDS);
    }

    private static void await(CyclicBarrier barrier) {
        try {
            barrier.await(8, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        } catch (BrokenBarrierException | TimeoutException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
