package ru.yandex.practicum.analyzer;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.analyzer.processor.HubEventProcessor;
import ru.yandex.practicum.analyzer.processor.SnapshotProcessor;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnalysisStarter {
    private final HubEventProcessor hubs;
    private final SnapshotProcessor snapshots;
    private final CompletableFuture<Void> closed = new CompletableFuture<>();
    private volatile Thread mainThread;

    public void start() {
        mainThread = Thread.currentThread();
        var worker = CompletableFuture.runAsync(hubs, task -> new Thread(task, "HubEventHandlerThread").start());
        worker.whenComplete((result, error) -> snapshots.stop());
        try {
            snapshots.run();
        } finally {
            hubs.stop();
            worker.whenComplete((result, error) -> closed.complete(null)).join();
        }
    }

    @PreDestroy
    public void stop() {
        hubs.stop();
        snapshots.stop();
        if (mainThread != null && mainThread != Thread.currentThread()) {
            try {
                closed.get(20, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
                log.warn("Could not await Kafka shutdown", e);
            }
        }
    }
}
