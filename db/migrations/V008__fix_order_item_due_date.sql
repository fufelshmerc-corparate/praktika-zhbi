-- D-04: в модели данных (логической модели этапа 2 и физической V003) срок есть только у заказа,
-- а приложения (OrderItem в Python и Java) работают со сроком позиции, и в демо-данных
-- срок позиции может отличаться от срока заказа (З-104/2 — 04.12 при сроке заказа 03.12).
-- Добавляется необязательный срок позиции; если он не задан, действует срок заказа.
SET search_path = zhbi;
ALTER TABLE order_item ADD COLUMN due_date date;
COMMENT ON COLUMN order_item.due_date IS 'Срок позиции; NULL — действует срок заказа';
UPDATE order_item i SET due_date = DATE '2026-12-04'
  FROM customer_order o
 WHERE o.order_id = i.order_id AND o.order_no = 'З-104' AND i.line_no = 2;
-- Риск срыва срока оценивается по каждой позиции с её собственным сроком.
CREATE OR REPLACE VIEW v_order_status AS
WITH items AS (
    SELECT order_id, sum(quantity) AS ordered FROM order_item GROUP BY order_id),
item_plan AS (
    SELECT t.order_id, t.line_no, sum(t.quantity) AS planned,
           max(t.shift_date + 1 + p.release_days) AS ready_on  -- +1 сутки ТВО
    FROM production_task t
    JOIN order_item i ON i.order_id = t.order_id AND i.line_no = t.line_no
    JOIN product p    ON p.product_id = i.product_id
    WHERE t.status <> 'отменено'
    GROUP BY t.order_id, t.line_no),
plan AS (
    SELECT ip.order_id, sum(ip.planned) AS planned, max(ip.ready_on) AS ready_on,
           bool_or(ip.ready_on > coalesce(i.due_date, o.due_date)) AS late
    FROM item_plan ip
    JOIN order_item i     ON i.order_id = ip.order_id AND i.line_no = ip.line_no
    JOIN customer_order o ON o.order_id = ip.order_id
    GROUP BY ip.order_id),
ship AS (
    SELECT s.order_id, sum(si.quantity) AS shipped
    FROM shipment s JOIN shipment_item si ON si.shipment_id = s.shipment_id
    GROUP BY s.order_id)
SELECT o.order_no,
       c.name                           AS customer,
       o.order_date,
       o.due_date,
       o.status,
       coalesce(it.ordered, 0)::int     AS ordered,
       coalesce(pl.planned, 0)::int     AS planned,
       coalesce(sh.shipped, 0)::int     AS shipped,
       pl.ready_on,
       CASE WHEN o.status IN ('отгружен', 'отменён') THEN NULL
            WHEN pl.ready_on IS NULL THEN 'не запланирован'
            WHEN pl.late THEN 'риск срыва срока'
            ELSE 'в срок' END            AS due_risk
FROM customer_order o
JOIN customer c   ON c.customer_id = o.customer_id
LEFT JOIN items it ON it.order_id = o.order_id
LEFT JOIN plan pl  ON pl.order_id = o.order_id
LEFT JOIN ship sh  ON sh.order_id = o.order_id;
