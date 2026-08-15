package br.sistema.application.port.persistence;

import br.sistema.domain.model.usuario.Usuario;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository {

    Optional<Usuario> findByLogin(String login);

    Optional<Usuario> findById(long id);

    Optional<Usuario> findByLoginForAuth(String login);

    Optional<String> findPasswordHashByLogin(String login);

    Usuario save(Usuario usuario, String senhaHash);

    void updateAuthState(Usuario usuario, String senhaHash);

    List<Usuario> findAllAtivos();

    boolean existsByLogin(String login);
}
