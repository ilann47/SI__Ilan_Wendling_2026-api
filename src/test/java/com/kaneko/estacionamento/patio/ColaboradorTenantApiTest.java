package com.kaneko.estacionamento.patio;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.kaneko.estacionamento.support.tenant.TenantApiIntegrationTest;
import com.kaneko.estacionamento.support.tenant.TenantFixture;
import com.kaneko.estacionamento.support.tenant.TenantTestSupport;
import com.kaneko.estacionamento.usuario.PerfilUsuario;
import com.kaneko.estacionamento.usuario.Usuario;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@TenantApiIntegrationTest
class ColaboradorTenantApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TenantTestSupport tenant;

    private TenantFixture tenantA;
    private TenantFixture tenantB;
    private long patioA;
    private long patioB;
    private long patioLegado;

    @BeforeEach
    void setup() throws Exception {
        tenantA = tenant.criarTenantAdmin();
        tenantB = tenant.criarTenantAdmin();
        patioA = inserirPatio(tenantA.organizacaoId(), "Patio Tenant A");
        patioB = inserirPatio(tenantB.organizacaoId(), "Patio Tenant B");
        patioLegado = inserirPatio(null, "Patio Legado");
    }

    @Test
    void isolaColaboradoresEntreTenantsELegadoEExigePermissaoWorkforce() throws Exception {
        String bodyA = mvc.perform(post("/api/colaboradores")
                        .header("Authorization", tenantA.tokenContextual())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(patioA, "Ana Equipe A", "ana@tenanta.test")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.patioId").value(patioA))
                .andExpect(jsonPath("$.status").value("CONVIDADO"))
                .andReturn().getResponse().getContentAsString();
        long colabA = ((Number) JsonPath.read(bodyA, "$.id")).longValue();

        String bodyB = mvc.perform(post("/api/colaboradores")
                        .header("Authorization", tenantB.tokenContextual())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(patioB, "Bruno Equipe B", "bruno@tenantb.test")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long colabB = ((Number) JsonPath.read(bodyB, "$.id")).longValue();

        // Tenant A nao enxerga nem manipula colaborador ou patio do Tenant B ou legado
        mvc.perform(get("/api/colaboradores").header("Authorization", tenantA.tokenContextual()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(colabA));
        mvc.perform(get("/api/colaboradores/{id}", colabB)
                        .header("Authorization", tenantA.tokenContextual()))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/colaboradores/{id}", colabB)
                        .header("Authorization", tenantA.tokenContextual())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(patioA, "Sabotagem", "sabotagem@test.com")))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/colaboradores/{id}", colabA)
                        .header("Authorization", tenantA.tokenContextual())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(patioB, "Troca Patio Cross-Tenant", "ana@tenanta.test")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/colaboradores")
                        .header("Authorization", tenantA.tokenContextual())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(patioLegado, "Vincular Legado", "legado@tenanta.test")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/colaboradores/{id}", colabB)
                        .header("Authorization", tenantA.tokenContextual()))
                .andExpect(status().isNotFound());

        // Usuario contextual sem workforce:read / workforce:manage recebe 403
        String loginSemPerm = "colab_sem_perm_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        Usuario semPerm = tenant.criarUsuario(loginSemPerm, PerfilUsuario.OPERADOR);
        tenant.criarMembership(tenantA.organizacaoId(), semPerm.getId(), tenantA.tokenContextual());
        String tokenSemPerm = tenant.selecionarOrganizacao(
                tenantA.organizacaoId(), tenant.autenticar(loginSemPerm, "senha123"));
        mvc.perform(get("/api/colaboradores").header("Authorization", tokenSemPerm))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/colaboradores").header("Authorization", tokenSemPerm)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(patioA, "Sem Perm", "semperm@test.com")))
                .andExpect(status().isForbidden());

        // Operador legado sem organizacao opera apenas em patio legado, nunca em patio de tenant
        String loginLegado = "oper_legado_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        tenant.criarUsuario(loginLegado, PerfilUsuario.ADMIN);
        String tokenAdminLegado = tenant.autenticar(loginLegado, "senha123");
        mvc.perform(get("/api/colaboradores/{id}", colabA)
                        .header("Authorization", tokenAdminLegado))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/colaboradores")
                        .header("Authorization", tokenAdminLegado)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(patioA, "Invasao Legado", "invasao@test.com")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/colaboradores")
                        .header("Authorization", tokenAdminLegado)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(patioLegado, "Equipe Legada", "equipe@legado.test")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.patioId").value(patioLegado));
    }

    private long inserirPatio(Long organizacaoId, String nome) {
        return jdbc.queryForObject("""
                INSERT INTO patio (organizacao_id, nome, capacidade_vagas, capacidade_operacional,
                                   ativo, version, created_at, updated_at)
                VALUES (?, ?, 50, 50, true, 0, now(), now())
                RETURNING id
                """, Long.class, organizacaoId, nome + " " + UUID.randomUUID());
    }

    private static String payload(long patioId, String nome, String email) {
        return """
                {"patioId":%d,"nome":"%s","email":"%s","perfil":"OPERADOR"}
                """.formatted(patioId, nome, email);
    }
}
