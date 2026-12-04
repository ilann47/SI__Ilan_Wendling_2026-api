package com.kaneko.estacionamento.patio;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositorio de {@link Patio}. Filtros dinamicos via
 * {@link JpaSpecificationExecutor}; a busca por id carrega a cidade via
 * {@link EntityGraph}.
 */
public interface PatioRepository extends JpaRepository<Patio, Long>,
        JpaSpecificationExecutor<Patio> {

    @Override
    @EntityGraph(attributePaths = {"cidade"})
    Page<Patio> findAll(Specification<Patio> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"cidade"})
    @Query("select p from Patio p where p.id = :id and p.organizacaoId is null")
    Optional<Patio> findById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"cidade"})
    Optional<Patio> findByIdAndOrganizacaoIdIsNull(Long id);

    @EntityGraph(attributePaths = {"cidade"})
    Optional<Patio> findByIdAndOrganizacaoId(Long id, Long organizacaoId);

    List<Patio> findByOrganizacaoIdAndAtivoTrueOrderByNomeAscIdAsc(Long organizacaoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Patio p where p.id = :id and p.organizacaoId = :org and p.ativo = true")
    Optional<Patio> bloquearAtivo(Long id, Long org);
}
