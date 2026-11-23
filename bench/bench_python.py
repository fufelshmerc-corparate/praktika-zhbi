"""Замер времени процедурной реализации (Python) на синтетических данных."""
import sys
import time
from datetime import date

sys.path.insert(0, "../python/src")
from zhbi import demo_data as d  # noqa: E402
from zhbi.scheduling import schedule_edd  # noqa: E402
from zhbi.shipping import pack_ffd  # noqa: E402


def best(func, repeat=3):
    """Лучшее время из repeat запусков, мс, и результат."""
    times, res = [], None
    for _ in range(repeat):
        t0 = time.perf_counter()
        res = func()
        times.append((time.perf_counter() - t0) * 1000)
    return min(times), res


def main() -> None:
    """A1 и A5 для размеров из аргументов: a1:n или a5:n."""
    for arg in sys.argv[1:]:
        alg, n = arg.split(":")
        n = int(n)
        if alg == "a1":
            items = []
            for line in open(f"data/items_{n}.csv", encoding="utf-8"):
                o, ln, m, q, due = line.strip().split(";")
                items.append((o, int(ln), m, int(q), date.fromisoformat(due)))
            k = max(1, n // 100)
            forms = {t: (c * k, p) for t, (c, p) in d.FORMS.items()}
            ms, (plan, summ) = best(lambda: schedule_edd(
                items, d.PRODUCTS, forms, d.CHAMBER_CAPACITY * k, d.PLAN_START,
                horizon_days=60))
            late = sum(s["late_days"] or 0 for s in summ.values())
            print(f"python;A1;{n};{ms:.1f};rows={len(plan)};late={late}")
        else:
            units = []
            for line in open(f"data/units_{n}.csv", encoding="utf-8"):
                m, w = line.strip().split(";")
                units.append((m, float(w)))
            vehicles = [(f"ТС{i}", 20.0) for i in range(n)]
            ms, (loads, rest) = best(lambda: pack_ffd(units, vehicles))
            print(f"python;A5;{n};{ms:.1f};trips={len(loads)};rest={len(rest)}")


if __name__ == "__main__":
    main()
