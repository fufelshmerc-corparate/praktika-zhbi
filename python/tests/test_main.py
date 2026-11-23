"""Тесты консольной точки входа main.py: демо-прогон, меню, режим --db."""

import os
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "src"))
sys.path.insert(0, str(ROOT))

import main
from zhbi import demo_data


def run(monkeypatch, capsys, argv, answers=()):
    """Запускает main.main() с аргументами и ответами меню, возвращает вывод."""
    monkeypatch.setattr(sys, "argv", ["main.py", *argv])
    feed = iter(answers)
    monkeypatch.setattr("builtins.input", lambda _prompt="": next(feed))
    monkeypatch.setattr(main, "d", demo_data)
    main.main()
    return capsys.readouterr().out


def test_demo_runs_all_sections(monkeypatch, capsys):
    out = run(monkeypatch, capsys, ["--demo"])
    for title in ("А1.", "А2.", "А3.", "А4.", "А5.", "Заказы"):
        assert title in out
    assert "З-104/2 ПК 60.12-8     срок 04.12" in out


def test_menu_unknown_choice_and_exit(monkeypatch, capsys):
    out = run(monkeypatch, capsys, [], answers=["2", "9", "0"])
    assert "А2." in out
    assert "Нет такого пункта" in out
    assert "А1." not in out


@pytest.mark.skipif(os.environ.get("ZHBI_TEST_DB") != "1", reason="нет ZHBI_TEST_DB=1")
def test_demo_from_db_equals_memory(monkeypatch, capsys):
    memory = run(monkeypatch, capsys, ["--demo"])
    database = run(monkeypatch, capsys, ["--demo", "--db"])
    assert database == memory
