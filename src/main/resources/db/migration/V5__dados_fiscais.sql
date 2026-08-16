-- Fundação para emissão fiscal real (NFC-e).
--
-- Três mudanças independentes:
--   1. produto  ganha a classificação fiscal que a SEFAZ exige por item;
--   2. venda    passa a guardar o consumidor identificado ("CPF na nota?");
--   3. nota_fiscal é RECRIADA para trocar a regra "uma nota por venda" pela
--      regra correta, "uma nota AUTORIZADA por venda", além de guardar o
--      retorno real da SEFAZ (protocolo, QR Code, motivo da rejeição).
--
-- Nenhuma coluna existente é removida e nenhum dado é descartado.

-- ---------------------------------------------------------------- 1. produto
-- Todas nulas: produto já cadastrado continua válido para venda. A ausência
-- só impede compor nota fiscal, e isso é verificado na emissão.
ALTER TABLE produto ADD COLUMN ncm               TEXT;
ALTER TABLE produto ADD COLUMN cest              TEXT;
ALTER TABLE produto ADD COLUMN cfop              TEXT;
ALTER TABLE produto ADD COLUMN unidade_comercial TEXT;
ALTER TABLE produto ADD COLUMN origem_mercadoria INTEGER NOT NULL DEFAULT 0;
ALTER TABLE produto ADD COLUMN cst_icms          TEXT;
ALTER TABLE produto ADD COLUMN cst_pis           TEXT;
ALTER TABLE produto ADD COLUMN cst_cofins        TEXT;
ALTER TABLE produto ADD COLUMN gtin              TEXT;

-- ------------------------------------------------------------------ 2. venda
-- Identificação do consumidor é opcional na NFC-e; por isso nula por padrão.
ALTER TABLE venda ADD COLUMN consumidor_documento TEXT;
ALTER TABLE venda ADD COLUMN consumidor_nome      TEXT;

-- ------------------------------------------------------------ 3. nota_fiscal
-- Recriação em vez de ALTER: o UNIQUE em venda_id foi declarado na criação da
-- tabela e o SQLite não oferece DROP CONSTRAINT. A tabela não é referenciada
-- por nenhuma outra, então recriá-la não afeta chaves estrangeiras alheias.
ALTER TABLE nota_fiscal RENAME TO nota_fiscal_v4;

CREATE TABLE nota_fiscal (
    id                     INTEGER PRIMARY KEY AUTOINCREMENT,
    venda_id               INTEGER NOT NULL REFERENCES venda (id),
    numero                 TEXT NOT NULL,
    serie                  TEXT,
    status                 TEXT NOT NULL DEFAULT 'PENDENTE',
    chave_acesso           TEXT UNIQUE,
    xml_path               TEXT,
    emitida_em             TEXT,
    criado_em              TEXT NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M:%f','now')),
    -- Retorno da integração fiscal
    ambiente               TEXT NOT NULL DEFAULT 'HOMOLOGACAO',
    protocolo_autorizacao  TEXT,
    qr_code                TEXT,
    url_consulta           TEXT,
    motivo_rejeicao        TEXT,
    destinatario_documento TEXT,
    destinatario_nome      TEXT
);

INSERT INTO nota_fiscal (
    id, venda_id, numero, serie, status, chave_acesso, xml_path, emitida_em, criado_em, ambiente
)
SELECT
    id, venda_id, numero, serie, status, chave_acesso, xml_path, emitida_em, criado_em,
    -- Tudo que existe hoje veio do emissor simulado: nada foi autorizado de
    -- verdade, então marcar como produção seria mentira gravada no banco.
    'HOMOLOGACAO'
FROM nota_fiscal_v4;

DROP TABLE nota_fiscal_v4;

-- Consulta por venda deixa de ser servida pelo índice do UNIQUE removido.
CREATE INDEX ix_nota_fiscal_venda ON nota_fiscal (venda_id);

-- A regra de negócio real, agora garantida pelo banco: várias tentativas por
-- venda são permitidas, mas no máximo uma pode estar autorizada. Emitir duas
-- notas válidas para a mesma venda é dupla tributação.
CREATE UNIQUE INDEX ux_nota_fiscal_venda_autorizada
    ON nota_fiscal (venda_id) WHERE status = 'EMITIDA';

-- Numeração é sequencial por série e ambiente, não global.
CREATE INDEX ix_nota_fiscal_serie_ambiente ON nota_fiscal (serie, ambiente);

-- ----------------------------------------------------- 4. chaves do emitente
-- Vão na tabela `configuracao` (chave/valor), que já existia no schema e estava
-- sem uso. Ficam com valor vazio: a tela de Configurações lista o que falta.
--
-- Credenciais (CSC, senha de certificado, token do provedor) NÃO entram aqui —
-- este banco vai inteiro para o arquivo de backup. Ver CredenciaisFiscais.
INSERT INTO configuracao (chave, valor, descricao) VALUES
    ('fiscal.emitente.cnpj',              '', 'CNPJ do emitente (somente dígitos)'),
    ('fiscal.emitente.razaoSocial',       '', 'Razão social do emitente'),
    ('fiscal.emitente.nomeFantasia',      '', 'Nome fantasia do emitente'),
    ('fiscal.emitente.inscricaoEstadual', '', 'Inscrição Estadual (ou ISENTO)'),
    ('fiscal.emitente.regime',            'SIMPLES_NACIONAL', 'CRT: SIMPLES_NACIONAL, SIMPLES_NACIONAL_EXCESSO ou REGIME_NORMAL'),
    ('fiscal.emitente.ambiente',          'HOMOLOGACAO', 'HOMOLOGACAO ou PRODUCAO'),
    ('fiscal.emitente.serieNfce',         '1', 'Série da NFC-e'),
    ('fiscal.emitente.logradouro',        '', 'Logradouro do emitente'),
    ('fiscal.emitente.numero',            '', 'Número do endereço'),
    ('fiscal.emitente.complemento',       '', 'Complemento do endereço'),
    ('fiscal.emitente.bairro',            '', 'Bairro'),
    ('fiscal.emitente.municipio',         '', 'Município'),
    ('fiscal.emitente.codigoMunicipioIbge', '', 'Código IBGE do município (7 dígitos)'),
    ('fiscal.emitente.uf',                '', 'UF (2 letras)'),
    ('fiscal.emitente.cep',               '', 'CEP (8 dígitos)');
