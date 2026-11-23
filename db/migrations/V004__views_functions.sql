-- V004. Представления, функции и триггеры бизнес-правил.
SET search_path = zhbi;

-- ---------- Представления ----------
CREATE VIEW v_production_plan AS
SELECT t.shift_date,
       o.order_no,
       t.line_no,
       p.mark,
       ft.code              AS form_type,
       count(*)::int        AS forms,
       sum(t.quantity)::int AS quantity,
       string_agg(DISTINCT c.name, ', ' ORDER BY c.name) AS chambers,
       min(t.status::text)  AS status
FROM production_task t
JOIN customer_order o ON o.order_id = t.order_id
JOIN order_item i     ON i.order_id = t.order_id AND i.line_no = t.line_no
JOIN product p        ON p.product_id = i.product_id
JOIN form f           ON f.form_id = t.form_id
JOIN form_type ft     ON ft.form_type_id = f.form_type_id
JOIN curing_chamber c ON c.chamber_id = t.chamber_id
WHERE t.status <> 'отменено'
GROUP BY t.shift_date, o.order_no, t.line_no, p.mark, ft.code;
COMMENT ON VIEW v_production_plan IS 'План формования по сменам: позиция заказа, число форм и изделий, камеры ТВО';

CREATE VIEW v_warehouse_stock AS
WITH placed AS (SELECT batch_id, sum(quantity) AS qty FROM placement GROUP BY batch_id),
     shipped AS (SELECT batch_id, sum(quantity) AS qty FROM shipment_item GROUP BY batch_id)
SELECT p.mark,
       b.batch_no,
       b.made_on,
       b.status,
       b.quantity                                       AS made,
       coalesce(pl.qty, 0)::int                         AS placed,
       coalesce(sh.qty, 0)::int                         AS shipped,
       (coalesce(pl.qty, 0) - coalesce(sh.qty, 0))::int AS on_hand,
       (SELECT string_agg(sp.stack_no || ':' || pm.quantity, ', ' ORDER BY sp.stack_no)
          FROM placement pm JOIN storage_place sp ON sp.place_id = pm.place_id
         WHERE pm.batch_id = b.batch_id)                AS stacks
FROM batch b
JOIN product p ON p.product_id = b.product_id
LEFT JOIN placed pl  ON pl.batch_id = b.batch_id
LEFT JOIN shipped sh ON sh.batch_id = b.batch_id;
COMMENT ON VIEW v_warehouse_stock IS 'Остатки готовой продукции по партиям: размещено, отгружено, на складе';

CREATE VIEW v_order_status AS
WITH items AS (
    SELECT order_id, sum(quantity) AS ordered FROM order_item GROUP BY order_id),
plan AS (
    SELECT t.order_id, sum(t.quantity) AS planned,
           max(t.shift_date + p.release_days) AS ready_on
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
COMMENT ON VIEW v_order_status IS 'Статус заказов: заказано, запланировано, отгружено, готовность к сроку';

-- ---------- Аудит статусов заказа ----------
CREATE FUNCTION fn_order_status_audit() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = zhbi, pg_temp AS $$
BEGIN
    IF TG_OP = 'INSERT' OR NEW.status IS DISTINCT FROM OLD.status THEN
        INSERT INTO order_status_log (order_id, old_status, new_status, changed_by)
        VALUES (NEW.order_id, CASE WHEN TG_OP = 'UPDATE' THEN OLD.status END, NEW.status, session_user);
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_order_status_audit
    AFTER INSERT OR UPDATE OF status ON customer_order
    FOR EACH ROW EXECUTE FUNCTION fn_order_status_audit();

-- ---------- Проверка производственного задания ----------
CREATE FUNCTION fn_check_task() RETURNS trigger
LANGUAGE plpgsql SET search_path = zhbi, pg_temp AS $$
DECLARE
    v_form_type smallint; v_need_type smallint; v_places int; v_state form_state;
    v_cap int; v_used int;
BEGIN
    SELECT f.form_type_id, ft.places, f.state INTO v_form_type, v_places, v_state
      FROM form f JOIN form_type ft USING (form_type_id) WHERE f.form_id = NEW.form_id;
    SELECT p.form_type_id INTO v_need_type
      FROM order_item i JOIN product p USING (product_id)
     WHERE i.order_id = NEW.order_id AND i.line_no = NEW.line_no;
    IF v_form_type <> v_need_type THEN
        RAISE EXCEPTION 'Форма % не подходит для изделия позиции %/%', NEW.form_id, NEW.order_id, NEW.line_no
            USING ERRCODE = 'check_violation';
    END IF;
    IF v_state <> 'исправна' THEN
        RAISE EXCEPTION 'Форма % в состоянии «%»', NEW.form_id, v_state USING ERRCODE = 'check_violation';
    END IF;
    IF NEW.quantity > v_places THEN
        RAISE EXCEPTION 'В форме % мест, задано %', v_places, NEW.quantity USING ERRCODE = 'check_violation';
    END IF;
    SELECT capacity INTO v_cap FROM curing_chamber WHERE chamber_id = NEW.chamber_id;
    SELECT count(*) INTO v_used FROM production_task
     WHERE chamber_id = NEW.chamber_id AND shift_date = NEW.shift_date
       AND status <> 'отменено' AND task_id IS DISTINCT FROM NEW.task_id;
    IF NEW.status <> 'отменено' AND v_used >= v_cap THEN
        RAISE EXCEPTION 'Камера % на % заполнена (% из % форм)', NEW.chamber_id, NEW.shift_date, v_used, v_cap
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_check_task
    BEFORE INSERT OR UPDATE OF form_id, chamber_id, shift_date, quantity, order_id, line_no ON production_task
    FOR EACH ROW EXECUTE FUNCTION fn_check_task();

-- ---------- Списание материалов при формовании ----------
-- Потребность = объём изделия × количество × (1 + 2 % потерь) × расход на 1 м3 + спецификация × количество
-- (так же, как в алгоритме А2 Python/Java).
CREATE FUNCTION fn_write_off_materials() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = zhbi, pg_temp AS $$
DECLARE r record;
BEGIN
    IF NEW.status = 'отформовано' AND OLD.status = 'запланировано' THEN
        NEW.formed_at := coalesce(NEW.formed_at, now());
        FOR r IN
            SELECT rc.material_id, p.volume_m3 * NEW.quantity * 1.02 * rc.per_m3 AS amount
              FROM recipe_component rc
              JOIN order_item i ON i.order_id = NEW.order_id AND i.line_no = NEW.line_no
              JOIN product p    ON p.product_id = i.product_id
             WHERE rc.recipe_id = NEW.recipe_id
            UNION ALL
            SELECT ps.material_id, ps.per_unit * NEW.quantity
              FROM product_spec ps
              JOIN order_item i ON i.order_id = NEW.order_id AND i.line_no = NEW.line_no
             WHERE ps.product_id = i.product_id
        LOOP
            UPDATE material SET stock = stock - r.amount WHERE material_id = r.material_id;  -- CHECK stock >= 0
            INSERT INTO material_movement (material_id, task_id, delta, reason)
            VALUES (r.material_id, NEW.task_id, -r.amount, 'списание на формование');
        END LOOP;
    ELSIF NEW.status IS DISTINCT FROM OLD.status AND OLD.status <> 'запланировано' THEN
        RAISE EXCEPTION 'Переход статуса задания % → % запрещён', OLD.status, NEW.status
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_write_off_materials
    BEFORE UPDATE OF status ON production_task
    FOR EACH ROW EXECUTE FUNCTION fn_write_off_materials();

-- ---------- Размещение на складе ----------
CREATE FUNCTION fn_check_placement() RETURNS trigger
LANGUAGE plpgsql SET search_path = zhbi, pg_temp AS $$
DECLARE v_prod int; v_allowed int; v_max int; v_stack int; v_other int; v_total int;
BEGIN
    SELECT b.product_id, p.max_stack INTO v_prod, v_stack
      FROM batch b JOIN product p USING (product_id) WHERE b.batch_id = NEW.batch_id;
    SELECT product_id, max_qty INTO v_allowed, v_max FROM storage_place WHERE place_id = NEW.place_id;
    IF v_allowed IS NOT NULL AND v_allowed <> v_prod THEN
        RAISE EXCEPTION 'Штабель % предназначен для другой марки', NEW.place_id USING ERRCODE = 'check_violation';
    END IF;
    SELECT count(*) INTO v_other FROM placement pm JOIN batch b USING (batch_id)
     WHERE pm.place_id = NEW.place_id AND b.product_id <> v_prod;
    IF v_other > 0 THEN
        RAISE EXCEPTION 'В штабеле % уже лежат изделия другой марки', NEW.place_id USING ERRCODE = 'check_violation';
    END IF;
    SELECT coalesce(sum(quantity), 0) + NEW.quantity INTO v_total FROM placement
     WHERE place_id = NEW.place_id AND NOT (batch_id = NEW.batch_id AND TG_OP = 'UPDATE');
    IF v_total > least(v_max, v_stack) THEN
        RAISE EXCEPTION 'Штабель % переполнен: % > %', NEW.place_id, v_total, least(v_max, v_stack)
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_check_placement
    BEFORE INSERT OR UPDATE ON placement
    FOR EACH ROW EXECUTE FUNCTION fn_check_placement();

-- ---------- Запрет отгрузки непринятой партии и перегруза ----------
CREATE FUNCTION fn_check_shipment_item() RETURNS trigger
LANGUAGE plpgsql SET search_path = zhbi, pg_temp AS $$
DECLARE
    v_status batch_status; v_batch_no text; v_on_hand int; v_in_order int;
    v_cap numeric; v_mass numeric;
BEGIN
    SELECT status, batch_no INTO v_status, v_batch_no FROM batch WHERE batch_id = NEW.batch_id;
    IF v_status <> 'принята' THEN
        RAISE EXCEPTION 'Партия % не принята ОТК (статус «%»), отгрузка запрещена', v_batch_no, v_status
            USING ERRCODE = 'check_violation';
    END IF;
    SELECT count(*) INTO v_in_order
      FROM shipment s JOIN order_item i ON i.order_id = s.order_id
      JOIN batch b ON b.product_id = i.product_id
     WHERE s.shipment_id = NEW.shipment_id AND b.batch_id = NEW.batch_id;
    IF v_in_order = 0 THEN
        RAISE EXCEPTION 'Марки партии % нет в заказе отгрузки', v_batch_no USING ERRCODE = 'check_violation';
    END IF;
    SELECT (SELECT coalesce(sum(quantity), 0) FROM placement WHERE batch_id = NEW.batch_id)
         - (SELECT coalesce(sum(quantity), 0) FROM shipment_item
             WHERE batch_id = NEW.batch_id AND NOT (shipment_id = NEW.shipment_id AND TG_OP = 'UPDATE'))
      INTO v_on_hand;
    IF NEW.quantity > v_on_hand THEN
        RAISE EXCEPTION 'На складе партии % осталось % шт, запрошено %', v_batch_no, v_on_hand, NEW.quantity
            USING ERRCODE = 'check_violation';
    END IF;
    SELECT v.capacity_t INTO v_cap FROM shipment s JOIN vehicle v USING (vehicle_id)
     WHERE s.shipment_id = NEW.shipment_id;
    SELECT coalesce(sum(si.quantity * p.mass_t), 0) INTO v_mass
      FROM shipment_item si JOIN batch b USING (batch_id) JOIN product p USING (product_id)
     WHERE si.shipment_id = NEW.shipment_id AND NOT (si.batch_id = NEW.batch_id AND TG_OP = 'UPDATE');
    SELECT v_mass + NEW.quantity * p.mass_t INTO v_mass
      FROM batch b JOIN product p USING (product_id) WHERE b.batch_id = NEW.batch_id;
    IF v_mass > v_cap THEN
        RAISE EXCEPTION 'Перегруз: % т при грузоподъёмности % т', v_mass, v_cap USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_check_shipment_item
    BEFORE INSERT OR UPDATE ON shipment_item
    FOR EACH ROW EXECUTE FUNCTION fn_check_shipment_item();

-- ---------- Потребность в материалах на период (А2 средствами СУБД) ----------
CREATE FUNCTION fn_material_need(p_from date, p_to date)
RETURNS TABLE (material varchar, need numeric, stock numeric, lack numeric)
LANGUAGE sql STABLE SET search_path = zhbi, pg_temp AS $$
    WITH need AS (
        SELECT rc.material_id, sum(p.volume_m3 * t.quantity * 1.02 * rc.per_m3) AS amount
          FROM production_task t
          JOIN order_item i       ON i.order_id = t.order_id AND i.line_no = t.line_no
          JOIN product p          ON p.product_id = i.product_id
          JOIN recipe_component rc ON rc.recipe_id = t.recipe_id
         WHERE t.shift_date BETWEEN p_from AND p_to AND t.status = 'запланировано'
         GROUP BY rc.material_id
        UNION ALL
        SELECT ps.material_id, sum(ps.per_unit * t.quantity)
          FROM production_task t
          JOIN order_item i   ON i.order_id = t.order_id AND i.line_no = t.line_no
          JOIN product_spec ps ON ps.product_id = i.product_id
         WHERE t.shift_date BETWEEN p_from AND p_to AND t.status = 'запланировано'
         GROUP BY ps.material_id)
    SELECT m.name, round(sum(n.amount), 1), m.stock, greatest(round(sum(n.amount) - m.stock, 1), 0)
      FROM need n JOIN material m USING (material_id)
     GROUP BY m.name, m.stock
     ORDER BY m.name;
$$;
COMMENT ON FUNCTION fn_material_need(date, date) IS 'Потребность в материалах по запланированным заданиям за период и дефицит';
