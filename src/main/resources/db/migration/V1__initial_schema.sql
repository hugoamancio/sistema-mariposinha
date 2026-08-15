-- SDD §16.1 initial schema (PostgreSQL)

CREATE TABLE usuario (
    id              BIGSERIAL PRIMARY KEY,
    nome            VARCHAR(120) NOT NULL,
    login           VARCHAR(60) NOT NULL UNIQUE,
    senha_hash      VARCHAR(255) NOT NULL,
    papel           VARCHAR(20) NOT NULL CHECK (papel IN ('ADMINISTRADOR', 'VENDEDOR')),
    ativo           BOOLEAN NOT NULL DEFAULT true,
    tentativas_falha INT NOT NULL DEFAULT 0,
    bloqueado_ate   TIMESTAMPTZ,
    criado_em       TIMESTAMPTZ NOT NULL DEFAULT now(),
    atualizado_em   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE produto (
    id                   BIGSERIAL PRIMARY KEY,
    nome                 VARCHAR(200) NOT NULL,
    codigo               VARCHAR(50) NOT NULL UNIQUE,
    codigo_barras        VARCHAR(50) UNIQUE,
    categoria            VARCHAR(80),
    marca                VARCHAR(80),
    cor                  VARCHAR(40),
    tamanho              VARCHAR(40),
    quantidade           INT NOT NULL DEFAULT 0 CHECK (quantidade >= 0),
    preco_custo          NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (preco_custo >= 0),
    preco_venda          NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (preco_venda >= 0),
    margem_lucro         NUMERIC(8, 4),
    descricao            TEXT,
    status               VARCHAR(20) NOT NULL DEFAULT 'ATIVO',
    imagem_path          TEXT,
    identificador_etiqueta VARCHAR(80),
    criado_em            TIMESTAMPTZ NOT NULL DEFAULT now(),
    atualizado_em        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE configuracao (
    id            BIGSERIAL PRIMARY KEY,
    chave         VARCHAR(100) NOT NULL UNIQUE,
    valor         TEXT NOT NULL,
    descricao     TEXT,
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE venda (
    id           BIGSERIAL PRIMARY KEY,
    numero       BIGINT NOT NULL UNIQUE,
    usuario_id   BIGINT NOT NULL REFERENCES usuario (id),
    status       VARCHAR(20) NOT NULL DEFAULT 'ABERTA',
    subtotal     NUMERIC(19, 4) NOT NULL DEFAULT 0,
    desconto     NUMERIC(19, 4) NOT NULL DEFAULT 0,
    total        NUMERIC(19, 4) NOT NULL DEFAULT 0,
    criado_em    TIMESTAMPTZ NOT NULL DEFAULT now(),
    concluida_em TIMESTAMPTZ
);

CREATE TABLE item_venda (
    id              BIGSERIAL PRIMARY KEY,
    venda_id        BIGINT NOT NULL REFERENCES venda (id) ON DELETE CASCADE,
    produto_id      BIGINT NOT NULL REFERENCES produto (id),
    quantidade      INT NOT NULL CHECK (quantidade > 0),
    preco_unitario  NUMERIC(19, 4) NOT NULL,
    desconto_linha  NUMERIC(19, 4) NOT NULL DEFAULT 0,
    total_linha     NUMERIC(19, 4) NOT NULL
);

CREATE TABLE estoque (
    id                BIGSERIAL PRIMARY KEY,
    produto_id        BIGINT NOT NULL UNIQUE REFERENCES produto (id),
    quantidade        INT NOT NULL DEFAULT 0 CHECK (quantidade >= 0),
    quantidade_minima INT NOT NULL DEFAULT 0,
    atualizado_em     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE movimentacao (
    id          BIGSERIAL PRIMARY KEY,
    produto_id  BIGINT NOT NULL REFERENCES produto (id),
    tipo        VARCHAR(20) NOT NULL CHECK (tipo IN ('ENTRADA', 'SAIDA', 'AJUSTE', 'TRANSFERENCIA', 'INVENTARIO')),
    quantidade  INT NOT NULL,
    usuario_id  BIGINT NOT NULL REFERENCES usuario (id),
    venda_id    BIGINT REFERENCES venda (id),
    observacao  TEXT,
    criado_em   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE pagamento (
    id         BIGSERIAL PRIMARY KEY,
    venda_id   BIGINT NOT NULL REFERENCES venda (id),
    forma      VARCHAR(20) NOT NULL CHECK (forma IN ('DINHEIRO', 'PIX', 'DEBITO', 'CREDITO', 'VALE', 'MISTO')),
    valor      NUMERIC(19, 4) NOT NULL CHECK (valor > 0),
    parcelas   INT DEFAULT 1,
    troco      NUMERIC(19, 4) DEFAULT 0,
    criado_em  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE nota_fiscal (
    id            BIGSERIAL PRIMARY KEY,
    venda_id      BIGINT NOT NULL UNIQUE REFERENCES venda (id),
    numero        VARCHAR(20) NOT NULL,
    serie         VARCHAR(10),
    status        VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    chave_acesso  VARCHAR(44) UNIQUE,
    xml_path      TEXT,
    emitida_em    TIMESTAMPTZ,
    criado_em     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE etiqueta (
    id          BIGSERIAL PRIMARY KEY,
    produto_id  BIGINT REFERENCES produto (id),
    codigo      VARCHAR(80) NOT NULL UNIQUE,
    gerada_em   TIMESTAMPTZ NOT NULL DEFAULT now(),
    impressa_em TIMESTAMPTZ
);

CREATE TABLE log_auditoria (
    id          BIGSERIAL PRIMARY KEY,
    usuario_id  BIGINT REFERENCES usuario (id),
    acao        VARCHAR(80) NOT NULL,
    entidade    VARCHAR(60),
    entidade_id BIGINT,
    resultado   VARCHAR(20) NOT NULL,
    maquina     VARCHAR(120),
    detalhes    TEXT,
    criado_em   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_produto_codigo_barras ON produto (codigo_barras);
CREATE INDEX idx_venda_usuario_status ON venda (usuario_id, status);
CREATE INDEX idx_movimentacao_produto_criado ON movimentacao (produto_id, criado_em);
CREATE INDEX idx_log_auditoria_criado ON log_auditoria (criado_em);
