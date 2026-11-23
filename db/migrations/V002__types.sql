-- V002. Перечислимые типы и домены.
SET search_path = zhbi;

CREATE TYPE order_status    AS ENUM ('принят', 'в производстве', 'готов к отгрузке', 'отгружен', 'отменён');
CREATE TYPE item_status     AS ENUM ('принята', 'в производстве', 'изготовлена', 'отгружена', 'отменена');
CREATE TYPE recipe_status   AS ENUM ('проект', 'утверждена', 'архив');
CREATE TYPE line_technology AS ENUM ('агрегатно-поточная', 'стендовая', 'конвейерная');
CREATE TYPE form_state      AS ENUM ('исправна', 'в ремонте', 'списана');
CREATE TYPE task_status     AS ENUM ('запланировано', 'отформовано', 'отменено');
CREATE TYPE batch_status    AS ENUM ('изготовлена', 'на испытании', 'принята', 'забракована');
CREATE TYPE strength_kind   AS ENUM ('распалубочная', 'отпускная', 'проектная');
CREATE TYPE test_method     AS ENUM ('ГОСТ 10180 (образцы)', 'неразрушающий (ГОСТ 22690)');
CREATE TYPE material_kind   AS ENUM ('вяжущее', 'заполнитель', 'вода', 'добавка', 'арматура', 'закладные');

CREATE DOMAIN inn_code    AS varchar(12)   CHECK (VALUE ~ '^([0-9]{10}|[0-9]{12})$');
CREATE DOMAIN plate_no    AS varchar(9)    CHECK (VALUE ~ '^[АВЕКМНОРСТУХ][0-9]{3}[АВЕКМНОРСТУХ]{2}[0-9]{2,3}$');
CREATE DOMAIN pos_qty     AS integer       CHECK (VALUE > 0);
CREATE DOMAIN pos_num     AS numeric(12,3) CHECK (VALUE > 0);
CREATE DOMAIN nonneg_num  AS numeric(14,3) CHECK (VALUE >= 0);
CREATE DOMAIN percent_val AS smallint      CHECK (VALUE BETWEEN 1 AND 100);
CREATE DOMAIN email_addr  AS varchar(120)  CHECK (VALUE ~ '^[^@\s]+@[^@\s]+\.[^@\s]+$');

COMMENT ON DOMAIN inn_code IS 'ИНН: 10 цифр (юрлицо) или 12 (ИП)';
COMMENT ON DOMAIN plate_no IS 'Госномер РФ: буква, 3 цифры, 2 буквы, регион 2–3 цифры (буквы — кириллица, имеющие латинские аналоги)';
