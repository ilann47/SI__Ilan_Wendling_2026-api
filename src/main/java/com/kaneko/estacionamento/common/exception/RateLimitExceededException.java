package com.kaneko.estacionamento.common.exception;

/**
 * Lancada quando um cliente excede o limite de tentativas permitido na janela
 * de tempo configurada (HTTP 429 Too Many Requests).
 */
public class RateLimitExceededException extends RuntimeException {

    private final long retryAfterSeconds;

    public RateLimitExceededException(String mensagem, long retryAfterSeconds) {
        super(mensagem);
        this.retryAfterSeconds = Math.max(1L, retryAfterSeconds);
    }

    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
