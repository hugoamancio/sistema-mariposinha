package br.sistema.application.auth;

import br.sistema.application.port.persistence.UsuarioRepository;
import br.sistema.application.port.security.PasswordHasher;
import br.sistema.application.service.AuditoriaService;
import br.sistema.domain.model.usuario.Usuario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;

public final class AuthenticationService {

    private static final Logger log = LoggerFactory.getLogger(AuthenticationService.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordHasher passwordHasher;
    private final SessionManager sessionManager;
    private final AuditoriaService auditoriaService;
    private final int maxTentativas;
    private final int bloqueioMinutos;

    public AuthenticationService(
            UsuarioRepository usuarioRepository,
            PasswordHasher passwordHasher,
            SessionManager sessionManager,
            AuditoriaService auditoriaService,
            int maxTentativas,
            int bloqueioMinutos
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordHasher = passwordHasher;
        this.sessionManager = sessionManager;
        this.auditoriaService = auditoriaService;
        this.maxTentativas = maxTentativas;
        this.bloqueioMinutos = bloqueioMinutos;
    }

    public SessionContext login(String login, char[] password) {
        if (sessionManager.current().isPresent()) {
            throw new SessionAlreadyActiveException();
        }
        try {
            return doLogin(login, password);
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
        }
    }

    private SessionContext doLogin(String login, char[] password) {
        Optional<Usuario> userOpt = usuarioRepository.findByLoginForAuth(login);
        if (userOpt.isEmpty()) {
            safeAuditLoginFalha(login, "credenciais invalidas");
            throw new AuthenticationException("Authentication failed");
        }

        Usuario user = userOpt.get();
        Instant now = Instant.now();

        if (user.bloqueadoAte().map(lock -> lock.isAfter(now)).orElse(false)) {
            safeAuditLoginFalha(login, "conta bloqueada");
            throw new AccountLockedException();
        }

        if (!user.ativo()) {
            safeAuditLoginFalha(login, "usuario inativo");
            throw new AuthenticationException("Authentication failed");
        }

        String storedHash = usuarioRepository.findPasswordHashByLogin(login)
                .orElseThrow(() -> new AuthenticationException("Authentication failed"));

        if (!passwordHasher.matches(password, storedHash)) {
            int tentativas = user.tentativasFalha() + 1;
            Optional<Instant> bloqueadoAte = tentativas >= maxTentativas
                    ? Optional.of(now.plusSeconds(bloqueioMinutos * 60L))
                    : user.bloqueadoAte();
            Usuario updated = new Usuario(
                    user.id(),
                    user.nome(),
                    user.login(),
                    user.papel(),
                    user.ativo(),
                    tentativas,
                    bloqueadoAte,
                    user.criadoEm(),
                    now
            );
            usuarioRepository.updateAuthState(updated, storedHash);
            safeAuditLoginFalha(login, "senha incorreta");
            throw new AuthenticationException("Authentication failed");
        }

        Usuario reset = new Usuario(
                user.id(),
                user.nome(),
                user.login(),
                user.papel(),
                user.ativo(),
                0,
                Optional.empty(),
                user.criadoEm(),
                now
        );
        usuarioRepository.updateAuthState(reset, storedHash);

        SessionContext session = SessionContext.from(reset);
        sessionManager.open(session);
        safeAuditLogin(session);
        return session;
    }

    public void logout() {
        Optional<SessionContext> session = sessionManager.current();
        sessionManager.close();
        safeAuditLogout(session);
    }

    private void safeAuditLogin(SessionContext session) {
        try {
            auditoriaService.registrarLogin(session);
        } catch (RuntimeException e) {
            log.warn("Failed to record login audit: {}", e.getMessage());
        }
    }

    private void safeAuditLogout(Optional<SessionContext> session) {
        try {
            auditoriaService.registrarLogout(session);
        } catch (RuntimeException e) {
            log.warn("Failed to record logout audit: {}", e.getMessage());
        }
    }

    private void safeAuditLoginFalha(String login, String motivo) {
        try {
            auditoriaService.registrarLoginFalha(login, motivo);
        } catch (RuntimeException e) {
            log.warn("Failed to record failed login audit: {}", e.getMessage());
        }
    }
}
