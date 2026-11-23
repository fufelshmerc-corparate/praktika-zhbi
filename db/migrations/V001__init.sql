-- V001. Схема и служебная таблица учёта миграций.
CREATE SCHEMA IF NOT EXISTS zhbi;
COMMENT ON SCHEMA zhbi IS 'ЖБИ-Заказ: выполнение заказа на заводе железобетонных изделий (учебный проект)';

CREATE TABLE IF NOT EXISTS zhbi.schema_migration (
    version     varchar(10)  PRIMARY KEY,
    description text         NOT NULL,
    applied_at  timestamptz  NOT NULL DEFAULT now()
);
COMMENT ON TABLE zhbi.schema_migration IS 'Применённые миграции (заполняет deploy.sh)';
