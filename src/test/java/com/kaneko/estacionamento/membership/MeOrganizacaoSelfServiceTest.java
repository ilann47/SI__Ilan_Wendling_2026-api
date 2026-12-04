package com.kaneko.estacionamento.membership;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.kaneko.estacionamento.common.security.JwtService;
import com.kaneko.estacionamento.usuario.PerfilUsuario;
import com.kaneko.estacionamento.usuario.UsuarioService;
import com.kaneko.estacionamento.usuario.dto.UsuarioRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "app.security.enabled=true")
@AutoConfigureMockMvc
@Transactional
class MeOrganizacaoSelfServiceTest {

    private static final String ORGANIZACAO_UM = """
            {
              "document": "12.345.678/0001-95",
              "legalName": "Organizacao Propria Um Ltda",
              "tradeName": "Organizacao Um",
              "currency": "BRL",
              "timeZone": "America/Sao_Paulo",
              "region": "BR-SP",
              "plan": "ENTERPRISE"
            }
            """;

    private static final String ORGANIZACAO_DOIS = ORGANIZACAO_UM
            .replace("12.345.678/0001-95", "45.723.174/0001-10")
            .replace("Organizacao Propria Um Ltda", "Organizacao Propria Dois Ltda")
            .replace("Organizacao Um", "Organizacao Dois");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UsuarioService usuarioService;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void usuarioCriaOrganizacaoComMembershipAdminEAtivaSomenteQuandoEscolher() throws Exception {
        ContaRegistrada conta = registrar("selfserve.usuario", "selfserve.usuario@example.com");

        mvc.perform(get("/api/v1/me/organizations").header("Authorization", conta.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        String criacao = mvc.perform(post("/api/v1/me/organizations")
                        .header("Authorization", conta.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORGANIZACAO_UM.replace("America/Sao_Paulo", "America/Manaus")))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().string("ETag", "\"0\""))
                .andExpect(jsonPath("$.organization.status").value("ATIVA"))
                .andExpect(jsonPath("$.organization.document").value("12345678000195"))
                .andExpect(jsonPath("$.membership.userId").value(conta.userId()))
                .andExpect(jsonPath("$.membership.status").value("ATIVO"))
                .andReturn().getResponse().getContentAsString();
        Number organizacaoId = JsonPath.read(criacao, "$.organization.id");

        mvc.perform(get("/api/v1/me").header("Authorization", conta.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Usuario Self Service"))
                .andExpect(jsonPath("$.perfil").value("USUARIO"))
                .andExpect(jsonPath("$.activeOrganization").doesNotExist());
        mvc.perform(get("/api/v1/me/organizations").header("Authorization", conta.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].organizationId").value(organizacaoId.longValue()))
                .andExpect(jsonPath("$[0].timeZone").value("America/Manaus"));

        String ativacao = mvc.perform(post("/api/v1/me/active-organization")
                        .header("Authorization", conta.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + organizacaoId.longValue() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeOrganization.organizationId").value(organizacaoId.longValue()))
                .andReturn().getResponse().getContentAsString();
        String tokenContextual = JsonPath.read(ativacao, "$.token");
        assertThat(jwtService.validar(tokenContextual).organizacaoId()).isEqualTo(organizacaoId.longValue());

        mvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + tokenContextual))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Usuario Self Service"))
                .andExpect(jsonPath("$.perfil").value("USUARIO"))
                .andExpect(jsonPath("$.activeOrganization.organizationId")
                        .value(organizacaoId.longValue()));

        assertThat(jdbc.queryForList("""
                SELECT p.codigo FROM atribuicao_acesso a JOIN papel p ON p.id = a.papel_id
                WHERE a.organizacao_id = ? AND a.revogado_em IS NULL
                """, String.class, organizacaoId.longValue())).containsExactly("ADMIN_ORGANIZACAO");

        var permissoesDeOrganizacao = jdbc.queryForList("SELECT codigo FROM permissao", String.class);
        mvc.perform(get("/api/v1/me/permissions")
                        .header("Authorization", "Bearer " + tokenContextual))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions").value(
                        containsInAnyOrder(permissoesDeOrganizacao.toArray(String[]::new))));

        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + tokenContextual))
                .andExpect(status().isForbidden());
    }

    @Test
    void usuarioPodeCriarOutraOrganizacaoMesmoComContextoAtivo() throws Exception {
        ContaRegistrada conta = registrar("selfserve.multiorg", "selfserve.multiorg@example.com");
        long primeiraId = criarOrganizacao(conta.authorization(), ORGANIZACAO_UM);
        String ativacao = mvc.perform(post("/api/v1/me/active-organization")
                        .header("Authorization", conta.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + primeiraId + "}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String tokenContextual = "Bearer " + JsonPath.read(ativacao, "$.token");

        criarOrganizacao(tokenContextual, ORGANIZACAO_DOIS);

        mvc.perform(get("/api/v1/me/organizations").header("Authorization", tokenContextual))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void rejeitaDocumentoDuplicadoComConflitoClaro() throws Exception {
        ContaRegistrada conta = registrar("selfserve.duplicado", "selfserve.duplicado@example.com");
        criarOrganizacao(conta.authorization(), ORGANIZACAO_UM);

        mvc.perform(post("/api/v1/me/organizations")
                        .header("Authorization", conta.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORGANIZACAO_UM))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.detail").value("Ja existe uma organizacao com este documento."))
                .andExpect(jsonPath("$.erros.document")
                        .value("Ja existe uma organizacao com este documento."));
    }

    @Test
    void operadorLegadoNaoPodeUsarSelfService() throws Exception {
        var operador = usuarioService.criar(new UsuarioRequest(
                "Operador sem self-service", "operador.sem.selfservice", "senha123",
                null, null, PerfilUsuario.OPERADOR));
        String token = "Bearer " + jwtService.gerarToken(operador);

        mvc.perform(post("/api/v1/me/organizations")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORGANIZACAO_UM))
                .andExpect(status().isForbidden());
    }

    @Test
    void exigeAutenticacaoEDevolveErrosDeValidacaoEstruturados() throws Exception {
        mvc.perform(post("/api/v1/me/organizations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORGANIZACAO_UM))
                .andExpect(status().isUnauthorized());

        ContaRegistrada conta = registrar("selfserve.invalido", "selfserve.invalido@example.com");
        mvc.perform(post("/api/v1/me/organizations")
                        .header("Authorization", conta.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORGANIZACAO_UM.replace(
                                "\"legalName\": \"Organizacao Propria Um Ltda\"",
                                "\"legalName\": \"\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisicao invalida"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.erros.razaoSocial").exists());
    }

    @ParameterizedTest
    @ValueSource(strings = {"00.000.000/0000-00", "11.111.111/1111-11", "12.345.678/0001-90"})
    void rejeitaCnpjInvalidoSemCriarOrganizacao(String documento) throws Exception {
        ContaRegistrada conta = registrar("selfserve.cnpj", "selfserve.cnpj@example.com");

        mvc.perform(post("/api/v1/me/organizations")
                        .header("Authorization", conta.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORGANIZACAO_UM.replace("12.345.678/0001-95", documento)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.erros.document").value("Informe um CNPJ válido."));

        mvc.perform(get("/api/v1/me/organizations").header("Authorization", conta.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void permiteTrocarPropriaSenhaValidandoSenhaAtualENovaSenha() throws Exception {
        ContaRegistrada conta = registrar("selfserve.senha", "selfserve.senha@example.com");

        mvc.perform(post("/api/v1/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"senha-segura-123\",\"newPassword\":\"nova-senha-456\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/me/password")
                        .header("Authorization", conta.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"errada-123\",\"newPassword\":\"nova-senha-456\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.currentPassword").value("A senha atual está incorreta."));

        mvc.perform(post("/api/v1/me/password")
                        .header("Authorization", conta.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"senha-segura-123\",\"newPassword\":\"senha-segura-123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.newPassword").exists());

        mvc.perform(post("/api/v1/me/password")
                        .header("Authorization", conta.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"senha-segura-123\",\"newPassword\":\"12345\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.newPassword").exists());

        mvc.perform(post("/api/v1/me/password")
                        .header("Authorization", conta.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"senha-segura-123\",\"newPassword\":\"nova-senha-456\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"selfserve.senha\",\"senha\":\"senha-segura-123\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"selfserve.senha\",\"senha\":\"nova-senha-456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void openApiPublicaContratoSelfService() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/me/organizations'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/organizations'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/organizations'].post.responses['409']").exists())
                .andExpect(jsonPath("$.components.schemas.MeResponse.properties.nome").exists())
                .andExpect(jsonPath("$.components.schemas.MeResponse.properties.perfil").exists());
    }

    private ContaRegistrada registrar(String login, String email) throws Exception {
        String body = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome": "Usuario Self Service",
                                  "login": "%s",
                                  "email": "%s",
                                  "senha": "senha-segura-123"
                                }
                                """.formatted(login, email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.perfil").value("USUARIO"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.id");
        String token = JsonPath.read(body, "$.token");
        return new ContaRegistrada(id.longValue(), "Bearer " + token);
    }

    private long criarOrganizacao(String authorization, String payload) throws Exception {
        String body = mvc.perform(post("/api/v1/me/organizations")
                        .header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.organization.id");
        return id.longValue();
    }

    private record ContaRegistrada(long userId, String authorization) {
    }
}
