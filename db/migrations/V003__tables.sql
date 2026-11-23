-- V003. Таблицы физической модели (24 сущности логической модели этапа 2) и журнал аудита.
SET search_path = zhbi;

-- ===== Продажи =====
CREATE TABLE customer (
    customer_id  integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    inn          inn_code      NOT NULL UNIQUE,
    name         varchar(200)  NOT NULL,
    address      varchar(300),
    phone        varchar(20),
    email        email_addr
);

CREATE TABLE customer_order (
    order_id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_no         varchar(20)  NOT NULL UNIQUE,
    customer_id      integer      NOT NULL REFERENCES customer ON UPDATE CASCADE ON DELETE RESTRICT,
    order_date       date         NOT NULL DEFAULT current_date,
    due_date         date         NOT NULL,
    delivery_address varchar(300),
    status           order_status NOT NULL DEFAULT 'принят',
    CONSTRAINT ck_order_dates CHECK (due_date >= order_date)
);

-- ===== Номенклатура и технология =====
CREATE TABLE product_kind (
    kind_id   smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name      varchar(100) NOT NULL UNIQUE,
    standard  varchar(60)  NOT NULL
);

CREATE TABLE concrete_class (
    class_code     varchar(5)   PRIMARY KEY CHECK (class_code ~ '^B[0-9]+(,[0-9])?$'),
    norm_strength  numeric(5,1) NOT NULL CHECK (norm_strength > 0)
);

CREATE TABLE form_type (
    form_type_id  smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code          varchar(20) NOT NULL UNIQUE,
    places        pos_qty     NOT NULL
);

CREATE TABLE product (
    product_id      integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    mark            varchar(30)   NOT NULL UNIQUE,
    name            varchar(150)  NOT NULL,
    kind_id         smallint      NOT NULL REFERENCES product_kind ON UPDATE CASCADE ON DELETE RESTRICT,
    class_code      varchar(5)    NOT NULL REFERENCES concrete_class ON UPDATE CASCADE ON DELETE RESTRICT,
    form_type_id    smallint      NOT NULL REFERENCES form_type ON UPDATE CASCADE ON DELETE RESTRICT,
    length_mm       pos_qty,
    width_mm        pos_qty,
    height_mm       pos_qty,
    volume_m3       numeric(7,3)  NOT NULL CHECK (volume_m3 > 0),
    mass_t          numeric(7,3)  NOT NULL CHECK (mass_t > 0),
    stripping_pct   percent_val,
    release_pct     percent_val   NOT NULL,
    release_days    smallint      NOT NULL DEFAULT 0 CHECK (release_days BETWEEN 0 AND 28),
    max_stack       pos_qty       NOT NULL,
    price_rub       numeric(12,2) CHECK (price_rub >= 0)
);

CREATE TABLE order_item (
    order_id    integer     NOT NULL REFERENCES customer_order ON UPDATE CASCADE ON DELETE CASCADE,
    line_no     smallint    NOT NULL CHECK (line_no > 0),
    product_id  integer     NOT NULL REFERENCES product ON UPDATE CASCADE ON DELETE RESTRICT,
    quantity    pos_qty     NOT NULL,
    status      item_status NOT NULL DEFAULT 'принята',
    PRIMARY KEY (order_id, line_no)
);

CREATE TABLE recipe (
    recipe_id      integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    class_code     varchar(5)    NOT NULL REFERENCES concrete_class ON UPDATE CASCADE ON DELETE RESTRICT,
    workability    varchar(5)    NOT NULL CHECK (workability ~ '^(П|Ж)[0-9]$'),
    approved_on    date,
    status         recipe_status NOT NULL DEFAULT 'проект',
    CONSTRAINT ck_recipe_approved CHECK (status = 'проект' OR approved_on IS NOT NULL)
);
-- не более одной утверждённой рецептуры на класс бетона
CREATE UNIQUE INDEX ux_recipe_one_approved ON recipe (class_code) WHERE status = 'утверждена';

CREATE TABLE material (
    material_id  integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name         varchar(100)  NOT NULL UNIQUE,
    kind         material_kind NOT NULL,
    unit         varchar(10)   NOT NULL DEFAULT 'кг',
    stock        nonneg_num    NOT NULL DEFAULT 0
);

CREATE TABLE recipe_component (
    recipe_id    integer      NOT NULL REFERENCES recipe ON UPDATE CASCADE ON DELETE CASCADE,
    material_id  integer      NOT NULL REFERENCES material ON UPDATE CASCADE ON DELETE RESTRICT,
    per_m3       pos_num      NOT NULL,
    PRIMARY KEY (recipe_id, material_id)
);

CREATE TABLE product_spec (
    product_id   integer  NOT NULL REFERENCES product ON UPDATE CASCADE ON DELETE CASCADE,
    material_id  integer  NOT NULL REFERENCES material ON UPDATE CASCADE ON DELETE RESTRICT,
    per_unit     pos_num  NOT NULL,
    PRIMARY KEY (product_id, material_id)
);

-- ===== Производственные ресурсы и план =====
CREATE TABLE production_line (
    line_id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        varchar(60)     NOT NULL UNIQUE,
    technology  line_technology NOT NULL
);

CREATE TABLE form (
    form_id       integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    inventory_no  varchar(20) NOT NULL UNIQUE,
    form_type_id  smallint    NOT NULL REFERENCES form_type ON UPDATE CASCADE ON DELETE RESTRICT,
    line_id       smallint    NOT NULL REFERENCES production_line ON UPDATE CASCADE ON DELETE RESTRICT,
    state         form_state  NOT NULL DEFAULT 'исправна'
);

CREATE TABLE curing_chamber (
    chamber_id  smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    line_id     smallint    NOT NULL REFERENCES production_line ON UPDATE CASCADE ON DELETE RESTRICT,
    name        varchar(30) NOT NULL UNIQUE,
    capacity    pos_qty     NOT NULL
);

CREATE TABLE employee (
    employee_id  integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name    varchar(120) NOT NULL,
    position     varchar(80)  NOT NULL
);

CREATE TABLE batch (
    batch_id       integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    batch_no       varchar(20)  NOT NULL UNIQUE,
    product_id     integer      NOT NULL REFERENCES product ON UPDATE CASCADE ON DELETE RESTRICT,
    qc_employee_id integer      REFERENCES employee ON UPDATE CASCADE ON DELETE SET NULL,
    made_on        date         NOT NULL,
    quantity       pos_qty      NOT NULL,
    status         batch_status NOT NULL DEFAULT 'изготовлена',
    quality_doc_no varchar(30),
    CONSTRAINT ck_batch_accepted_doc CHECK (status <> 'принята' OR quality_doc_no IS NOT NULL)
);

CREATE TABLE production_task (
    task_id     integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id    integer     NOT NULL,
    line_no     smallint    NOT NULL,
    form_id     integer     NOT NULL REFERENCES form ON UPDATE CASCADE ON DELETE RESTRICT,
    chamber_id  smallint    NOT NULL REFERENCES curing_chamber ON UPDATE CASCADE ON DELETE RESTRICT,
    recipe_id   integer     NOT NULL REFERENCES recipe ON UPDATE CASCADE ON DELETE RESTRICT,
    batch_id    integer     REFERENCES batch ON UPDATE CASCADE ON DELETE SET NULL,
    shift_date  date        NOT NULL,
    quantity    pos_qty     NOT NULL,
    formed_at   timestamptz,
    status      task_status NOT NULL DEFAULT 'запланировано',
    FOREIGN KEY (order_id, line_no) REFERENCES order_item ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT ux_task_form_shift UNIQUE (form_id, shift_date),          -- форма делает один оборот в сутки
    CONSTRAINT ck_task_formed CHECK (status <> 'отформовано' OR formed_at IS NOT NULL)
);

-- ===== Качество =====
CREATE TABLE strength_test (
    test_id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    batch_id        integer       NOT NULL REFERENCES batch ON UPDATE CASCADE ON DELETE CASCADE,
    lab_employee_id integer       NOT NULL REFERENCES employee ON UPDATE CASCADE ON DELETE RESTRICT,
    kind            strength_kind NOT NULL,
    method          test_method   NOT NULL DEFAULT 'ГОСТ 10180 (образцы)',
    tested_on       date          NOT NULL,
    age_hours       smallint      NOT NULL CHECK (age_hours > 0)
);

CREATE TABLE test_result (
    test_id       integer      NOT NULL REFERENCES strength_test ON UPDATE CASCADE ON DELETE CASCADE,
    sample_no     smallint     NOT NULL CHECK (sample_no > 0),
    strength_mpa  numeric(5,2) NOT NULL CHECK (strength_mpa > 0 AND strength_mpa < 200),
    PRIMARY KEY (test_id, sample_no)
);

-- ===== Склад и отгрузка =====
CREATE TABLE storage_place (
    place_id    integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    zone        char(1)     NOT NULL CHECK (zone ~ '^[A-Z]$'),
    stack_no    varchar(10) NOT NULL UNIQUE,
    max_qty     pos_qty     NOT NULL,
    product_id  integer     REFERENCES product ON UPDATE CASCADE ON DELETE SET NULL
);

CREATE TABLE placement (
    batch_id  integer NOT NULL REFERENCES batch ON UPDATE CASCADE ON DELETE CASCADE,
    place_id  integer NOT NULL REFERENCES storage_place ON UPDATE CASCADE ON DELETE RESTRICT,
    quantity  pos_qty NOT NULL,
    PRIMARY KEY (batch_id, place_id)
);

CREATE TABLE vehicle (
    vehicle_id   integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    plate        plate_no     NOT NULL UNIQUE,
    capacity_t   numeric(5,2) NOT NULL CHECK (capacity_t > 0 AND capacity_t <= 60)
);

CREATE TABLE shipment (
    shipment_id  integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    waybill_no   varchar(20) NOT NULL UNIQUE,
    order_id     integer     NOT NULL REFERENCES customer_order ON UPDATE CASCADE ON DELETE RESTRICT,
    vehicle_id   integer     NOT NULL REFERENCES vehicle ON UPDATE CASCADE ON DELETE RESTRICT,
    shipped_on   date        NOT NULL DEFAULT current_date
);

CREATE TABLE shipment_item (
    shipment_id  integer NOT NULL REFERENCES shipment ON UPDATE CASCADE ON DELETE CASCADE,
    batch_id     integer NOT NULL REFERENCES batch ON UPDATE CASCADE ON DELETE RESTRICT,
    quantity     pos_qty NOT NULL,
    PRIMARY KEY (shipment_id, batch_id)
);

-- ===== Технические таблицы (вне логической модели) =====
CREATE TABLE order_status_log (
    log_id      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id    integer      NOT NULL REFERENCES customer_order ON UPDATE CASCADE ON DELETE CASCADE,
    old_status  order_status,
    new_status  order_status NOT NULL,
    changed_by  name         NOT NULL DEFAULT current_user,
    changed_at  timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE material_movement (
    movement_id  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    material_id  integer       NOT NULL REFERENCES material ON UPDATE CASCADE ON DELETE RESTRICT,
    task_id      integer       REFERENCES production_task ON UPDATE CASCADE ON DELETE SET NULL,
    delta        numeric(14,3) NOT NULL CHECK (delta <> 0),
    reason       varchar(60)   NOT NULL,
    moved_at     timestamptz   NOT NULL DEFAULT now()
);

-- ===== Индексы под типовые запросы (PK/UNIQUE индексируются автоматически) =====
CREATE INDEX ix_order_customer      ON customer_order (customer_id);
CREATE INDEX ix_order_due_active    ON customer_order (due_date) WHERE status IN ('принят', 'в производстве');
CREATE INDEX ix_order_item_product  ON order_item (product_id);
CREATE INDEX ix_product_kind        ON product (kind_id);
CREATE INDEX ix_product_form_type   ON product (form_type_id);
CREATE INDEX ix_form_type_line      ON form (form_type_id, line_id);
CREATE INDEX ix_task_shift          ON production_task (shift_date, chamber_id);
CREATE INDEX ix_task_item           ON production_task (order_id, line_no);
CREATE INDEX ix_task_batch          ON production_task (batch_id);
CREATE INDEX ix_batch_product_made  ON batch (product_id, made_on);
CREATE INDEX ix_batch_status        ON batch (status);
CREATE INDEX ix_test_batch          ON strength_test (batch_id, kind);
CREATE INDEX ix_placement_place     ON placement (place_id);
CREATE INDEX ix_shipment_order      ON shipment (order_id);
CREATE INDEX ix_shipment_vehicle    ON shipment (vehicle_id);
CREATE INDEX ix_shipment_item_batch ON shipment_item (batch_id);
CREATE INDEX ix_status_log_order    ON order_status_log (order_id, changed_at);
CREATE INDEX ix_movement_material   ON material_movement (material_id, moved_at);

-- ===== Комментарии =====
COMMENT ON TABLE customer         IS 'Заказчик';
COMMENT ON TABLE customer_order   IS 'Заказ на изготовление и поставку ЖБИ';
COMMENT ON TABLE order_item       IS 'Позиция заказа (идентифицирующая связь с заказом)';
COMMENT ON TABLE product_kind     IS 'Вид изделия (плиты, блоки ФБС, сваи, кольца, перемычки) и нормативный документ';
COMMENT ON TABLE product          IS 'Изделие (марка) — справочник номенклатуры';
COMMENT ON TABLE concrete_class   IS 'Класс бетона по прочности на сжатие и нормируемая прочность, МПа';
COMMENT ON TABLE recipe           IS 'Рецептура (подбор состава) бетонной смеси';
COMMENT ON TABLE material         IS 'Материал склада сырья и текущий остаток';
COMMENT ON TABLE recipe_component IS 'Состав рецептуры: расход материала на 1 м3 смеси';
COMMENT ON TABLE product_spec     IS 'Спецификация изделия: арматура и закладные на 1 шт';
COMMENT ON TABLE production_line  IS 'Технологическая линия';
COMMENT ON TABLE form_type        IS 'Тип формы и число мест (изделий) в форме';
COMMENT ON TABLE form             IS 'Форма (инвентарная единица)';
COMMENT ON TABLE curing_chamber   IS 'Камера тепловлажностной обработки (ТВО), вместимость — форм за цикл (сутки)';
COMMENT ON TABLE employee         IS 'Сотрудник (технолог, лаборант, контролёр ОТК, кладовщик)';
COMMENT ON TABLE production_task  IS 'Производственное (сменное) задание: одна форма на одну смену';
COMMENT ON TABLE batch            IS 'Партия изделий одной марки, изготовленная в одни сутки';
COMMENT ON TABLE strength_test    IS 'Испытание прочности бетона партии (ГОСТ 18105-2018)';
COMMENT ON TABLE test_result      IS 'Результат испытания по образцу (серии)';
COMMENT ON TABLE storage_place    IS 'Место хранения (штабель) склада готовой продукции';
COMMENT ON TABLE placement        IS 'Размещение партии по штабелям';
COMMENT ON TABLE vehicle          IS 'Транспортное средство';
COMMENT ON TABLE shipment         IS 'Отгрузка (рейс) по товарно-транспортной накладной';
COMMENT ON TABLE shipment_item    IS 'Состав отгрузки: партия и количество';
COMMENT ON TABLE order_status_log  IS 'Аудит изменений статуса заказа (заполняет триггер)';
COMMENT ON TABLE material_movement IS 'Журнал движения материалов (списание при формовании — триггер)';

COMMENT ON COLUMN product.release_pct      IS 'Отпускная прочность, % от класса бетона';
COMMENT ON COLUMN product.release_days     IS 'Минимальная выдержка до отпуска, сут';
COMMENT ON COLUMN product.max_stack        IS 'Предельное число изделий в штабеле';
COMMENT ON COLUMN storage_place.product_id IS 'Допустимая марка для штабеля; NULL — универсальный';
COMMENT ON COLUMN storage_place.max_qty    IS 'Вместимость штабеля, шт (дополнительно ограничивается product.max_stack)';
COMMENT ON COLUMN production_task.batch_id IS 'Партия; заполняется после формования';
COMMENT ON COLUMN batch.quality_doc_no     IS 'Номер документа о качестве; обязателен для принятой партии';
COMMENT ON COLUMN material.stock           IS 'Текущий остаток (сальдо), не может быть отрицательным';
