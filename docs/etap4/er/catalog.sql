-- Выгрузка физической модели из системного каталога (для построения ER-диаграммы)
\pset format unaligned
\pset fieldsep '\t'
\pset tuples_only on
\o cols.tsv
SELECT c.relname, a.attnum, a.attname, format_type(a.atttypid, a.atttypmod),
       a.attnotnull, coalesce((SELECT string_agg(k.contype::text, '') FROM pg_constraint k
                               WHERE k.conrelid = c.oid AND a.attnum = ANY(k.conkey)
                                 AND k.contype IN ('p','f','u')), '')
FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
JOIN pg_attribute a ON a.attrelid = c.oid AND a.attnum > 0 AND NOT a.attisdropped
WHERE n.nspname = 'zhbi' AND c.relkind = 'r'
ORDER BY c.relname, a.attnum;
\o fks.tsv
SELECT c.relname, r.relname, k.conname,
       CASE k.confdeltype WHEN 'c' THEN 'CASCADE' WHEN 'r' THEN 'RESTRICT' WHEN 'n' THEN 'SET NULL'
                          WHEN 'a' THEN 'NO ACTION' ELSE 'SET DEFAULT' END,
       (SELECT bool_and(a.attnotnull) FROM pg_attribute a
        WHERE a.attrelid = c.oid AND a.attnum = ANY(k.conkey))
FROM pg_constraint k JOIN pg_class c ON c.oid = k.conrelid JOIN pg_class r ON r.oid = k.confrelid
JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'zhbi' AND k.contype = 'f'
ORDER BY 1, 2;
\o
