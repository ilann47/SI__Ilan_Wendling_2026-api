package com.kaneko.estacionamento.common.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kaneko.estacionamento.usuario.PerfilUsuario;
import com.kaneko.estacionamento.usuario.UsuarioService;
import com.kaneko.estacionamento.usuario.dto.UsuarioRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
        "app.security.enabled=true",
        "app.auth.rate-limit.enabled=true",
        "app.auth.rate-limit.max-attempts=3",
        "app.auth.rate-limit.window-seconds=60"
})
@AutoConfigureMockMvc
@Transactional
class AuthRateLimitTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UsuarioService usuarioService;
    @Autowired
    private AuthRateLimiter rateLimiter;

    @BeforeEach
    void setup() {
        rateLimiter.limpar();
        usuarioService.criar(new UsuarioRequest(
                "Operador Rate Limit", "operador.rl", "senha123",
                null, null, PerfilUsuario.OPERADOR));
    }

    @Test
    void bloqueiaLoginCom429AposExcederTentativasNaJanela() throws Exception {
        String payload = "{\"login\":\"operador.rl\",\"senha\":\"errada\"}";
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"  OPERADOR.RL  \",\"senha\":\"senha123\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.title").value("Muitas requisicoes"));
    }

    @Test
    void bloqueiaCadastroPublicoCom429AposExcederTentativasPorIp() throws Exception {
        for (int i = 1; i <= 3; i++) {
            mvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "nome": "Conta %d",
                                      "login": "conta.rl.%d",
                                      "email": "conta.rl.%d@example.com",
                                      "senha": "senha-segura-123"
                                    }
                                    """.formatted(i, i, i)))
                    .andExpect(status().isCreated());
        }

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome": "Conta Excedente",
                                  "login": "conta.rl.4",
                                  "email": "conta.rl.4@example.com",
                                  "senha": "senha-segura-123"
                                }
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.status").value(429));
    }
}
