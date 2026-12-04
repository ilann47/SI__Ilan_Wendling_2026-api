package com.kaneko.estacionamento.rbac;

import com.kaneko.estacionamento.common.exception.RecursoNaoEncontradoException;
import com.kaneko.estacionamento.common.security.UsuarioAutenticado;
import com.kaneko.estacionamento.membership.MembroOrganizacaoRepository;
import com.kaneko.estacionamento.membership.StatusMembroOrganizacao;
import com.kaneko.estacionamento.usuario.PerfilUsuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("rbacGuard")
public class RbacGuard {
    private final boolean enabled;
    private final RbacService rbac;
    private final MembroOrganizacaoRepository memberships;

    public RbacGuard(@Value("${app.security.enabled:true}") boolean enabled, RbacService rbac,
                     MembroOrganizacaoRepository memberships) {
        this.enabled = enabled;
        this.rbac = rbac;
        this.memberships = memberships;
    }

    public boolean platformAdmin(Authentication auth) {
        if (!enabled) return true;
        UsuarioAutenticado p = principal(auth);
        return p != null && p.perfilLegado() == PerfilUsuario.ADMIN && !p.possuiOrganizacaoAtiva();
    }

    public boolean withoutOrganizationContext(Authentication auth) {
        if (!enabled) return true;
        UsuarioAutenticado p = principal(auth);
        return p != null && p.organizacaoId() == null;
    }

    public boolean hasRoleAdmin(Authentication auth) {
        if (!enabled) return true;
        if (auth == null) return false;
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    public boolean legacyAdmin(Authentication auth) {
        if (!enabled) return true;
        UsuarioAutenticado p = principal(auth);
        return p != null && p.organizacaoId() == null && p.perfilLegado() == PerfilUsuario.ADMIN;
    }

    public boolean legacyOperadorOrAdmin(Authentication auth) {
        if (!enabled) return true;
        UsuarioAutenticado p = principal(auth);
        return p != null && p.organizacaoId() == null
                && (p.perfilLegado() == PerfilUsuario.ADMIN || p.perfilLegado() == PerfilUsuario.OPERADOR);
    }

    public boolean canProvisionOrganization(Authentication auth) {
        if (!enabled) return true;
        UsuarioAutenticado p = principal(auth);
        return p != null && p.perfilLegado() == PerfilUsuario.ADMIN;
    }

    public boolean canSelfProvisionOrganization(Authentication auth) {
        if (!enabled) return true;
        UsuarioAutenticado p = principal(auth);
        return p != null && p.perfilLegado() == PerfilUsuario.USUARIO;
    }

    public boolean hasPermission(Long orgId, String permission, Authentication auth) {
        if (!enabled) return true;
        UsuarioAutenticado p = principal(auth);
        if (p == null || !p.possuiOrganizacaoAtiva()) return false;
        if (!orgId.equals(p.organizacaoId())) {
            throw new RecursoNaoEncontradoException("Organizacao", orgId);
        }
        return possuiPermissao(p, orgId, permission);
    }

    public boolean hasActiveContext(Authentication auth) {
        if (!enabled) return true;
        UsuarioAutenticado p = principal(auth);
        return p != null && p.possuiOrganizacaoAtiva();
    }

    public boolean hasPermissionInActiveContext(String permission, Authentication auth) {
        if (!enabled) return true;
        UsuarioAutenticado p = principal(auth);
        return p != null && p.possuiOrganizacaoAtiva()
                && possuiPermissao(p, p.organizacaoId(), permission);
    }

    public boolean canReadOrganization(Long orgId, Authentication auth) {
        return platformAdmin(auth) || hasPermission(orgId, "organizations:admin", auth);
    }

    public boolean canProvisionMembership(Long orgId, Authentication auth) {
        if (canProvisionOrganization(auth) && memberships.countByOrganizacaoIdAndStatusNot(
                orgId, StatusMembroOrganizacao.ENCERRADO) == 0) return true;
        return hasPermission(orgId, "users:invite", auth);
    }

    private boolean possuiPermissao(UsuarioAutenticado p, Long orgId, String permission) {
        if (p.permissoesEfetivas() != null && orgId.equals(p.organizacaoId())) {
            return p.permissoesEfetivas().contains(permission);
        }
        return rbac.permissoes(p.membershipId(), orgId).contains(permission);
    }

    private static UsuarioAutenticado principal(Authentication auth) {
        return auth != null && auth.getPrincipal() instanceof UsuarioAutenticado p ? p : null;
    }
}
