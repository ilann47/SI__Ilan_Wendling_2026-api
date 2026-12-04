package com.kaneko.estacionamento.financeiro;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositorio de {@link ContaReceber}.
 */
public interface ContaReceberRepository extends JpaRepository<ContaReceber, Long> {
    @Query("""
            select c.id from ContaReceber c
            where c.organizacaoId = :org and c.notaSaida.id = :notaId
            order by c.id
            """)
    List<Long> findIdsPorNotaSaida(@Param("org") Long org, @Param("notaId") Long notaId);

    @Query("select c.id from ContaReceber c where c.notaServico.id = :notaId "
            + "and ((:org is null and c.organizacaoId is null) or c.organizacaoId = :org) order by c.id")
    List<Long> findIdsByNotaServicoIdAndOrganizacaoId(
            @Param("notaId") Long notaId,
            @Param("org") Long org);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ContaReceber c where c.id = :id and "
            + "((:org is null and c.organizacaoId is null) or c.organizacaoId = :org)")
    Optional<ContaReceber> buscarParaBaixa(@Param("id") Long id, @Param("org") Long org);

    boolean existsByMensalistaId(Long mensalistaId);

    @Query("""
            select count(c) > 0 from ContaReceber c
            where c.mensalista.id = :mensalistaId
              and c.situacao <> :situacaoIgnorada
              and c.dataVencimento between :inicioMes and :fimMes
            """)
    boolean existeMensalidadeAtivaNaCompetencia(
            @Param("mensalistaId") Long mensalistaId,
            @Param("situacaoIgnorada") SituacaoContaReceber situacaoIgnorada,
            @Param("inicioMes") LocalDate inicioMes,
            @Param("fimMes") LocalDate fimMes);

    @Query(value = """
            SELECT COALESCE(SUM(c.valor_recebido_micros), 0)
            FROM conta_receber c
            WHERE ((CAST(:org AS BIGINT) IS NULL AND c.organizacao_id IS NULL) OR c.organizacao_id = :org)
              AND c.data_recebimento BETWEEN :inicio AND :fim
              AND NOT EXISTS (
                  SELECT 1 FROM baixa_financeira b
                  WHERE b.conta_receber_id = c.id AND b.saldo_anterior = false
              )
            """, nativeQuery = true)
    BigDecimal somarRecebimentosLegadosMicrosSemBaixaNoIntervalo(
            @Param("org") Long organizacaoId,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);

    @EntityGraph(attributePaths = {"cliente", "notaSaida", "notaServico", "formaPagamento"})
    List<ContaReceber> findByNotaSaidaIdAndOrganizacaoId(Long notaSaidaId, Long organizacaoId);
    @EntityGraph(attributePaths = {"cliente", "notaServico", "formaPagamento"})
    List<ContaReceber> findByNotaServicoIdAndOrganizacaoId(Long notaServicoId, Long organizacaoId);
    @EntityGraph(attributePaths = {"cliente", "notaServico", "formaPagamento"})
    List<ContaReceber> findByNotaServicoIdAndOrganizacaoIdIsNull(Long notaServicoId);

    /** Recebimentos efetivados no intervalo — regime de caixa (relatorio 4.27). */
    @EntityGraph(attributePaths = "cliente")
    List<ContaReceber> findByOrganizacaoIdIsNullAndDataRecebimentoBetween(LocalDate inicio, LocalDate fim);
    @EntityGraph(attributePaths = "cliente")
    List<ContaReceber> findByOrganizacaoIdAndDataRecebimentoBetween(
            Long organizacaoId, LocalDate inicio, LocalDate fim);

    /** Titulos a receber em aberto vencendo no intervalo — base do relatorio 4.28. */
    @EntityGraph(attributePaths = "cliente")
    List<ContaReceber> findByOrganizacaoIdIsNullAndSituacaoInAndDataVencimentoBetween(
            Collection<SituacaoContaReceber> situacoes, LocalDate inicio, LocalDate fim);
    @EntityGraph(attributePaths = "cliente")
    List<ContaReceber> findByOrganizacaoIdAndSituacaoInAndDataVencimentoBetween(
            Long organizacaoId, Collection<SituacaoContaReceber> situacoes,
            LocalDate inicio, LocalDate fim);

    @EntityGraph(attributePaths = {"cliente", "notaSaida", "notaServico", "formaPagamento"})
    Page<ContaReceber> findAllByOrganizacaoId(Long organizacaoId, Pageable pageable);
    @EntityGraph(attributePaths = {"cliente", "notaSaida", "notaServico", "formaPagamento"})
    Page<ContaReceber> findAllByOrganizacaoIdIsNull(Pageable pageable);

    @EntityGraph(attributePaths = {"cliente", "notaSaida", "notaServico", "formaPagamento"})
    Optional<ContaReceber> findByIdAndOrganizacaoId(Long id, Long organizacaoId);
    @EntityGraph(attributePaths = {"cliente", "notaSaida", "notaServico", "formaPagamento"})
    Optional<ContaReceber> findByIdAndOrganizacaoIdIsNull(Long id);
}
