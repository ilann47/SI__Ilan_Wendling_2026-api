package com.kaneko.estacionamento.relatorio;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kaneko.estacionamento.support.tenant.TenantApiIntegrationTest;
import com.kaneko.estacionamento.support.tenant.TenantFixture;
import com.kaneko.estacionamento.support.tenant.TenantTestSupport;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@TenantApiIntegrationTest
class RelatorioTenantApiTest {
    @Autowired private MockMvc mvc;
    @Autowired private TenantTestSupport tenant;
    @Autowired private RelatorioService service;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private com.kaneko.estacionamento.pessoas.ClienteRepository clientes;
    @Autowired private com.kaneko.estacionamento.fiscal.NotaServicoRepository notasServico;
    private TenantFixture tenantA;
    private TenantFixture tenantB;

    @BeforeEach void setup() throws Exception {
        tenantA=tenant.criarTenantAdmin(); tenantB=tenant.criarTenantAdmin();
    }

    @Test
    void consolidaSomenteDadosDoTenantAtivo() throws Exception {
        criarContaPagar(tenantA,100);
        criarContaPagar(tenantB,900);
        String hoje=LocalDate.now().toString();
        String fim=LocalDate.now().plusDays(30).toString();

        mvc.perform(get("/api/relatorios/contas-a-vencer")
                .header("Authorization",tenantA.tokenContextual())
                .param("inicio",hoje).param("fim",fim))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aPagar.length()").value(1))
                .andExpect(jsonPath("$.aPagar[0].origem").value("CONTA_PAGAR"))
                .andExpect(jsonPath("$.totalAPagar").value(100));
        mvc.perform(get("/api/relatorios/faturamento")
                .header("Authorization",tenantA.tokenContextual()).param("inicio",hoje))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalFaturado").value(0));
        mvc.perform(get("/api/relatorios/patio")
                .header("Authorization",tenantA.tokenContextual())).andExpect(status().isOk());
        mvc.perform(get("/api/relatorios/estoque-minimo")
                .header("Authorization",tenantA.tokenContextual())).andExpect(status().isOk());
        mvc.perform(get("/api/relatorios/mensalistas-ativos")
                .header("Authorization",tenantA.tokenContextual())).andExpect(status().isOk());
    }

    @Test
    void faturamentoLegadoNaoIncluiNotasDeServicoDosTenants() throws Exception {
        var hoje=LocalDate.now();
        var legadoAntes=service.faturamento(null,hoje,hoje);
        criarNotaServico(tenantA,"NFS-REL-A",100);
        criarNotaServico(tenantB,"NFS-REL-B",900);
        org.assertj.core.api.Assertions.assertThat(service.faturamento(null,hoje,hoje).totalFaturado())
                .isEqualByComparingTo(legadoAntes.totalFaturado());
        mvc.perform(get("/api/relatorios/faturamento").header("Authorization",tenantA.tokenContextual())
                .param("inicio",hoje.toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$.servicos").value(100)).andExpect(jsonPath("$.totalFaturado").value(100));
        mvc.perform(get("/api/relatorios/faturamento").header("Authorization",tenantB.tokenContextual())
                .param("inicio",hoje.toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$.servicos").value(900)).andExpect(jsonPath("$.totalFaturado").value(900));
    }

    @Test
    void faturamentoContabilizaBaixaParcialNoRegimeDeCaixaERespeitaFusoDaOrganizacao() throws Exception {
        jdbc.update("UPDATE organizacao SET fuso_horario = 'America/Manaus' WHERE id = ?", tenantA.organizacaoId());
        var cliente = new com.kaneko.estacionamento.pessoas.Cliente();
        cliente.setOrganizacaoId(tenantA.organizacaoId());
        cliente.setNome("Cliente Caixa Parcial");
        cliente.setDocumento("52998224725");
        clientes.saveAndFlush(cliente);

        String tituloBody = mvc.perform(post("/api/contas-receber")
                        .header("Authorization", tenantA.tokenContextual())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteId\":" + cliente.getId()
                                + ",\"valorOriginal\":1000.00,\"dataVencimento\":\""
                                + LocalDate.now().plusDays(15) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long contaId = com.jayway.jsonpath.JsonPath.<Number>read(tituloBody, "$.id").longValue();

        mvc.perform(post("/api/contas-receber/{id}/baixa", contaId)
                        .header("Authorization", tenantA.tokenContextual())
                        .header("Idempotency-Key", "baixa-parcial-relatorio")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\":350.25}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("PARCIAL"));

        LocalDate hojeManaus = LocalDate.now(java.time.ZoneId.of("America/Manaus"));
        mvc.perform(get("/api/relatorios/faturamento")
                        .header("Authorization", tenantA.tokenContextual())
                        .param("inicio", hojeManaus.toString())
                        .param("fim", hojeManaus.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recebimentos").value(350.25));

        mvc.perform(get("/api/relatorios/faturamento")
                        .header("Authorization", tenantB.tokenContextual())
                        .param("inicio", hojeManaus.toString())
                        .param("fim", hojeManaus.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recebimentos").value(0));
    }

    private void criarNotaServico(TenantFixture contexto,String numero,int valor) {
        var cliente=new com.kaneko.estacionamento.pessoas.Cliente();
        cliente.setOrganizacaoId(contexto.organizacaoId()); cliente.setNome("Cliente relatório");
        cliente.setDocumento("90000000001"); clientes.saveAndFlush(cliente);
        var nota=new com.kaneko.estacionamento.fiscal.NotaServico();
        nota.setOrganizacaoId(contexto.organizacaoId()); nota.setCliente(cliente); nota.setNumero(numero);
        nota.setDataEmissao(LocalDate.now()); nota.setValorServico(java.math.BigDecimal.valueOf(valor));
        nota.setValorTotal(java.math.BigDecimal.valueOf(valor));
        nota.setSituacao(com.kaneko.estacionamento.fiscal.SituacaoNotaServico.EMITIDA);
        notasServico.saveAndFlush(nota);
    }

    private void criarContaPagar(TenantFixture fixture,int valor)throws Exception{
        Long fornecedorId = jdbc.queryForObject("""
                INSERT INTO fornecedor(organizacao_id,nome,tipo,documento,limite_credito_micros,ativo,created_at,updated_at)
                VALUES (?,'Fornecedor relatório','JURIDICA','12345678000195',0,true,now(),now())
                RETURNING id
                """, Long.class, fixture.organizacaoId());
        mvc.perform(post("/api/contas-pagar")
                .header("Authorization",fixture.tokenContextual())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fornecedorId\":"+fornecedorId+",\"valorOriginal\":"+valor+","
                        +"\"dataVencimento\":\""+LocalDate.now().plusDays(10)+"\"}"))
                .andExpect(status().isCreated());
    }
}
