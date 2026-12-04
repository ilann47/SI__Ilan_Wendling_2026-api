package com.kaneko.estacionamento.financeiro;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.kaneko.estacionamento.fiscal.NotaEntrada;
import com.kaneko.estacionamento.fiscal.NotaEntradaRepository;
import com.kaneko.estacionamento.fornecedor.Fornecedor;
import com.kaneko.estacionamento.fornecedor.FornecedorRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Teste de integracao do titulo a pagar — lancamento manual, consulta, baixa
 * parcial/total e cancelamento.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ContaPagarControllerTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private FornecedorRepository fornecedorRepository;
    @Autowired
    private NotaEntradaRepository notaEntradaRepository;
    @Autowired
    private ContaPagarRepository contaPagarRepository;

    private Fornecedor fornecedor;
    private Long fornecedorId;

    @BeforeEach
    void setup() {
        fornecedor = new Fornecedor();
        fornecedor.setNome("Fornecedor Z");
        fornecedor.setDocumento("99888777000166");
        fornecedor = fornecedorRepository.save(fornecedor);
        fornecedorId = fornecedor.getId();
    }

    private Number criar(String valorOriginal) throws Exception {
        String json = "{ \"fornecedorId\": " + fornecedorId + ", \"valorOriginal\": " + valorOriginal
                + ", \"dataVencimento\": \"2030-12-31\" }";
        String body = mvc.perform(post("/api/contas-pagar")
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    void criaTituloManualEbuscaPorId() throws Exception {
        Number id = criar("800.00");
        mvc.perform(get("/api/contas-pagar/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fornecedorNome").value("Fornecedor Z"))
                .andExpect(jsonPath("$.valorTotal").value(800.00))
                .andExpect(jsonPath("$.situacao").value("PENDENTE"));
    }

    @Test
    void listaTitulos() throws Exception {
        criar("100.00");
        criar("200.00");
        mvc.perform(get("/api/contas-pagar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void baixaParcialMudaSituacaoParaParcial() throws Exception {
        Number id = criar("1000.00");
        mvc.perform(post("/api/contas-pagar/" + id + "/baixa")
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 400.00 }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("PARCIAL"))
                .andExpect(jsonPath("$.valorPago").value(400.00));
    }

    @Test
    void baixaTotalMudaSituacaoParaPaga() throws Exception {
        Number id = criar("500.00");
        mvc.perform(post("/api/contas-pagar/" + id + "/baixa")
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 500.00 }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("PAGA"))
                .andExpect(jsonPath("$.dataPagamento").isNotEmpty());
    }

    @Test
    void rejeitaBaixaQueExcedeSaldoCom409() throws Exception {
        Number id = criar("100.00");
        mvc.perform(post("/api/contas-pagar/" + id + "/baixa")
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"valor\": 200.00 }"))
                .andExpect(status().isConflict());
    }

    @Test
    void cancelaTitulo() throws Exception {
        Number id = criar("50.00");
        mvc.perform(post("/api/contas-pagar/" + id + "/cancelamento"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CANCELADA"));
    }

    @Test
    void retorna404QuandoFornecedorNaoExiste() throws Exception {
        String json = "{ \"fornecedorId\": 999999, \"valorOriginal\": 100.00, \"dataVencimento\": \"2030-12-31\" }";
        mvc.perform(post("/api/contas-pagar")
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isNotFound());
    }

    @Test
    void filtrosResumoEHistoricoIncluemTodasAsPaginas() throws Exception {
        criar("100.00");
        criar("200.00");
        mvc.perform(get("/api/contas-pagar").param("size", "1")
                        .param("origem", "MANUAL").param("situacao", "PENDENTE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].origem.tipo").value("MANUAL"));
        mvc.perform(get("/api/contas-pagar/resumo").param("origem", "MANUAL"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantidade").value(2))
                .andExpect(jsonPath("$.valorTotal").value(300)).andExpect(jsonPath("$.saldo").value(300));
        mvc.perform(get("/api/contas-pagar").param("search", "nao-existe"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void baixaIdempotenteMantemUmLancamentoERejeitaReusoComOutroValor() throws Exception {
        Number id = criar("100.00");
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/contas-pagar/" + id + "/baixa")
                            .header("Idempotency-Key", "baixa-unica")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"valor\":40,\"data\":\"2030-01-01\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.valorPago").value(40))
                    .andExpect(jsonPath("$.saldo").value(60));
        }
        mvc.perform(get("/api/contas-pagar/" + id + "/baixas"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].valor").value(40));
        mvc.perform(post("/api/contas-pagar/" + id + "/baixa")
                        .header("Idempotency-Key", "baixa-unica")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"valor\":10}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/contas-pagar/" + id + "/cancelamento"))
                .andExpect(status().isConflict());
    }

    @Test
    void retorna404QuandoNaoEncontrado() throws Exception {
        mvc.perform(get("/api/contas-pagar/999999")).andExpect(status().isNotFound());
    }

    @Test
    void expoeNumeroModeloESerieDaNotaDeEntradaNaListagemEDetalhe() throws Exception {
        NotaEntrada nota = new NotaEntrada();
        nota.setFornecedor(fornecedor);
        nota.setNumero("123");
        nota.setModelo("55");
        nota.setSerie("1");
        nota.setDataEmissao(LocalDate.of(2026, 11, 20));
        nota = notaEntradaRepository.saveAndFlush(nota);

        ContaPagar conta = new ContaPagar();
        conta.setFornecedor(fornecedor);
        conta.setNotaEntrada(nota);
        conta.setNumeroParcela(1);
        conta.setTotalParcelas(2);
        conta.setValorOriginal(new BigDecimal("250.00"));
        conta.setValorTotal(new BigDecimal("250.00"));
        conta.setDataEmissao(LocalDate.of(2026, 11, 20));
        conta.setDataVencimento(LocalDate.of(2026, 12, 20));
        conta = contaPagarRepository.saveAndFlush(conta);

        mvc.perform(get("/api/contas-pagar").param("origem", "NOTA_ENTRADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].notaEntradaId").value(nota.getId()))
                .andExpect(jsonPath("$.content[0].notaEntradaNumero").value("123"))
                .andExpect(jsonPath("$.content[0].notaEntradaModelo").value("55"))
                .andExpect(jsonPath("$.content[0].notaEntradaSerie").value("1"));

        mvc.perform(get("/api/contas-pagar/" + conta.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notaEntradaNumero").value("123"))
                .andExpect(jsonPath("$.notaEntradaModelo").value("55"))
                .andExpect(jsonPath("$.notaEntradaSerie").value("1"));
    }

    @Test
    void retorna400QuandoFornecedorOuValorAusente() throws Exception {
        mvc.perform(post("/api/contas-pagar")
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"dataVencimento\": \"2030-12-31\" }"))
                .andExpect(status().isBadRequest());
    }
}
