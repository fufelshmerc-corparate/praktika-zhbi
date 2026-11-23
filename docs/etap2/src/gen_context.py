"""Контекстная диаграмма верхнего уровня (IDEF0, A-0)."""
import subprocess
I = ["Заявка заказчика", "Цемент, заполнители,\\nарматурная сталь, добавки"]
C = ["ГОСТ 13015-2012,\\nГОСТ 18105-2018", "ГОСТ 26633-2015,\\nГОСТ 7473-2026", "Рабочие чертежи,\\nрецептуры, режимы ТВО", "Договор поставки"]
O = ["Принятые партии ЖБИ", "Документ о качестве,\\nТТН", "Акт о браке"]
M = ["Персонал завода\\n(роли процесса)", "Формы, линии,\\nкамеры ТВО, БСУ", "Склад ГП, транспорт", "ИС «ЖБИ-Заказ»\\n(проект)"]
lines = ['digraph A0 { graph [fontname="DejaVu Sans", label="Контекстная диаграмма A-0 (IDEF0): «Выполнить заказ на изготовление и поставку ЖБИ»", labelloc=t, fontsize=14, splines=line, pad=0.4];',
         'node [fontname="DejaVu Sans", fontsize=10, shape=plaintext]; edge [arrowsize=0.8];',
         'A0 [shape=box, width=8.4, height=2.2, fixedsize=true, fontsize=12, label="Выполнить заказ\\nна изготовление\\nи поставку ЖБИ\\n\\nA0", pos="0,0!"];']
def side(lst, kind):
    n = len(lst)
    for i, t in enumerate(lst):
        off = (i - (n - 1) / 2)
        pid = f"{kind}p{i}"
        if kind in "IO":
            y = -off * 0.7
            x_lbl, x_pt = (-6.4, -4.2) if kind == "I" else (6.4, 4.2)
            lines.append(f'{kind}{i} [label="{t}", pos="{x_lbl},{y}!"]; {pid} [shape=point, width=0.01, pos="{x_pt},{y}!"];')
            lines.append(f'{kind}{i} -> {pid};' if kind == "I" else f'{pid} -> {kind}{i} [arrowtail=none];')
        else:
            x = off * 2.0
            y_lbl, y_pt = (2.6, 1.1) if kind == "C" else (-2.6, -1.1)
            lines.append(f'{kind}{i} [label="{t}", pos="{x},{y_lbl}!"]; {pid} [shape=point, width=0.01, pos="{x},{y_pt}!"];')
            lines.append(f'{kind}{i} -> {pid};')
for lst, k in [(I, "I"), (O, "O"), (C, "C"), (M, "M")]:
    side(lst, k)
lines.append('}')
open("schemes/context_a0.dot", "w").write("\n".join(lines))
subprocess.run(["neato", "-n2" if False else "-Tpng", "-Gdpi=120", "schemes/context_a0.dot", "-o", "img/context_a0.png"], check=True)
