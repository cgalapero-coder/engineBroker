package com.gtech.automaticbroker.enginebroker.service.impl;

import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderCommunicationException;
import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderTimeoutException;
import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderUnavailableException;
import com.gtech.automaticbroker.enginebroker.util.exception.InvalidAiResponseException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Shared timeout and error mapping for structured Ollama chat calls. */
final class OllamaCalls {

    private OllamaCalls() {
    }

    static String await(Future<String> call, Duration timeout) {
        String content;
        try {
            content = call.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            call.cancel(true);
            throw new AiProviderTimeoutException("AI provider timed out", exception);
        } catch (InterruptedException exception) {
            call.cancel(true);
            Thread.currentThread().interrupt();
            throw new AiProviderCommunicationException("AI provider call was interrupted", exception);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (isConnectionFailure(cause)) {
                throw new AiProviderUnavailableException("Ollama is unavailable", cause);
            }
            throw new AiProviderCommunicationException("AI provider call failed", cause);
        }
        if (content == null || content.isBlank()) {
            throw new InvalidAiResponseException("AI provider returned an empty response");
        }
        return content;
    }

    private static boolean isConnectionFailure(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConnectException
                    || cause instanceof NoRouteToHostException
                    || cause instanceof UnknownHostException) {
                return true;
            }
        }
        return false;
    }
}
