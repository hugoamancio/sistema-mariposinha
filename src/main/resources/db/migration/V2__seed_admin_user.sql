-- Seed default administrator for local/dev installs (SDD §15).
-- Dev password: Admin@123 (BCrypt cost 12) — change in production.
-- Hash generated with at.favre.lib:bcrypt 0.10.2; do not store plaintext passwords.
-- Timestamps em texto ISO-8601 para casar com o driver (date_class=text).

INSERT INTO usuario (nome, login, senha_hash, papel, ativo, tentativas_falha, bloqueado_ate, criado_em, atualizado_em)
SELECT
    'Administrador',
    'admin',
    '$2a$12$8l/gyQR3dl4c7TIk4bhj9.AWKQCa0tf06WRvdLSRYof9XJ0Shg/9K',
    'ADMINISTRADOR',
    1,
    0,
    NULL,
    strftime('%Y-%m-%d %H:%M:%f','now'),
    strftime('%Y-%m-%d %H:%M:%f','now')
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE login = 'admin');
