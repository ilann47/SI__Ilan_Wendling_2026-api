package com.kaneko.estacionamento.usuario;

import com.kaneko.estacionamento.auditoria.AuditoriaService;
import com.kaneko.estacionamento.auditoria.ClasseRetencaoAuditoria;
import com.kaneko.estacionamento.auditoria.RegistrarAuditoriaCommand;
import com.kaneko.estacionamento.common.exception.AutenticacaoException;
import com.kaneko.estacionamento.common.exception.CampoInvalidoException;
import com.kaneko.estacionamento.common.exception.ConflitoException;
import com.kaneko.estacionamento.common.exception.RecursoNaoEncontradoException;
import com.kaneko.estacionamento.common.security.UsuarioAutenticado;
import com.kaneko.estacionamento.common.web.FiltroSpecs;
import com.kaneko.estacionamento.membership.dto.AlterarMinhaSenhaRequest;
import com.kaneko.estacionamento.rh.Funcionario;
import com.kaneko.estacionamento.rh.FuncionarioRepository;
import com.kaneko.estacionamento.usuario.dto.UsuarioRequest;
import com.kaneko.estacionamento.usuario.dto.UsuarioResponse;
import com.kaneko.estacionamento.usuario.dto.UsuarioUpdateRequest;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras de negocio do cadastro de usuarios: unicidade de login/email,
 * vinculo unico por funcionario e hashing BCrypt da senha.
 */
@Service
public class UsuarioService {

    private final UsuarioRepository repository;
    private final FuncionarioRepository funcionarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoria;

    public UsuarioService(UsuarioRepository repository,
                          FuncionarioRepository funcionarioRepository,
                          PasswordEncoder passwordEncoder,
                          AuditoriaService auditoria) {
        this.repository = repository;
        this.funcionarioRepository = funcionarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public Page<UsuarioResponse> listar(PerfilUsuario perfil, Boolean ativo, Pageable pageable) {
        Specification<Usuario> filtro = FiltroSpecs.todos(
                FiltroSpecs.igual("perfil", perfil),
                FiltroSpecs.igual("ativo", ativo));
        return repository.findAll(filtro, pageable).map(UsuarioResponse::from);
    }

    @Transactional(readOnly = true)
    public Usuario buscar(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuario", id));
    }

    @Transactional
    public Usuario criar(UsuarioRequest req) {
        Usuario usuario = new Usuario();
        String login = req.login().trim();
        if (repository.existsByLoginIgnoreCase(login)) {
            throw new ConflitoException("Já existe um usuário com este login.");
        }
        validarEmail(req.email(), null);
        validarFuncionario(req.funcionarioId(), null);
        aplicar(usuario, req.nome(), login, req.email(), req.perfil(), req.funcionarioId());
        usuario.setSenha(passwordEncoder.encode(req.senha()));
        return repository.save(usuario);
    }

    @Transactional
    public Usuario atualizar(Long id, UsuarioRequest req) {
        return atualizar(id, new UsuarioUpdateRequest(
                req.nome(), req.login(), req.senha(), req.email(),
                req.funcionarioId(), req.perfil(), null));
    }

    @Transactional
    public Usuario atualizar(Long id, UsuarioUpdateRequest req) {
        Usuario usuario = buscar(id);
        String login = req.login().trim();
        if (repository.existsByLoginIgnoreCaseAndIdNot(login, id)) {
            throw new ConflitoException("Já existe um usuário com este login.");
        }
        validarEmail(req.email(), id);
        validarFuncionario(req.funcionarioId(), id);
        aplicar(usuario, req.nome(), login, req.email(), req.perfil(), req.funcionarioId());
        if (req.senha() != null && !req.senha().isBlank()) {
            if (req.senha().length() < 6 || req.senha().length() > 72) {
                throw new CampoInvalidoException("senha", "A senha deve ter entre 6 e 72 caracteres.");
            }
            usuario.setSenha(passwordEncoder.encode(req.senha()));
        }
        if (req.ativo() != null) {
            usuario.setAtivo(req.ativo());
        }
        return repository.save(usuario);
    }

    @Transactional
    public void alterarMinhaSenha(UsuarioAutenticado principal, AlterarMinhaSenhaRequest req) {
        if (principal == null || principal.userId() == null) {
            throw new AutenticacaoException("Usuário não autenticado.");
        }
        Usuario usuario = repository.findByIdAndAtivoTrue(principal.userId())
                .orElseThrow(() -> new AutenticacaoException("Usuário não autenticado."));
        if (!passwordEncoder.matches(req.currentPassword(), usuario.getSenha())) {
            throw new CampoInvalidoException("currentPassword", "A senha atual está incorreta.");
        }
        if (passwordEncoder.matches(req.newPassword(), usuario.getSenha())) {
            throw new CampoInvalidoException("newPassword", "A nova senha deve ser diferente da senha atual.");
        }
        usuario.setSenha(passwordEncoder.encode(req.newPassword()));
        repository.saveAndFlush(usuario);
        auditoria.registrar(new RegistrarAuditoriaCommand(
                principal.organizacaoId(), "SENHA_ALTERADA", "USUARIO", usuario.getId(),
                null, null, null, null, Map.of("login", usuario.getLogin()),
                null, null, ClasseRetencaoAuditoria.SEGURANCA));
    }

    @Transactional
    public void excluir(Long id) {
        buscar(id).setAtivo(false);
    }

    private void aplicar(Usuario usuario, String nome, String login, String email,
                         PerfilUsuario perfil, Long funcionarioId) {
        usuario.setNome(nome.trim());
        usuario.setLogin(login);
        usuario.setEmail(email != null && !email.isBlank() ? email.trim() : null);
        usuario.setPerfil(perfil != null ? perfil : PerfilUsuario.OPERADOR);
        usuario.setFuncionario(funcionarioId != null ? buscarFuncionario(funcionarioId) : null);
    }

    private void validarEmail(String email, Long idAtual) {
        if (email == null || email.isBlank()) {
            return;
        }
        boolean existe = idAtual == null
                ? repository.existsByEmailIgnoreCase(email.trim())
                : repository.existsByEmailIgnoreCaseAndIdNot(email.trim(), idAtual);
        if (existe) {
            throw new ConflitoException("Já existe um usuário com este e-mail.");
        }
    }

    private void validarFuncionario(Long funcionarioId, Long idAtual) {
        if (funcionarioId == null) {
            return;
        }
        boolean existe = idAtual == null
                ? repository.existsByFuncionarioId(funcionarioId)
                : repository.existsByFuncionarioIdAndIdNot(funcionarioId, idAtual);
        if (existe) {
            throw new ConflitoException("Este funcionário já possui um usuário vinculado.");
        }
    }

    private Funcionario buscarFuncionario(Long id) {
        return funcionarioRepository.findByIdAndOrganizacaoIdIsNull(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Funcionario", id));
    }
}
