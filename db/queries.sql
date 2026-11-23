-- Типовые запросы к БД zhbi_factory (этап 4). Запуск:
--   psql -d zhbi_factory -X -e -f db/queries.sql
SET search_path = zhbi;
\pset footer on

-- Q1. Сменное задание на дату: что формовать, в каких формах и камерах (технолог)
SELECT shift_date, order_no, line_no, mark, form_type, forms, quantity, chambers
FROM v_production_plan
WHERE shift_date = DATE '2026-12-01'
ORDER BY order_no, line_no;

-- Q2. Потребность в материалах на период и дефицит против остатков (снабжение, А2)
SELECT n.material, n.need, m.stock, greatest(n.need - m.stock, 0) AS lack
FROM fn_material_need(DATE '2026-12-01', DATE '2026-12-31') AS n
JOIN material m ON m.name = n.material
ORDER BY lack DESC, n.material;

-- Q3. Загрузка камер ТВО по сменам: занято форм из 6 (технолог)
SELECT t.shift_date, c.name AS chamber, count(*) AS forms_used, c.capacity,
       round(100.0 * count(*) / c.capacity) AS load_pct
FROM production_task t JOIN curing_chamber c USING (chamber_id)
WHERE t.status <> 'отменено'
GROUP BY t.shift_date, c.chamber_id, c.name, c.capacity
ORDER BY t.shift_date, c.name
LIMIT 12;

-- Q4. Статистика испытаний отпускной прочности по партиям (ОТК, А3)
SELECT b.batch_no, p.mark, s.kind, count(r.*) AS n,
       round(avg(r.strength_mpa), 2) AS mean_mpa,
       round(stddev_samp(r.strength_mpa), 2) AS s_mpa,
       round(100 * stddev_samp(r.strength_mpa) / avg(r.strength_mpa), 1) AS v_pct,
       min(r.strength_mpa) AS min_mpa, b.status
FROM strength_test s
JOIN test_result r USING (test_id)
JOIN batch b USING (batch_id)
JOIN product p USING (product_id)
GROUP BY b.batch_no, p.mark, s.kind, b.status
ORDER BY b.batch_no;

-- Q5. Остатки склада готовой продукции по партиям и штабелям (кладовщик)
SELECT mark, batch_no, made_on, status, made, placed, shipped, on_hand, stacks
FROM v_warehouse_stock
WHERE on_hand > 0
ORDER BY mark, made_on;

-- Q6. Свободное место в штабелях для марки ПК 60.12-8 (кладовщик, А4)
SELECT sp.stack_no, sp.zone, sp.max_qty,
       coalesce(sum(pl.quantity), 0) AS occupied,
       least(sp.max_qty, pr.max_stack) - coalesce(sum(pl.quantity), 0) AS free
FROM storage_place sp
CROSS JOIN (SELECT product_id, max_stack FROM product WHERE mark = 'ПК 60.12-8') pr
LEFT JOIN placement pl ON pl.place_id = sp.place_id
WHERE sp.product_id IS NULL OR sp.product_id = pr.product_id
GROUP BY sp.place_id, sp.stack_no, sp.zone, sp.max_qty, pr.max_stack
HAVING least(sp.max_qty, pr.max_stack) - coalesce(sum(pl.quantity), 0) > 0
ORDER BY sp.stack_no;

-- Q7. Статус заказов и риск срыва срока (менеджер)
SELECT order_no, customer, due_date, status, ordered, planned, shipped, ready_on, due_risk
FROM v_order_status
ORDER BY due_date, order_no;

-- Q8. Позиции с опозданием: готовность позиции позже её срока (менеджер, А1)
SELECT o.order_no, i.line_no, p.mark, coalesce(i.due_date, o.due_date) AS due,
       max(t.shift_date + 1 + p.release_days) AS ready,
       max(t.shift_date + 1 + p.release_days) - coalesce(i.due_date, o.due_date) AS late_days
FROM order_item i
JOIN customer_order o USING (order_id)
JOIN product p USING (product_id)
JOIN production_task t ON t.order_id = i.order_id AND t.line_no = i.line_no
GROUP BY o.order_no, i.line_no, p.mark, i.due_date, o.due_date
HAVING max(t.shift_date + 1 + p.release_days) > coalesce(i.due_date, o.due_date)
ORDER BY late_days DESC;

-- Q9. Отгрузки: состав ТТН, масса и загрузка машины (кладовщик, А5)
SELECT s.waybill_no, o.order_no, v.plate, v.capacity_t,
       string_agg(p.mark || ' × ' || si.quantity, ', ') AS items,
       sum(si.quantity * p.mass_t) AS mass_t,
       round(100 * sum(si.quantity * p.mass_t) / v.capacity_t) AS load_pct
FROM shipment s
JOIN customer_order o USING (order_id)
JOIN vehicle v USING (vehicle_id)
JOIN shipment_item si USING (shipment_id)
JOIN batch b ON b.batch_id = si.batch_id
JOIN product p ON p.product_id = b.product_id
GROUP BY s.waybill_no, o.order_no, v.plate, v.capacity_t;

-- Q10. Журнал смены статусов заказов (аудит, заполняется триггером)
SELECT o.order_no, l.old_status, l.new_status, l.changed_by, l.changed_at::timestamp(0)
FROM order_status_log l JOIN customer_order o USING (order_id)
ORDER BY l.log_id
LIMIT 10;

-- ---------- Планы выполнения ----------
-- E1 (к Q1): выборка сменного задания по дате — индекс ix_task_shift (shift_date, chamber_id)
EXPLAIN (ANALYZE, BUFFERS, COSTS)
SELECT t.task_id, t.form_id, t.chamber_id, t.quantity
FROM production_task t
WHERE t.shift_date = DATE '2026-12-01';

-- E2 (к Q4): статистика прочности по партиям
EXPLAIN (ANALYZE, BUFFERS)
SELECT b.batch_no, count(*), avg(r.strength_mpa), stddev_samp(r.strength_mpa)
FROM strength_test s JOIN test_result r USING (test_id) JOIN batch b USING (batch_id)
GROUP BY b.batch_no;

-- E3 (к Q7): представление статуса заказов
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM v_order_status;

-- E1' : тот же запрос с запретом последовательного чтения — показывает, что индекс применим
-- (на 65 строках планировщик закономерно выбирает Seq Scan как более дешёвый)
BEGIN;
SET LOCAL enable_seqscan = off;
EXPLAIN (ANALYZE, BUFFERS, COSTS)
SELECT t.task_id, t.form_id, t.chamber_id, t.quantity
FROM production_task t
WHERE t.shift_date = DATE '2026-12-01';
ROLLBACK;
