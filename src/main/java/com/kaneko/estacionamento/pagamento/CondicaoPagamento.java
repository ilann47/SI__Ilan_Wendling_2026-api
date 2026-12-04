package com.kaneko.estacionamento.pagamento;

import com.kaneko.estacionamento.common.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import com.kaneko.estacionamento.common.util.MilionesimosConverter;
import jakarta.persistence.Convert;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

/**
 * Condicao de pagamento (raiz do agregado) com suas {@link ParcelaCondicaoPagamento
 * parcelas}. Mapeia a tabela {@code condicao_pagamento}.
 *
 * <p>O nome e unico dentro da organizacao proprietaria. Registros historicos
 * podem permanecer sem owner durante a reconciliacao controlada.
 * As parcelas detalham o vencimento ({@code dias}) e o peso ({@code percentual}) de
 * cada cobranca; quando informadas, a soma dos percentuais deve fechar em 100.
 */
@Entity
@Table(name = "condicao_pagamento")
@Getter
@Setter
public class CondicaoPagamento extends BaseEntity {

    @Column(name = "organizacao_id", updatable = false)
    private Long organizacaoId;

    @Column(name = "nome", nullable = false, length = 100)
    private String nome;

    @Column(name = "numero_parcelas", nullable = false)
    private Integer numeroParcelas = 1;

    @Column(name = "percentual_juros_micros", nullable = false, precision = 10, scale = 0)
    @Convert(converter = MilionesimosConverter.class)
    private BigDecimal percentualJuros = BigDecimal.ZERO;

    @Column(name = "percentual_multa_micros", nullable = false, precision = 10, scale = 0)
    @Convert(converter = MilionesimosConverter.class)
    private BigDecimal percentualMulta = BigDecimal.ZERO;

    @Column(name = "percentual_desconto_micros", nullable = false, precision = 9, scale = 0)
    @Convert(converter = MilionesimosConverter.class)
    private BigDecimal percentualDesconto = BigDecimal.ZERO;

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "condicaoPagamento", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ParcelaCondicaoPagamento> parcelas = new ArrayList<>();

    /**
     * Substitui as parcelas do agregado mantendo a relacao bidirecional: limpa a
     * colecao atual (o {@code orphanRemoval} remove os orfaos) e reassocia cada
     * parcela informada a esta condicao.
     */
    public void setParcelas(List<ParcelaCondicaoPagamento> novasParcelas) {
        this.parcelas.clear();
        if (novasParcelas != null) {
            for (ParcelaCondicaoPagamento parcela : novasParcelas) {
                parcela.setCondicaoPagamento(this);
                this.parcelas.add(parcela);
            }
        }
    }
}
