package ru.yandex.practicum.order.exception;

import feign.FeignException;

public class DependencyUnavailableException extends RuntimeException {
    public DependencyUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public static RuntimeException from(String message, Throwable cause) {
        // Отказ в запросе (например, 404 или 409) не означает недоступность сервиса.
        for (Throwable error = cause; error != null; error = error.getCause()) {
            if (error instanceof FeignException.FeignClientException rejected) {
                return rejected;
            }
        }
        return new DependencyUnavailableException(message, cause);
    }
}
