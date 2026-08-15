package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.auth.AccessDeniedException;
import br.sistema.application.port.persistence.UsuarioRepository;
import br.sistema.application.port.security.PasswordHasher;
import br.sistema.domain.model.usuario.PapelUsuario;
import br.sistema.domain.model.usuario.Usuario;
import br.sistema.security.crypto.BcryptPasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsuarioServiceTest {

    private final PasswordHasher passwordHasher = new BcryptPasswordHasher(4);
    private FakeUsuarioRepository repository;
    private SessionManager sessionManager;
    private UsuarioService usuarioService;

    @BeforeEach
    void setUp() {
        repository = new FakeUsuarioRepository();
        sessionManager = new SessionManager();
        AuthorizationService authorizationService = new AuthorizationService(sessionManager);
        usuarioService = new UsuarioService(repository, passwordHasher, authorizationService, sessionManager);
    }

    @Test
    void vendedorCannotCriar() {
        openAdmin();
        sessionManager.close();
        sessionManager.open(new SessionContext(2L, "vend", "Vend", PapelUsuario.VENDEDOR, Instant.now()));
        assertThrows(AccessDeniedException.class,
                () -> usuarioService.criar("Novo", "novo", "pass".toCharArray(), PapelUsuario.VENDEDOR));
    }

    @Test
    void adminCriarSucceeds() {
        openAdmin();
        Usuario created = usuarioService.criar("Novo User", "novo", "pass".toCharArray(), PapelUsuario.VENDEDOR);
        assertEquals("novo", created.login());
        assertTrue(repository.existsByLogin("novo"));
    }

    @Test
    void duplicateLoginRejected() {
        openAdmin();
        usuarioService.criar("Novo", "novo", "pass".toCharArray(), PapelUsuario.VENDEDOR);
        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.criar("Outro", "novo", "pass2".toCharArray(), PapelUsuario.VENDEDOR));
    }

    @Test
    void desativarSelfThrows() {
        openAdmin();
        assertThrows(IllegalStateException.class, () -> usuarioService.desativar(1L));
    }

    @Test
    void alterarSenhaUpdatesHash() {
        openAdmin();
        repository.put(existingUser(2L, "other"));
        usuarioService.alterarSenha(2L, "newpass".toCharArray());
        assertTrue(repository.getHash("other").startsWith("$2"));
    }

    private void openAdmin() {
        sessionManager.open(new SessionContext(1L, "admin", "Admin", PapelUsuario.ADMINISTRADOR, Instant.now()));
    }

    private static Usuario existingUser(long id, String login) {
        Instant now = Instant.now();
        return new Usuario(id, "User", login, PapelUsuario.VENDEDOR, true, 0, Optional.empty(), now, now);
    }

    private static final class FakeUsuarioRepository implements UsuarioRepository {
        private final Map<String, Usuario> users = new HashMap<>();
        private final Map<String, String> hashes = new HashMap<>();
        private final AtomicLong ids = new AtomicLong(1);

        void put(Usuario user) {
            users.put(user.login(), user);
            hashes.put(user.login(), "$2a$04$placeholderhashxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx");
        }

        String getHash(String login) {
            return hashes.get(login);
        }

        @Override
        public Optional<Usuario> findByLogin(String login) {
            return Optional.ofNullable(users.get(login));
        }

        @Override
        public Optional<Usuario> findById(long id) {
            return users.values().stream().filter(u -> u.id() == id).findFirst();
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
            long id = ids.getAndIncrement();
            Usuario saved = new Usuario(
                    id,
                    usuario.nome(),
                    usuario.login(),
                    usuario.papel(),
                    usuario.ativo(),
                    usuario.tentativasFalha(),
                    usuario.bloqueadoAte(),
                    usuario.criadoEm(),
                    usuario.atualizadoEm()
            );
            users.put(saved.login(), saved);
            hashes.put(saved.login(), senhaHash);
            return saved;
        }

        @Override
        public void updateAuthState(Usuario usuario, String senhaHash) {
            users.put(usuario.login(), usuario);
            hashes.put(usuario.login(), senhaHash);
        }

        @Override
        public List<Usuario> findAllAtivos() {
            return new ArrayList<>(users.values().stream().filter(Usuario::ativo).toList());
        }

        @Override
        public boolean existsByLogin(String login) {
            return users.containsKey(login);
        }
    }
}
