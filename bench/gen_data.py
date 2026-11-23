"""Генерация синтетических данных для замера (одинаковые входы для Python и Java)."""
import random
import sys
from datetime import date, timedelta

MARKS = ["ПК 60.12-8", "ФБС 24.4.6-Т", "С 90.30-8", "КС 15.9", "2ПБ 19-3"]
MASS = {"ПК 60.12-8": 2.80, "ФБС 24.4.6-Т": 1.30, "С 90.30-8": 2.03, "КС 15.9": 0.95,
        "2ПБ 19-3": 0.081}


def main() -> None:
    """Пишет items_<n>.csv и units_<n>.csv для размеров из аргументов."""
    rnd = random.Random(2026)
    for n in map(int, sys.argv[1:]):
        with open(f"data/items_{n}.csv", "w", encoding="utf-8") as f:
            for i in range(n):
                due = date(2026, 12, 1) + timedelta(days=rnd.randint(2, 40))
                f.write(f"З-{i:06d};1;{rnd.choice(MARKS)};{rnd.randint(1, 40)};{due}\n")
        with open(f"data/units_{n}.csv", "w", encoding="utf-8") as f:
            for _ in range(n):
                m = rnd.choice(MARKS)
                f.write(f"{m};{MASS[m]}\n")


if __name__ == "__main__":
    main()
