package com.kaneko.estacionamento.common.security;

import com.kaneko.estacionamento.common.exception.RateLimitExceededException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Limitador de taxa em memoria por janela deslizante para endpoints de autenticacao
 * ({@code /api/auth/login} e {@code /api/auth/register}), combinando IP de origem
 * e chave normalizada.
 */
@Component
public class AuthRateLimiter {

    private final boolean enabled;
    private final int maxAttempts;
    private final long windowNanos;
    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();
    private final AtomicInteger operacoes = new AtomicInteger();

    public AuthRateLimiter(
            @Value("${app.auth.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.auth.rate-limit.max-attempts:10}") int maxAttempts,
            @Value("${app.auth.rate-limit.window-seconds:60}") long windowSeconds) {
        this.enabled = enabled;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.windowNanos = Duration.ofSeconds(Math.max(1L, windowSeconds)).toNanos();
    }

    public void verificarLogin(HttpServletRequest request, String login) {
        if (!enabled) {
            return;
        }
        String ip = extrairIp(request);
        String chave = normalizar(login);
        registrarTentativa("login|" + ip + "|" + chave);
    }

    public void verificarCadastro(HttpServletRequest request, String login) {
        if (!enabled) {
            return;
        }
        String ip = extrairIp(request);
        String chave = normalizar(login);
        // No cadastro publico limita tanto por IP quanto por IP+login normalizado.
        registrarTentativa("register-ip|" + ip);
        if (!chave.isEmpty()) {
            registrarTentativa("register-key|" + ip + "|" + chave);
        }
    }

    public void limpar() {
        buckets.clear();
    }

    private void registrarTentativa(String bucketKey) {
        long agora = System.nanoTime();
        long corte = agora - windowNanos;
        Deque<Long> fila = buckets.computeIfAbsent(bucketKey, k -> new ArrayDeque<>());
        synchronized (fila) {
            while (!fila.isEmpty() && fila.peekFirst() <= corte) {
                fila.pollFirst();
            }
            if (fila.size() >= maxAttempts) {
                long maisAntiga = fila.peekFirst();
                long restanteNanos = Math.max(1L, (maisAntiga + windowNanos) - agora);
                long retryAfter = Math.max(1L, Duration.ofNanos(restanteNanos).toSeconds() + 1L);
                throw new RateLimitExceededException(
                        "Muitas tentativas de autenticação. Aguarde alguns instantes antes de tentar novamente.",
                        retryAfter);
            }
            fila.addLast(agora);
        }
        if ((operacoes.incrementAndGet() & 0xFF) == 0) {
            expurgarInativos(corte);
        }
    }

    private void expurgarInativos(long corte) {
        buckets.forEach((chave, fila) -> {
            synchronized (fila) {
                while (!fila.isEmpty() && fila.peekFirst() <= corte) {
                    fila.pollFirst();
                }
                if (fila.isEmpty()) {
                    buckets.remove(chave, fila);
                }
            }
        });
    }

    private static String extrairIp(HttpServletRequest request) {
        if (request == null || request.getRemoteAddr() == null || request.getRemoteAddr().isBlank()) {
            return "unknown";
        }
        return request.getRemoteAddr().trim();
    }

    private static String normalizar(String valor) {
        return valor == null ? "" : valor.trim().toLowerCase(Locale.ROOT);
    }
}
