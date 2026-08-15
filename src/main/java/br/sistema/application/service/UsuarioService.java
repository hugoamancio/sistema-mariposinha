package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.port.persistence.UsuarioRepository;
import br.sistema.application.port.security.PasswordHasher;
import br.sistema.domain.model.usuario.PapelUsuario;
import br.sistema.domain.model.usuario.Usuario;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class UsuarioService {

    private static final int MAX_LOGIN_LENGTH = 60;
    private static final int MAX_NOME_LENGTH = 120;

    private final UsuarioRepository usuarioRepository;
    private final PasswordHasher passwordHasher;
    private final AuthorizationService authorizationService;
    private final br.sistema.application.auth.SessionManager sessionManager;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            PasswordHasher passwordHasher,
            AuthorizationService authorizationService,
            br.sistema.application.auth.SessionManager sessionManager
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordHasher = passwordHasher;
        this.authorizationService = authorizationService;
        this.sessionManager = sessionManager;
    }

    public Usuario criar(String nome, String login, char[] senha, PapelUsuario papel) {
        authorizationService.require(Permissao.GERENCIAR_USUARIOS);
        try {
            String normalizedLogin = normalizeLogin(login);
            validateNome(nome);
            if (usuarioRepository.existsByLogin(normalizedLogin)) {
                throw new IllegalArgumentException("Login already exists: " + normalizedLogin);
            }
            String hash = passwordHasher.hash(senha);
            Instant now = Instant.now();
            Usuario usuario = new Usuario(
                    null,
                    nome.trim(),
                    normalizedLogin,
                    papel,
                    true,
                    0,
                    Optional.empty(),
                    now,
                    now
            );
            return usuarioRepository.save(usuario, hash);
        } finally {
            if (senha != null) {
                Arrays.fill(senha, '\0');
            }
        }
    }

    public void alterarSenha(long usuarioId, char[] novaSenha) {
        authorizationService.require(Permissao.GERENCIAR_USUARIOS);
        try {
            String hash = passwordHasher.hash(novaSenha);
            Usuario existing = findByIdOrThrow(usuarioId);
            Usuario updated = copyWithTimestamps(existing, Instant.now());
            usuarioRepository.updateAuthState(updated, hash);
        } finally {
            if (novaSenha != null) {
                Arrays.fill(novaSenha, '\0');
            }
        }
    }

    public void desativar(long usuarioId) {
        authorizationService.require(Permissao.GERENCIAR_USUARIOS);
        SessionContext current = sessionManager.requireCurrent();
        if (current.usuarioId() == usuarioId) {
            throw new IllegalStateException("Cannot deactivate the current session user");
        }
        Usuario existing = findByIdOrThrow(usuarioId);
        Instant now = Instant.now();
        Usuario deactivated = new Usuario(
                existing.id(),
                existing.nome(),
                existing.login(),
                existing.papel(),
                false,
                existing.tentativasFalha(),
                existing.bloqueadoAte(),
                existing.criadoEm(),
                now
        );
        String hash = usuarioRepository.findPasswordHashByLogin(existing.login())
                .orElseThrow(() -> new IllegalStateException("User hash missing"));
        usuarioRepository.updateAuthState(deactivated, hash);
    }

    public List<Usuario> listarAtivos() {
        authorizationService.require(Permissao.GERENCIAR_USUARIOS);
        return usuarioRepository.findAllAtivos();
    }

    private Usuario findByIdOrThrow(long usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario not found: " + usuarioId));
    }

    private static Usuario copyWithTimestamps(Usuario usuario, Instant atualizadoEm) {
        return new Usuario(
                usuario.id(),
                usuario.nome(),
                usuario.login(),
                usuario.papel(),
                usuario.ativo(),
                usuario.tentativasFalha(),
                usuario.bloqueadoAte(),
                usuario.criadoEm(),
                atualizadoEm
        );
    }

    private static String normalizeLogin(String login) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("login must not be blank");
        }
        String normalized = login.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_LOGIN_LENGTH) {
            throw new IllegalArgumentException("login exceeds max length");
        }
        return normalized;
    }

    private static void validateNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("nome must not be blank");
        }
        if (nome.trim().length() > MAX_NOME_LENGTH) {
            throw new IllegalArgumentException("nome exceeds max length");
        }
    }
}
