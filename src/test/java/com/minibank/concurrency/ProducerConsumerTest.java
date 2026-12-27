package com.minibank.concurrency;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

class ProducerConsumerTest {
    private static final int PRODUCERS = 4;
    private static final int CONSUMERS = 3;
    private static final int PER_PRODUCER = 2500;
    private static final Transaction STOP = new Transaction(-1);

    private record Transaction(long id) {}

    @Test
    @Timeout(30)
    void processesEveryTransactionExactlyOnce() throws Exception {
        for (int round = 1; round <= 5; round++) {
            runRound(round);
        }
    }

    private void runRound(int round) throws Exception {
        BlockingQueue<Transaction> queue = new ArrayBlockingQueue<>(32);
        ExecutorService pool = Executors.newFixedThreadPool(PRODUCERS + CONSUMERS);
        List<Long> processed = new ArrayList<>();
        try {
            List<Future<List<Long>>> consumers = new ArrayList<>();
            for (int i = 0; i < CONSUMERS; i++) {
                consumers.add(pool.submit(() -> consume(queue)));
            }

            List<Future<Void>> producers = new ArrayList<>();
            for (int i = 0; i < PRODUCERS; i++) {
                long firstId = (long) i * PER_PRODUCER + 1;
                producers.add(pool.submit(() -> {
                    produce(queue, firstId);
                    return null;
                }));
            }

            for (var producer : producers) producer.get();
            for (int i = 0; i < CONSUMERS; i++) queue.put(STOP);
            for (var consumer : consumers) processed.addAll(consumer.get());
        } finally {
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
        }

        int total = PRODUCERS * PER_PRODUCER;
        Set<Long> expected = LongStream.rangeClosed(1, total).boxed().collect(Collectors.toSet());
        Set<Long> unique = new HashSet<>(processed);
        int duplicates = processed.size() - unique.size();
        long missing = expected.stream().filter(id -> !unique.contains(id)).count();
        long unexpected = unique.stream().filter(id -> !expected.contains(id)).count();

        System.out.printf("Round %d: produced=%d processed=%d unique=%d missing=%d duplicates=%d unexpected=%d%n",
                round, total, processed.size(), unique.size(), missing, duplicates, unexpected);

        assertEquals(0, duplicates);
        assertEquals(0, missing);
        assertEquals(0, unexpected);
        assertTrue(queue.isEmpty());
    }

    private void produce(BlockingQueue<Transaction> queue, long firstId) throws InterruptedException {
        for (long id = firstId; id < firstId + PER_PRODUCER; id++) {
            queue.put(new Transaction(id));
        }
    }

    private List<Long> consume(BlockingQueue<Transaction> queue) throws InterruptedException {
        List<Long> processed = new ArrayList<>();
        while (true) {
            Transaction transaction = queue.take();
            if (transaction == STOP) return processed;
            processed.add(transaction.id());
        }
    }
}
