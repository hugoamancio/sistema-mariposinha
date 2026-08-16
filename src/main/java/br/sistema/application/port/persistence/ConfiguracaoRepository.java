package br.sistema.application.port.persistence;

import br.sistema.domain.model.configuracao.Configuracao;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Acesso à tabela {@code configuracao} (chave/valor).
 *
 * <p>A tabela existia desde o schema inicial mas nunca teve repositório — era o
 * lugar natural para os dados do emitente, que precisam ser editáveis pelo
 * usuário e viajar junto com o banco (ao contrário de
 * {@code application.properties}, que é do build e não da loja).
 */
public interface ConfiguracaoRepository {

    Optional<Configuracao> findByChave(String chave);

    /** Todas as configurações cujo nome começa com o prefixo, indexadas por chave. */
    Map<String, String> valoresComPrefixo(String prefixo);

    List<Configuracao> listarTodas();

    /** Insere ou atualiza — a chave é o identificador natural. */
    Configuracao salvar(String chave, String valor, String descricao);

    /** Grava várias chaves numa única transação. */
    void salvarTodas(Map<String, String> valores);
}
