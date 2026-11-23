"""Строит физическую ER-диаграмму (Graphviz) по выгрузке каталога catalog.sql.

python gen_er.py  ->  er_full.dot/png (все таблицы, компактно) и er_part1..3 (с типами)
"""
import csv
import subprocess
from collections import defaultdict

cols = defaultdict(list)
for t, _, name, typ, nn, keys in csv.reader(open("cols.tsv", encoding="utf-8"), delimiter="\t"):
    cols[t].append((name, typ, nn == "t", keys))
fks = [tuple(r) for r in csv.reader(open("fks.tsv", encoding="utf-8"), delimiter="\t")]
cols.pop("schema_migration", None)

PARTS = {
    "er_part1_orders": ("Заказы и отгрузка", ["customer", "customer_order", "order_item",
                        "order_status_log", "shipment", "shipment_item", "vehicle"]),
    "er_part2_production": ("Номенклатура, рецептуры и производство", [
        "product_kind", "concrete_class", "form_type", "product", "product_spec", "recipe",
        "recipe_component", "material", "material_movement", "production_line", "form",
        "curing_chamber", "production_task"]),
    "er_part3_quality_storage": ("Контроль качества и склад", [
        "employee", "batch", "strength_test", "test_result", "storage_place", "placement"]),
}
SHORT = {"character varying": "varchar", "timestamp with time zone": "timestamptz",
         "numeric": "numeric", "smallint": "smallint"}


def short(typ):
    for k, v in SHORT.items():
        typ = typ.replace(k, v)
    return typ.replace("zhbi.", "")


def esc(s):
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def table_html(t, detailed, external=False):
    head = "#d9d9d9" if external else "#1f4e79"
    fg = "black" if external else "white"
    rows = [f'<TR><TD COLSPAN="3" BGCOLOR="{head}"><FONT COLOR="{fg}"><B>{t}</B></FONT></TD></TR>']
    for name, typ, nn, keys in cols[t]:
        if external and "p" not in keys:
            continue
        if not detailed and not keys:
            continue
        k = " ".join(x for x, f in (("PK", "p"), ("FK", "f"), ("UQ", "u")) if f in keys)
        nm = f"<B>{esc(name)}</B>" if "p" in keys else esc(name)
        rows.append(f'<TR><TD ALIGN="LEFT">{k}</TD><TD ALIGN="LEFT" PORT="{name}">{nm}</TD>'
                    f'<TD ALIGN="LEFT">{esc(short(typ))}{"" if nn else " NULL"}</TD></TR>')
    return (f'  {t} [label=<<TABLE BORDER="0" CELLBORDER="1" CELLSPACING="0" CELLPADDING="3">'
            + "".join(rows) + "</TABLE>>];\n")


def edges(tables):
    out = ""
    for child, parent, _, ondel, mandatory in fks:
        if child in tables and parent in tables:
            arrow = "teetee" if mandatory == "t" else "teeodot"
            label = "" if ondel == "RESTRICT" else ondel
            out += (f'  {child} -> {parent} [arrowhead={arrow}, arrowtail=crowodot, dir=both, '
                    f'label="{label}", fontsize=9];\n')
    return out


def render(name, title, tables, detailed, external=()):
    dot = (f'digraph "{name}" {{\n  graph [rankdir=LR, splines=true, nodesep=0.4, ranksep=0.9, '
           f'label="{title}\\nсвязь: «вилка» — сторона «многие», || — обязательный родитель, o| — необязательный; '
           f'подпись — ON DELETE (без подписи — RESTRICT)", labelloc=t, fontsize=16, '
           f'fontname="DejaVu Sans"];\n'
           '  node [shape=plaintext, fontname="DejaVu Sans", fontsize=10];\n'
           '  edge [fontname="DejaVu Sans", color="#555555"];\n')
    for t in tables:
        dot += table_html(t, detailed)
    for t in external:
        dot += table_html(t, detailed, external=True)
    dot += edges(set(tables) | set(external))
    dot += "}\n"
    open(f"{name}.dot", "w", encoding="utf-8").write(dot)
    subprocess.run(["dot", "-Tpng", "-Gdpi=110", f"{name}.dot", "-o", f"{name}.png"], check=True)


for name, (title, tables) in PARTS.items():
    ext = sorted({p for c, p, *_ in fks if c in tables and p not in tables}
                 | {c for c, p, *_ in fks if p in tables and c not in tables})
    render(name, f"Физическая модель zhbi: {title} (PostgreSQL 16; серым — таблицы других частей)",
           tables, True, ext)
render("er_full", "Физическая модель БД zhbi_factory: 24 сущности + 2 служебные таблицы, ключи и связи (PostgreSQL 16)",
       sorted(cols), False)
print(len(cols), "таблиц,", len(fks), "внешних ключей")
