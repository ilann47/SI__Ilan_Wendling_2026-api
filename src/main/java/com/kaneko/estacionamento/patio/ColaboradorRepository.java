package com.kaneko.estacionamento.patio;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Repositorio de {@link Colaborador}. E-mail unico por patio; as buscas carregam
 * o patio via {@link EntityGraph}.
 */
public interface ColaboradorRepository extends JpaRepository<Colaborador, Long>,
        JpaSpecificationExecutor<Colaborador> {

    boolean existsByPatioIdAndEmailIgnoreCase(Long patioId, String email);

    boolean existsByPatioIdAndEmailIgnoreCaseAndIdNot(Long patioId, String email, Long id);

    @Override
    @EntityGraph(attributePaths = {"patio"})
    Page<Colaborador> findAll(Specification<Colaborador> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"patio"})
    Optional<Colaborador> findByIdAndPatioOrganizacaoId(Long id, Long organizacaoId);

    @EntityGraph(attributePaths = {"patio"})
    Optional<Colaborador> findByIdAndPatioOrganizacaoIdIsNull(Long id);

    @Override
    @EntityGraph(attributePaths = {"patio"})
    Optional<Colaborador> findById(Long id);
}
