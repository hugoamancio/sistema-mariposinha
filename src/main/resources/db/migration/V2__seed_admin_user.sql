-- Seed default administrator for local/dev installs (SDD §15).
-- Dev password: Admin@123 (BCrypt cost 12) — change in production.
-- Hash generated with at.favre.lib:bcrypt 0.10.2; do not store plaintext passwords.

INSERT INTO usuario (nome, login, senha_hash, papel, ativo, tentativas_falha, bloqueado_ate, criado_em, atualizado_em)
SELECT
    'Administrador',
    'admin',
    '$2a$12$8l/gyQR3dl4c7TIk4bhj9.AWKQCa0tf06WRvdLSRYof9XJ0Shg/9K',
    'ADMINISTRADOR',
    TRUE,
    0,
    NULL,
    NOW(),
    NOW()
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE login = 'admin');
