package com.kaneko.estacionamento.rbac;

import com.kaneko.estacionamento.common.security.UsuarioAutenticado;
import com.kaneko.estacionamento.rbac.dto.AtribuicaoAcessoResponse;
import com.kaneko.estacionamento.rbac.dto.ConcederPapelRequest;
import com.kaneko.estacionamento.rbac.dto.PermissoesEfetivasResponse;
import com.kaneko.estacionamento.rbac.dto.RevogarPapelRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class RbacController {
    private static final Pattern ETAG = Pattern.compile("^\"(0|[1-9][0-9]*)\"$");
    private final RbacService service;

    public RbacController(RbacService service) {
        this.service = service;
    }

    @GetMapping("/me/permissions")
    @PreAuthorize("@rbacGuard.hasActiveContext(authentication)")
    public PermissoesEfetivasResponse permissoes(@AuthenticationPrincipal UsuarioAutenticado p) {
        List<String> efetivas = !p.possuiOrganizacaoAtiva() ? List.of()
                : (p.permissoesEfetivas() != null
                        ? p.permissoesEfetivas().stream().sorted().toList()
                        : service.permissoes(p.membershipId(), p.organizacaoId()));
        return new PermissoesEfetivasResponse(p.organizacaoId(), efetivas);
    }

    @GetMapping("/organizations/{organizationId}/memberships/{membershipId}/role-assignments")
    @PreAuthorize("@rbacGuard.hasPermission(#organizationId, 'organizations:admin', authentication)"
            + " or @rbacGuard.hasPermission(#organizationId, 'roles:grant', authentication)"
            + " or @rbacGuard.hasPermission(#organizationId, 'roles:revoke', authentication)")
    public List<AtribuicaoAcessoResponse> listarAtribuicoes(
            @PathVariable Long organizationId,
            @PathVariable Long membershipId) {
        return service.listarAtribuicoes(membershipId, organizationId);
    }

    @PostMapping("/organizations/{organizationId}/memberships/{membershipId}/role-assignments")
    @PreAuthorize("@rbacGuard.hasPermission(#organizationId, 'roles:grant', authentication)")
    public ResponseEntity<AtribuicaoAcessoResponse> conceder(@PathVariable Long organizationId,
            @PathVariable Long membershipId, @Valid @RequestBody ConcederPapelRequest request) {
        var r = service.conceder(membershipId, organizationId, request.getRoleCode(),
                request.getValidFrom(), request.getValidUntil());
        return ResponseEntity.status(HttpStatus.CREATED).eTag("\"" + r.version() + "\"").body(r);
    }

    @DeleteMapping("/organizations/{organizationId}/memberships/{membershipId}/role-assignments/{assignmentId}")
    @PreAuthorize("@rbacGuard.hasPermission(#organizationId, 'roles:revoke', authentication)")
    public ResponseEntity<Void> revogar(@PathVariable Long organizationId, @PathVariable Long membershipId,
            @PathVariable Long assignmentId, @RequestHeader(HttpHeaders.IF_MATCH) String ifMatch,
            @Valid @RequestBody RevogarPapelRequest request) {
        var m = ETAG.matcher(ifMatch);
        if (!m.matches()) throw new IllegalArgumentException("If-Match invalido.");
        service.revogar(membershipId, organizationId, assignmentId, Long.parseLong(m.group(1)), request.reason());
        return ResponseEntity.noContent().build();
    }
}
