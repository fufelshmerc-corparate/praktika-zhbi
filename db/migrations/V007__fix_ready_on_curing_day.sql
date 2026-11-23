-- D-03: дата готовности заказа в v_order_status не учитывала сутки тепловлажностной обработки.
-- Готовность изделия = день формования + 1 сутки ТВО + дни до отпускной прочности (как в алгоритме А1).
SET search_path = zhbi;
CREATE OR REPLACE VIEW v_order_status AS
WITH items AS (
    SELECT order_id, sum(quantity) AS ordered FROM order_item GROUP BY order_id),
plan AS (
    SELECT t.order_id, sum(t.quantity) AS planned,
           max(t.shift_date + 1 + p.release_days) AS ready_on  -- +1 сутки ТВО
    FROM production_task t
    JOIN order_item i ON i.order_id = t.order_id AND i.line_no = t.line_no
    JOIN product p    ON p.product_id = i.product_id
    WHERE t.status <> 'отменено'
    GROUP BY t.order_id),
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
            WHEN pl.ready_on > o.due_date THEN 'риск срыва срока'
            ELSE 'в срок' END            AS due_risk
FROM customer_order o
JOIN customer c   ON c.customer_id = o.customer_id
LEFT JOIN items it ON it.order_id = o.order_id
LEFT JOIN plan pl  ON pl.order_id = o.order_id
LEFT JOIN ship sh  ON sh.order_id = o.order_id;
