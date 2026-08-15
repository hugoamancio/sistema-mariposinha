package br.sistema.application.auth;

import br.sistema.application.port.persistence.UsuarioRepository;
import br.sistema.application.port.security.PasswordHasher;
import br.sistema.application.service.AuditoriaService;
import br.sistema.domain.model.usuario.PapelUsuario;
import br.sistema.domain.model.usuario.Usuario;
import br.sistema.security.crypto.BcryptPasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthenticationServiceTest {

    private static final String LOGIN = "admin";
    private static final char[] PASSWORD = "secret".toCharArray();

    private final PasswordHasher passwordHasher = new BcryptPasswordHasher(4);
    private final String validHash = passwordHasher.hash(PASSWORD.clone());

    private FakeUsuarioRepository repository;
    private SessionManager sessionManager;
    private AuditoriaService auditoriaService;
    private AuthenticationService authenticationService;

    @BeforeEach
    void setUp() {
        repository = new FakeUsuarioRepository();
        sessionManager = new SessionManager();
        auditoriaService = new AuditoriaService(new br.sistema.application.support.InMemoryAuditoriaRepository());
        authenticationService = new AuthenticationService(
                repository,
                passwordHasher,
                sessionManager,
                auditoriaService,
                5,
                15
        );
        repository.put(LOGIN, activeUser(0, Optional.empty()), validHash);
    }

    @Test
    void successfulLoginOpensSessionAndResetsTentativas() {
        repository.put(LOGIN, activeUser(3, Optional.empty()), validHash);
        SessionContext session = authenticationService.login(LOGIN, PASSWORD.clone());
        assertEquals(LOGIN, session.login());
        assertTrue(sessionManager.current().isPresent());
        assertEquals(0, repository.lastUpdated.tentativasFalha());
    }

    @Test
    void wrongPasswordIncrementsTentativas() {
        assertThrows(AuthenticationException.class,
                () -> authenticationService.login(LOGIN, "wrong".toCharArray()));
        assertEquals(1, repository.lastUpdated.tentativasFalha());
    }

    @Test
    void fifthFailureSetsBloqueadoAte() {
        repository.put(LOGIN, activeUser(4, Optional.empty()), validHash);
        assertThrows(AuthenticationException.class,
                () -> authenticationService.login(LOGIN, "wrong".toCharArray()));
        assertTrue(repository.lastUpdated.bloqueadoAte().isPresent());
    }

    @Test
    void lockedAccountRejectsBeforePasswordCheck() {
        repository.put(LOGIN, activeUser(0, Optional.of(Instant.now().plusSeconds(3600))), validHash);
        assertThrows(AccountLockedException.class,
                () -> authenticationService.login(LOGIN, PASSWORD.clone()));
    }

    @Test
    void inactiveUserRejected() {
        Usuario inactive = new Usuario(
                1L, "Admin", LOGIN, PapelUsuario.ADMINISTRADOR, false,
                0, Optional.empty(), Instant.now(), Instant.now()
        );
        repository.put(LOGIN, inactive, validHash);
        assertThrows(AuthenticationException.class,
                () -> authenticationService.login(LOGIN, PASSWORD.clone()));
    }

    @Test
    void loginWhileSessionActiveThrows() {
        sessionManager.open(SessionContext.from(activeUser(0, Optional.empty())));
        assertThrows(SessionAlreadyActiveException.class,
                () -> authenticationService.login(LOGIN, PASSWORD.clone()));
    }

    @Test
    void logoutClearsSession() {
        authenticationService.login(LOGIN, PASSWORD.clone());
        authenticationService.logout();
        assertTrue(sessionManager.current().isEmpty());
    }

    private static Usuario activeUser(int tentativas, Optional<Instant> bloqueadoAte) {
        return new Usuario(
                1L,
                "Admin",
                LOGIN,
                PapelUsuario.ADMINISTRADOR,
                true,
                tentativas,
                bloqueadoAte,
                Instant.now(),
                Instant.now()
        );
    }

    private static final class FakeUsuarioRepository implements UsuarioRepository {
        private final Map<String, Usuario> users = new HashMap<>();
        private final Map<String, String> hashes = new HashMap<>();
        private Usuario lastUpdated;

        void put(String login, Usuario user, String hash) {
            users.put(login, user);
            hashes.put(login, hash);
        }

        @Override
        public Optional<Usuario> findByLogin(String login) {
            return Optional.ofNullable(users.get(login));
        }

        @Override
        public Optional<Usuario> findById(long id) {
            return users.values().stream().filter(u -> id == u.id()).findFirst();
        }

        @Override
        public Optional<Usuario> findByLoginForAuth(String login) {
            return findByLogin(login);
        }

        @Override
        public Optional<String> findPasswordHashByLogin(String login) {
            return Optional.ofNullable(hashes.get(login));
        }

        @Override
        public Usuario save(Usuario usuario, String senhaHash) {
            users.put(usuario.login(), usuario);
            hashes.put(usuario.login(), senhaHash);
            return usuario;
        }

        @Override
        public void updateAuthState(Usuario usuario, String senhaHash) {
            lastUpdated = usuario;
            users.put(usuario.login(), usuario);
            hashes.put(usuario.login(), senhaHash);
        }

        @Override
        public java.util.List<Usuario> findAllAtivos() {
            return users.values().stream().filter(Usuario::ativo).toList();
        }

        @Override
        public boolean existsByLogin(String login) {
            return users.containsKey(login);
        }
    }

}
