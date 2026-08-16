-- Devoluções/trocas, garantia por produto e retorno do custo (CMV).
--
--   1. devolucao / item_devolucao — o registro formal de uma devolução ou troca,
--      sempre amarrado à venda e aos itens originais. O estoque volta por
--      movimentacao ENTRADA na mesma transação (feito pelo adapter, não aqui).
--   2. produto.garantia_dias — prazo de garantia contado da conclusão da venda.
--      Nulo = sem garantia definida. O vencimento é calculado, nunca gravado:
--      gravar uma data por venda duplicaria o que se deriva de venda.concluida_em.
--   3. preco_custo já existe desde a V1 (NOT NULL DEFAULT 0) — o retorno do campo
--      é na interface; a convenção passa a ser 0 = "custo não informado", e todo
--      cálculo de CMV exclui esses produtos em vez de tratá-los como custo zero.

CREATE TABLE devolucao (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    venda_id        INTEGER NOT NULL REFERENCES venda (id),
    usuario_id      INTEGER NOT NULL REFERENCES usuario (id),
    tipo            TEXT NOT NULL CHECK (tipo IN ('DEVOLUCAO', 'TROCA')),
    forma_reembolso TEXT NOT NULL CHECK (forma_reembolso IN
                        ('DINHEIRO', 'PIX', 'VALE_TROCA', 'TROCA_POR_PRODUTO')),
    motivo          TEXT,
    valor_total     NUMERIC NOT NULL CHECK (valor_total >= 0),
    criado_em       TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now'))
);

CREATE TABLE item_devolucao (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    devolucao_id   INTEGER NOT NULL REFERENCES devolucao (id) ON DELETE CASCADE,
    -- Amarra ao item da venda original: é o que permite validar "não devolver
    -- mais do que foi vendido" somando as devoluções anteriores do mesmo item.
    item_venda_id  INTEGER NOT NULL REFERENCES item_venda (id),
    produto_id     INTEGER NOT NULL REFERENCES produto (id),
    quantidade     INTEGER NOT NULL CHECK (quantidade > 0),
    valor_unitario NUMERIC NOT NULL CHECK (valor_unitario >= 0),
    total_linha    NUMERIC NOT NULL CHECK (total_linha >= 0)
);

CREATE INDEX ix_devolucao_venda       ON devolucao (venda_id);
CREATE INDEX ix_devolucao_criado      ON devolucao (criado_em);
CREATE INDEX ix_item_devolucao_pai    ON item_devolucao (devolucao_id);
CREATE INDEX ix_item_devolucao_origem ON item_devolucao (item_venda_id);

ALTER TABLE produto ADD COLUMN garantia_dias INTEGER;
