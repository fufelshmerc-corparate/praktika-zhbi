-- V005. Роли и права по принципу минимальных привилегий.
-- Групповые роли без входа (NOLOGIN); пользователей с паролями создаёт администратор
-- (deploy.sh — из переменных окружения), пароли в репозитории не хранятся.
DO $$
DECLARE r text;
BEGIN
    FOREACH r IN ARRAY ARRAY['zhbi_reader', 'zhbi_technologist', 'zhbi_qc', 'zhbi_storekeeper', 'zhbi_manager'] LOOP
        IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = r) THEN
            EXECUTE format('CREATE ROLE %I NOLOGIN', r);
        END IF;
    END LOOP;
END $$;
COMMENT ON ROLE zhbi_reader       IS 'ЖБИ-Заказ: чтение справочников и представлений';
COMMENT ON ROLE zhbi_technologist IS 'ЖБИ-Заказ: технолог (план, задания, партии, рецептуры)';
COMMENT ON ROLE zhbi_qc           IS 'ЖБИ-Заказ: ОТК / лаборатория (испытания, приёмка партий)';
COMMENT ON ROLE zhbi_storekeeper  IS 'ЖБИ-Заказ: кладовщик (размещение, отгрузка, приход материалов)';
COMMENT ON ROLE zhbi_manager      IS 'ЖБИ-Заказ: менеджер по продажам (заказчики, заказы)';

GRANT zhbi_reader TO zhbi_technologist, zhbi_qc, zhbi_storekeeper, zhbi_manager;

REVOKE ALL ON SCHEMA zhbi FROM PUBLIC;
GRANT USAGE ON SCHEMA zhbi TO zhbi_reader;
REVOKE EXECUTE ON ALL FUNCTIONS IN SCHEMA zhbi FROM PUBLIC;

-- Чтение: справочники, представления и функция потребности — всем ролям
GRANT SELECT ON zhbi.product_kind, zhbi.product, zhbi.concrete_class, zhbi.form_type, zhbi.material,
                zhbi.production_line, zhbi.form, zhbi.curing_chamber, zhbi.storage_place, zhbi.vehicle,
                zhbi.v_production_plan, zhbi.v_warehouse_stock, zhbi.v_order_status
      TO zhbi_reader;
GRANT EXECUTE ON FUNCTION zhbi.fn_material_need(date, date) TO zhbi_reader;
GRANT EXECUTE ON FUNCTION zhbi.fn_order_status_audit(), zhbi.fn_check_task(), zhbi.fn_write_off_materials(),
                          zhbi.fn_check_placement(), zhbi.fn_check_shipment_item() TO zhbi_reader;

-- Менеджер: заказчики и заказы
GRANT SELECT, INSERT, UPDATE ON zhbi.customer, zhbi.customer_order, zhbi.order_item TO zhbi_manager;
GRANT DELETE ON zhbi.order_item TO zhbi_manager;
GRANT SELECT ON zhbi.shipment, zhbi.shipment_item, zhbi.order_status_log TO zhbi_manager;

-- Технолог: рецептуры, план, задания, партии; статус позиций и заказа «в производстве»
GRANT SELECT ON zhbi.customer_order, zhbi.order_item, zhbi.employee, zhbi.material_movement TO zhbi_technologist;
GRANT SELECT, INSERT, UPDATE ON zhbi.recipe, zhbi.recipe_component, zhbi.product_spec,
                                zhbi.production_task, zhbi.batch TO zhbi_technologist;
GRANT DELETE ON zhbi.production_task TO zhbi_technologist;
GRANT UPDATE (status) ON zhbi.customer_order, zhbi.order_item TO zhbi_technologist;
GRANT UPDATE (state) ON zhbi.form TO zhbi_technologist;

-- ОТК: испытания и приёмка партий (меняет только статус, контролёра и документ о качестве)
GRANT SELECT ON zhbi.batch, zhbi.employee TO zhbi_qc;
GRANT SELECT, INSERT, UPDATE ON zhbi.strength_test, zhbi.test_result TO zhbi_qc;
GRANT UPDATE (status, qc_employee_id, quality_doc_no) ON zhbi.batch TO zhbi_qc;

-- Кладовщик: размещение, отгрузка, приход материалов
GRANT SELECT ON zhbi.batch, zhbi.customer_order, zhbi.order_item, zhbi.material_movement TO zhbi_storekeeper;
GRANT SELECT, INSERT, UPDATE, DELETE ON zhbi.placement TO zhbi_storekeeper;
GRANT SELECT, INSERT ON zhbi.shipment, zhbi.shipment_item TO zhbi_storekeeper;
GRANT UPDATE (stock) ON zhbi.material TO zhbi_storekeeper;
GRANT INSERT ON zhbi.material_movement TO zhbi_storekeeper;
GRANT UPDATE (status) ON zhbi.customer_order TO zhbi_storekeeper;
