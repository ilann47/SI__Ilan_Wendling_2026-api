package com.kaneko.estacionamento.geografia;

import com.kaneko.estacionamento.geografia.dto.CidadeRequest;
import com.kaneko.estacionamento.geografia.dto.CidadeResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints REST do cadastro de Cidade ({@code /api/cidades}).
 */
@RestController
@RequestMapping("/api/cidades")
public class CidadeController {

    private final CidadeService service;

    public CidadeController(CidadeService service) {
        this.service = service;
    }

    @GetMapping
    public Page<CidadeResponse> listar(
            @RequestParam(required = false) Long estadoId,
            @RequestParam(required = false) String nome,
            Pageable pageable) {
        return service.listar(estadoId, nome, pageable);
    }

    @GetMapping("/{id}")
    public CidadeResponse buscar(@PathVariable Long id) {
        return CidadeResponse.from(service.buscar(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@rbacGuard.hasRoleAdmin(authentication)")
    public CidadeResponse criar(@Valid @RequestBody CidadeRequest req) {
        return CidadeResponse.from(service.criar(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@rbacGuard.hasRoleAdmin(authentication)")
    public CidadeResponse atualizar(@PathVariable Long id, @Valid @RequestBody CidadeRequest req) {
        return CidadeResponse.from(service.atualizar(id, req));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@rbacGuard.hasRoleAdmin(authentication)")
    public void excluir(@PathVariable Long id) {
        service.excluir(id);
    }
}
