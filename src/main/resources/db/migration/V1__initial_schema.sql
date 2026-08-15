-- SDD §16.1 initial schema (SQLite)
-- Timestamps são armazenados como texto ISO-8601 (driver Xerial com date_class=text).
-- Padrão de data: strftime('%Y-%m-%d %H:%M:%f','now') => 'YYYY-MM-DD HH:MM:SS.SSS'.

CREATE TABLE usuario (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    nome             TEXT NOT NULL,
    login            TEXT NOT NULL UNIQUE,
    senha_hash       TEXT NOT NULL,
    papel            TEXT NOT NULL CHECK (papel IN ('ADMINISTRADOR', 'VENDEDOR')),
    ativo            INTEGER NOT NULL DEFAULT 1,
    tentativas_falha INTEGER NOT NULL DEFAULT 0,
    bloqueado_ate    TEXT,
    criado_em        TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now')),
    atualizado_em    TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now'))
);

CREATE TABLE produto (
    id                     INTEGER PRIMARY KEY AUTOINCREMENT,
    nome                   TEXT NOT NULL,
    codigo                 TEXT NOT NULL UNIQUE,
    codigo_barras          TEXT UNIQUE,
    categoria              TEXT,
    marca                  TEXT,
    cor                    TEXT,
    tamanho                TEXT,
    quantidade             INTEGER NOT NULL DEFAULT 0 CHECK (quantidade >= 0),
    preco_custo            NUMERIC NOT NULL DEFAULT 0 CHECK (preco_custo >= 0),
    preco_venda            NUMERIC NOT NULL DEFAULT 0 CHECK (preco_venda >= 0),
    margem_lucro           NUMERIC,
    descricao              TEXT,
    status                 TEXT NOT NULL DEFAULT 'ATIVO',
    imagem_path            TEXT,
    identificador_etiqueta TEXT,
    criado_em              TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now')),
    atualizado_em          TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now'))
);

CREATE TABLE configuracao (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    chave         TEXT NOT NULL UNIQUE,
    valor         TEXT NOT NULL,
    descricao     TEXT,
    atualizado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now'))
);

CREATE TABLE venda (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    numero       INTEGER NOT NULL UNIQUE,
    usuario_id   INTEGER NOT NULL REFERENCES usuario (id),
    status       TEXT NOT NULL DEFAULT 'ABERTA',
    subtotal     NUMERIC NOT NULL DEFAULT 0,
    desconto     NUMERIC NOT NULL DEFAULT 0,
    total        NUMERIC NOT NULL DEFAULT 0,
    criado_em    TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now')),
    concluida_em TEXT
);

CREATE TABLE item_venda (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    venda_id       INTEGER NOT NULL REFERENCES venda (id) ON DELETE CASCADE,
    produto_id     INTEGER NOT NULL REFERENCES produto (id),
    quantidade     INTEGER NOT NULL CHECK (quantidade > 0),
    preco_unitario NUMERIC NOT NULL,
    desconto_linha NUMERIC NOT NULL DEFAULT 0,
    total_linha    NUMERIC NOT NULL
);

CREATE TABLE estoque (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    produto_id        INTEGER NOT NULL UNIQUE REFERENCES produto (id),
    quantidade        INTEGER NOT NULL DEFAULT 0 CHECK (quantidade >= 0),
    quantidade_minima INTEGER NOT NULL DEFAULT 0,
    atualizado_em     TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now'))
);

CREATE TABLE movimentacao (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    produto_id INTEGER NOT NULL REFERENCES produto (id),
    tipo       TEXT NOT NULL CHECK (tipo IN ('ENTRADA', 'SAIDA', 'AJUSTE', 'TRANSFERENCIA', 'INVENTARIO')),
    quantidade INTEGER NOT NULL,
    usuario_id INTEGER NOT NULL REFERENCES usuario (id),
    venda_id   INTEGER REFERENCES venda (id),
    observacao TEXT,
    criado_em  TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now'))
);

CREATE TABLE pagamento (
    id        INTEGER PRIMARY KEY AUTOINCREMENT,
    venda_id  INTEGER NOT NULL REFERENCES venda (id),
    forma     TEXT NOT NULL CHECK (forma IN ('DINHEIRO', 'PIX', 'DEBITO', 'CREDITO', 'VALE', 'MISTO')),
    valor     NUMERIC NOT NULL CHECK (valor > 0),
    parcelas  INTEGER DEFAULT 1,
    troco     NUMERIC DEFAULT 0,
    criado_em TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now'))
);

CREATE TABLE nota_fiscal (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    venda_id     INTEGER NOT NULL UNIQUE REFERENCES venda (id),
    numero       TEXT NOT NULL,
    serie        TEXT,
    status       TEXT NOT NULL DEFAULT 'PENDENTE',
    chave_acesso TEXT UNIQUE,
    xml_path     TEXT,
    emitida_em   TEXT,
    criado_em    TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now'))
);

CREATE TABLE etiqueta (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    produto_id  INTEGER REFERENCES produto (id),
    codigo      TEXT NOT NULL UNIQUE,
    gerada_em   TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now')),
    impressa_em TEXT
);

CREATE TABLE log_auditoria (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    usuario_id  INTEGER REFERENCES usuario (id),
    acao        TEXT NOT NULL,
    entidade    TEXT,
    entidade_id INTEGER,
    resultado   TEXT NOT NULL,
    maquina     TEXT,
    detalhes    TEXT,
    criado_em   TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now'))
);

CREATE INDEX idx_produto_codigo_barras ON produto (codigo_barras);
CREATE INDEX idx_venda_usuario_status ON venda (usuario_id, status);
CREATE INDEX idx_movimentacao_produto_criado ON movimentacao (produto_id, criado_em);
CREATE INDEX idx_log_auditoria_criado ON log_auditoria (criado_em);
