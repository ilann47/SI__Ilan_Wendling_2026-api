package com.kaneko.estacionamento.financeiro;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BaixaFinanceiraRepository extends JpaRepository<BaixaFinanceira, Long> {
    boolean existsByContaPagarId(Long id);
    boolean existsByContaReceberId(Long id);
    Optional<BaixaFinanceira> findByContaPagarIdAndChave(Long id, String chave);
    Optional<BaixaFinanceira> findByContaReceberIdAndChave(Long id, String chave);
    List<BaixaFinanceira> findByContaPagarIdOrderByIdAsc(Long id);
    List<BaixaFinanceira> findByContaReceberIdOrderByIdAsc(Long id);

    @Query(value = """
            SELECT COALESCE(SUM(b.valor_micros), 0)
            FROM baixa_financeira b
            WHERE b.conta_receber_id IS NOT NULL
              AND b.saldo_anterior = false
              AND ((CAST(:org AS BIGINT) IS NULL AND b.organizacao_id IS NULL) OR b.organizacao_id = :org)
              AND b.created_at >= :inicio AND b.created_at <= :fim
            """, nativeQuery = true)
    BigDecimal somarRecebimentosMicrosNoIntervalo(
            @Param("org") Long organizacaoId,
            @Param("inicio") OffsetDateTime inicio,
            @Param("fim") OffsetDateTime fim);
}
