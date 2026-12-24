package ru.yandex.practicum.collector.controller;

import com.google.protobuf.Empty;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;
import org.apache.kafka.common.errors.RetriableException;
import ru.yandex.practicum.collector.service.EventService;
import ru.yandex.practicum.grpc.telemetry.collector.CollectorControllerGrpc;
import ru.yandex.practicum.grpc.telemetry.event.HubEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

@Slf4j
@GrpcService
@RequiredArgsConstructor
public class EventController extends CollectorControllerGrpc.CollectorControllerImplBase {
    private final EventService service;

    @Override
    public void collectSensorEvent(SensorEventProto request, StreamObserver<Empty> responseObserver) {
        collect(() -> service.collect(request), responseObserver);
    }

    @Override
    public void collectHubEvent(HubEventProto request, StreamObserver<Empty> responseObserver) {
        collect(() -> service.collect(request), responseObserver);
    }

    private void collect(Supplier<CompletableFuture<Void>> publish, StreamObserver<Empty> observer) {
        CompletableFuture<Void> result;
        try {
            result = publish.get();
        } catch (IllegalArgumentException e) {
            log.warn("Invalid event: {}", e.getMessage());
            observer.onError(Status.INVALID_ARGUMENT.withDescription("Invalid event").withCause(e).asRuntimeException());
            return;
        } catch (RuntimeException e) {
            log.error("Failed to process event", e);
            observer.onError(Status.INTERNAL.withDescription("Event processing failed").withCause(e).asRuntimeException());
            return;
        }

        result.whenComplete((ignored, error) -> {
            if (error != null) {
                Throwable cause = error instanceof CompletionException ? error.getCause() : error;
                Status status = cause instanceof RetriableException ? Status.UNAVAILABLE : Status.INTERNAL;
                log.warn("Failed to publish event, returning gRPC status {}", status.getCode());
                observer.onError(status.withDescription("Event delivery failed").withCause(cause).asRuntimeException());
                return;
            }
            observer.onNext(Empty.getDefaultInstance());
            observer.onCompleted();
        });
    }
}
