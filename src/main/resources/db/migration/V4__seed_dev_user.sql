-- Usuário de desenvolvimento (login: dev / senha: dev).
-- Senha armazenada com BCrypt (cost 12), mesmo padrão dos demais usuários.
-- Papel ADMINISTRADOR para acessar todas as funcionalidades em dev/testes.
-- Trocar/remover antes de produção.

INSERT INTO usuario (nome, login, senha_hash, papel, ativo, tentativas_falha, bloqueado_ate, criado_em, atualizado_em)
SELECT
    'Desenvolvedor',
    'dev',
    '$2a$12$/Qo4E8ZIeBG4iOBZgPjZCOzYNMzZXroi6zo1n6cgCps2F0h7GLA0e',
    'ADMINISTRADOR',
    1,
    0,
    NULL,
    strftime('%Y-%m-%d %H:%M:%f','now'),
    strftime('%Y-%m-%d %H:%M:%f','now')
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE login = 'dev');
