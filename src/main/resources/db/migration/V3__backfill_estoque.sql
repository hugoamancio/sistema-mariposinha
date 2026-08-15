INSERT INTO estoque (produto_id, quantidade, quantidade_minima, atualizado_em)
SELECT p.id, p.quantidade, 0, now()
FROM produto p
WHERE NOT EXISTS (SELECT 1 FROM estoque e WHERE e.produto_id = p.id);
