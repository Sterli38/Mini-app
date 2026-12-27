package com.minibank.concurrency;

import com.minibank.model.Account;
import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.concurrent.*;

public class OppositeTransfer {
    private static final CyclicBarrier BOTH_LOCKED = new CyclicBarrier(2);

    private static void unsafeTransfer(Account from, Account to) throws Exception {
        synchronized (from) {
            BOTH_LOCKED.await(5, TimeUnit.SECONDS);
            synchronized (to) {
                moveOne(from, to);
            }
        }
    }

    private static void orderedTransfer(Account from, Account to) {
        int order = from.getAccountNumber().compareTo(to.getAccountNumber());
        if (order == 0) throw new IllegalArgumentException("Expected distinct account numbers");
        Account first = order < 0 ? from : to;
        Account second = order < 0 ? to : from;
        synchronized (first) {
            synchronized (second) {
                moveOne(from, to);
            }
        }
    }

    private static void moveOne(Account from, Account to) {
        from.setBalance(from.getBalance().subtract(BigDecimal.ONE));
        to.setBalance(to.getBalance().add(BigDecimal.ONE));
    }

    public static void main(String[] args) throws Exception {
        boolean ordered = args[0].equals("after");
        Account a = new Account(null, "A");
        Account b = new Account(null, "B");
        a.setBalance(BigDecimal.valueOf(2000));
        b.setBalance(BigDecimal.valueOf(2000));
        var start = new CyclicBarrier(2);
        var workers = Executors.newFixedThreadPool(2, Thread.ofPlatform().daemon().factory());
        try {
            var left = workers.submit(task(a, b, ordered, start));
            var right = workers.submit(task(b, a, ordered, start));
            if (!ordered) {
                var bean = ManagementFactory.getThreadMXBean();
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
                while (System.nanoTime() < deadline) {
                    long[] ids = bean.findMonitorDeadlockedThreads();
                    if (ids != null) {
                        var names = Arrays.stream(bean.getThreadInfo(ids))
                                .map(info -> info.getThreadName()).sorted().toList();
                        if (!names.equals(java.util.List.of("A->B", "B->A"))) throw new AssertionError(names);
                        System.out.println("Deadlock before: JVM detected cycle " + names);
                        return;
                    }
                    Thread.sleep(20);
                }
                throw new AssertionError("Deadlock not detected");
            }
            left.get(5, TimeUnit.SECONDS);
            right.get(5, TimeUnit.SECONDS);
            if (!a.getBalance().equals(BigDecimal.valueOf(2000)) ||
                    !b.getBalance().equals(BigDecimal.valueOf(2000))) throw new AssertionError();
            System.out.println("Deadlock after: 2000 transfers completed, A=2000 B=2000");
        } finally {
            workers.shutdownNow();
        }
    }

    private static Callable<Void> task(Account from, Account to, boolean ordered, CyclicBarrier start) {
        return () -> {
            Thread.currentThread().setName(from.getAccountNumber() + "->" + to.getAccountNumber());
            start.await(5, TimeUnit.SECONDS);
            if (ordered) {
                for (int i = 0; i < 1000; i++) orderedTransfer(from, to);
            } else {
                unsafeTransfer(from, to);
            }
            return null;
        };
    }
}
