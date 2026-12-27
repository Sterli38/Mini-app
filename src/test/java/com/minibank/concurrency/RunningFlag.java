package com.minibank.concurrency;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class RunningFlag {
    private static class Plain {
        boolean running = true;
        void spin() {
            while (running) { }
        }
    }

    private static class Visible {
        volatile boolean running = true;
        void spin() {
            while (running) { }
        }
    }

    public static void main(String[] args) throws InterruptedException {
        boolean fixed = args[0].equals("after");
        Plain plain = new Plain();
        Visible visible = new Visible();
        var started = new CountDownLatch(1);
        Thread worker = Thread.ofPlatform().daemon().start(() -> {
            started.countDown();
            if (fixed) visible.spin();
            else plain.spin();
        });
        if (!started.await(3, TimeUnit.SECONDS)) throw new AssertionError("Worker did not start");
        Thread.sleep(400);
        if (fixed) visible.running = false;
        else plain.running = false;
        worker.join(1500);
        boolean timeout = worker.isAlive();
        System.out.printf("Flag %s: running=false, worker=%s%n",
                args[0], timeout ? "timeout (1500 ms)" : "stopped");
        if (fixed && timeout) throw new AssertionError("Volatile reader did not stop");
    }
}
