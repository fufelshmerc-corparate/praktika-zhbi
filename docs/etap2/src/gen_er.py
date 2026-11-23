"""Генератор логической модели данных (нотация «воронья лапка», Graphviz)."""
import subprocess, sys

ENT = {  # id: (Имя, [(ключ, атрибут)])
 "customer": ("Заказчик", [("PK","id_заказчика"),("AK","ИНН"),("","наименование"),("","адрес"),("","телефон"),("","e-mail")]),
 "order": ("Заказ", [("PK","id_заказа"),("AK","номер_заказа"),("FK","id_заказчика"),("","дата_заказа"),("","срок_поставки"),("","адрес_доставки"),("","статус")]),
 "item": ("Позиция заказа", [("PK,FK","id_заказа"),("PK","номер_позиции"),("FK","id_изделия"),("","количество"),("","статус")]),
 "category": ("Вид изделия", [("PK","id_вида"),("","наименование"),("","нормативный_документ")]),
 "product": ("Изделие", [("PK","id_изделия"),("AK","марка"),("FK","id_вида"),("FK","код_класса"),("FK","id_типа_формы"),("","длина, ширина, высота"),("","объём_бетона_м3"),("","масса_т"),("","распалубочная_прочность_%"),("","отпускная_прочность_%"),("","макс_в_штабеле"),("","цена")]),
 "cclass": ("Класс бетона", [("PK","код_класса"),("","нормируемая_прочность_МПа")]),
 "recipe": ("Рецептура", [("PK","id_рецептуры"),("FK","код_класса"),("","марка_по_удобоукладываемости"),("","дата_утверждения"),("","статус")]),
 "material": ("Материал", [("PK","id_материала"),("AK","наименование"),("","вид"),("","единица_измерения"),("","остаток")]),
 "rcomp": ("Состав рецептуры", [("PK,FK","id_рецептуры"),("PK,FK","id_материала"),("","расход_на_м3")]),
 "pspec": ("Спецификация изделия", [("PK,FK","id_изделия"),("PK,FK","id_материала"),("","расход_на_штуку")]),
 "line": ("Технологическая линия", [("PK","id_линии"),("","наименование"),("","технология")]),
 "ftype": ("Тип формы", [("PK","id_типа_формы"),("","наименование"),("","мест_в_форме")]),
 "form": ("Форма", [("PK","id_формы"),("AK","инвентарный_номер"),("FK","id_типа_формы"),("FK","id_линии"),("","состояние")]),
 "chamber": ("Камера ТВО", [("PK","id_камеры"),("FK","id_линии"),("","наименование"),("","вместимость_форм")]),
 "employee": ("Сотрудник", [("PK","id_сотрудника"),("","ФИО"),("","должность")]),
 "task": ("Производственное задание", [("PK","id_задания"),("FK","id_заказа, номер_позиции"),("FK","id_формы"),("FK","id_камеры"),("FK","id_рецептуры"),("FK","id_партии (необяз.)"),("","дата_смены"),("","количество"),("","окончание_формования"),("","статус")]),
 "batch": ("Партия", [("PK","id_партии"),("AK","номер_партии"),("FK","id_изделия"),("FK","id_контролёра_ОТК"),("","дата_изготовления"),("","количество"),("","статус"),("","номер_документа_о_качестве")]),
 "test": ("Испытание прочности", [("PK","id_испытания"),("FK","id_партии"),("FK","id_лаборанта"),("","вид_прочности"),("","метод"),("","дата"),("","возраст_ч")]),
 "result": ("Результат испытания", [("PK,FK","id_испытания"),("PK","номер_образца"),("","прочность_МПа")]),
 "location": ("Место хранения", [("PK","id_места"),("","зона"),("","штабель"),("FK","id_изделия (необяз.)"),("","макс_количество")]),
 "placement": ("Размещение", [("PK,FK","id_партии"),("PK,FK","id_места"),("","количество")]),
 "vehicle": ("Транспортное средство", [("PK","id_тс"),("AK","госномер"),("","грузоподъёмность_т")]),
 "shipment": ("Отгрузка", [("PK","id_отгрузки"),("AK","номер_ТТН"),("FK","id_заказа"),("FK","id_тс"),("","дата")]),
 "sitem": ("Состав отгрузки", [("PK,FK","id_отгрузки"),("PK,FK","id_партии"),("","количество")]),
}
# (родитель, потомок, мин. у родителя: '1' или '0', у потомка: '0..*' или '1..*', идентифицирующая?)
REL = [
 ("customer","order","1","0..*",False), ("order","item","1","1..*",True),
 ("product","item","1","0..*",False), ("category","product","1","0..*",False),
 ("cclass","product","1","0..*",False), ("cclass","recipe","1","0..*",False),
 ("ftype","product","1","0..*",False), ("ftype","form","1","0..*",False),
 ("line","form","1","0..*",False), ("line","chamber","1","0..*",False),
 ("recipe","rcomp","1","1..*",True), ("material","rcomp","1","0..*",True),
 ("product","pspec","1","0..*",True), ("material","pspec","1","0..*",True),
 ("item","task","1","0..*",False), ("form","task","1","0..*",False),
 ("chamber","task","1","0..*",False), ("recipe","task","1","0..*",False),
 ("batch","task","0","0..*",False), ("product","batch","1","0..*",False),
 ("employee","batch","0","0..*",False), ("batch","test","1","0..*",False),
 ("employee","test","1","0..*",False), ("test","result","1","1..*",True),
 ("batch","placement","1","0..*",True), ("location","placement","1","0..*",True),
 ("product","location","0","0..*",False), ("order","shipment","1","0..*",False),
 ("vehicle","shipment","1","0..*",False), ("shipment","sitem","1","1..*",True),
 ("batch","sitem","1","0..*",True),
]
GROUPS = {
 "Продажи": ["customer","order","item"],
 "Номенклатура и технология": ["category","product","cclass","recipe","material","rcomp","pspec"],
 "Производственные ресурсы и план": ["line","ftype","form","chamber","task","employee"],
 "Качество": ["batch","test","result"],
 "Склад и отгрузка": ["location","placement","vehicle","shipment","sitem"],
}
COL = {"Продажи":"#E3F2FD","Номенклатура и технология":"#E8F5E9","Производственные ресурсы и план":"#FFF8E1","Качество":"#FCE4EC","Склад и отгрузка":"#EDE7F6"}

def table(eid):
    name, attrs = ENT[eid]
    g = next(k for k,v in GROUPS.items() if eid in v)
    rows = [f'<TR><TD COLSPAN="2" BGCOLOR="{COL[g]}"><B>{name}</B></TD></TR>', '<HR/>']
    pk = [a for a in attrs if "PK" in a[0]]; other = [a for a in attrs if "PK" not in a[0]]
    for k,a in pk:
        rows.append(f'<TR><TD ALIGN="LEFT"><FONT POINT-SIZE="9">{k}</FONT></TD><TD ALIGN="LEFT"><U>{a}</U></TD></TR>')
    rows.append('<HR/>')
    first = True
    for k,a in other:
        sides = ' SIDES="LRB"' if False else ''
        border = ' STYLE=""'
        kk = k if k else "&#160;"
        rows.append(f'<TR><TD ALIGN="LEFT"><FONT POINT-SIZE="9">{kk}</FONT></TD><TD ALIGN="LEFT">{a}</TD></TR>')
    return f'{eid} [label=<<TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="3">{"".join(rows)}</TABLE>>];'

out = ['digraph ER {', 'graph [rankdir=LR, fontname="DejaVu Sans", nodesep=0.35, ranksep=0.9, splines=spline, pad=0.3, labelloc=t, fontsize=20, label="Логическая модель данных «Выполнение заказа на изготовление и поставку ЖБИ» (нотация «воронья лапка»)"];',
       'node [shape=plaintext, fontname="DejaVu Sans", fontsize=10];', 'edge [dir=both, fontname="DejaVu Sans", fontsize=9, color="#37474F"];']
for i,(g,ids) in enumerate(GROUPS.items()):
    out.append(f'subgraph cluster_{i} {{ label="{g}"; style="rounded,dashed"; color="#90A4AE"; fontsize=12;')
    out += ["  "+table(e) for e in ids]
    out.append('}')
for p,c,pmin,cmult,ident in REL:
    tail = "teetee" if pmin=="1" else "teeodot"
    head = "crowtee" if cmult=="1..*" else "crowodot"
    style = "solid" if ident else "dashed"
    out.append(f'{p} -> {c} [arrowtail={tail}, arrowhead={head}, style={style}];')
out.append('}')
dot = "\n".join(out)
open(sys.argv[1]+".dot","w").write(dot)
subprocess.run(["dot","-Tpng","-Gdpi=110",sys.argv[1]+".dot","-o",sys.argv[1]+".png"],check=True)
subprocess.run(["dot","-Tsvg",sys.argv[1]+".dot","-o",sys.argv[1]+".svg"],check=True)
print(len(ENT),"entities",len(REL),"relations")
