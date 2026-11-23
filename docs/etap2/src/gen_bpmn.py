"""Генератор BPMN 2.0 (XML + DI) для процесса «Выполнение заказа на изготовление и поставку ЖБИ»."""
from xml.sax.saxutils import escape

PX = 160          # левая граница пула
LBL = 30          # ширина заголовка пула
RIGHT = 3600      # правая граница пула
LANES = [         # id, имя, высота
    ("L1", "Менеджер по продажам", 180),
    ("L2", "Диспетчер ПДО", 215),
    ("L3", "Технолог", 160),
    ("L4", "БСУ и арматурный цех", 240),
    ("L5", "Формовочный цех", 180),
    ("L6", "Лаборатория и ОТК", 330),
    ("L7", "Склад ГП и логистика", 220),
]
POOL_Y = 150
lane_top = {}
y = POOL_Y
for lid, _, h in LANES:
    lane_top[lid] = (y, h)
    y += h
POOL_H = y - POOL_Y

def cy(lane, row=1):
    top, h = lane_top[lane]
    return top + (110 if row == 1 else 215)

E_ = {}   # элементы: id -> dict
def add(eid, kind, name, lane, x, row=1, yy=None, **kw):
    w, h = {"task": (140, 80), "gw": (50, 50), "ev": (36, 36)}[kind_cls(kind)]
    c = yy if yy is not None else cy(lane, row)
    E_[eid] = dict(id=eid, kind=kind, name=name, lane=lane, cx=x, cy=c, w=w, h=h, **kw)

def kind_cls(k):
    if k in ("task", "userTask", "manualTask", "serviceTask"):
        return "task"
    if k in ("exclusiveGateway", "parallelGateway"):
        return "gw"
    return "ev"

# ---- узлы ----
SX = 1.3
def X(v):
    return PX + (v - PX) * SX

def add2(eid, kind, name, lane, x, row=1, yy=None):
    add(eid, kind, name, lane, X(x), row, yy)

add2("Start", "startMsg", "Заявка заказчика получена", "L1", 230)
add2("T_reg", "userTask", "Зарегистрировать заказ, проверить остатки", "L1", 340)
add2("G_stock", "exclusiveGateway", "Изделия есть на складе?", "L1", 460)
add2("T_recipe", "userTask", "Назначить рецептуру бетона и режим ТВО", "L3", 580)
add2("Link_in", "linkCatch", "Перевыпуск", "L2", 670)
add2("G_m1", "exclusiveGateway", "", "L2", 740)
add2("T_plan", "userTask", "Составить график загрузки форм и камер ТВО", "L2", 850)
add2("G_forms", "exclusiveGateway", "Формы и камеры свободны к сроку?", "L2", 970)
add2("T_agree", "userTask", "Согласовать с заказчиком новый срок", "L1", 970)
add2("T_task", "userTask", "Выдать сменно-суточное задание", "L2", 1090)
add2("G_par1", "parallelGateway", "", "L4", 1200, yy=lane_top["L4"][0] + 140)
add2("T_mix", "manualTask", "Приготовить бетонную смесь по рецептуре", "L4", 1310, yy=lane_top["L4"][0] + 75)
add2("T_rebar", "manualTask", "Изготовить арматурные сетки и каркасы", "L4", 1310, yy=lane_top["L4"][0] + 190)
add2("G_par2", "parallelGateway", "", "L4", 1420, yy=lane_top["L4"][0] + 140)
add2("T_form", "manualTask", "Собрать форму, армировать, отформовать", "L5", 1530)
add2("T_tvo", "manualTask", "Провести тепловлажностную обработку", "L5", 1650)
add2("T_test", "userTask", "Испытать образцы, определить прочность", "L6", 1770)
add2("G_str", "exclusiveGateway", "Распалубочная прочность достигнута?", "L6", 1890)
add2("Timer", "timerCatch", "Выдержка 2 ч", "L6", 1890, row=2)
add2("T_accept", "userTask", "Распалубить и принять партию (ОТК)", "L6", 2000)
add2("G_ok", "exclusiveGateway", "Партия соответствует ГОСТ 13015?", "L6", 2120)
add2("T_defect", "userTask", "Оформить акт о браке, изолировать изделия", "L6", 2230, row=2)
add2("Link_out", "linkThrow", "Перевыпуск", "L6", 2345, row=2)
add2("T_mark", "userTask", "Промаркировать, оформить документ о качестве", "L6", 2230)
add2("T_store", "userTask", "Разместить партию на складе ГП", "L7", 2400)
add2("T_reserve", "userTask", "Зарезервировать изделия под заказ", "L7", 580)
add2("G_m2", "exclusiveGateway", "", "L7", 2510)
add2("T_ship", "userTask", "Скомплектовать и отгрузить заказ", "L7", 2620)
add2("End", "endMsg", "Заказ выполнен", "L7", 2730)

def b(e):  # границы
    return e["cx"] - e["w"] / 2, e["cy"] - e["h"] / 2, e["w"], e["h"]
def R(e): return (e["cx"] + e["w"] / 2, e["cy"])
def L(e): return (e["cx"] - e["w"] / 2, e["cy"])
def T(e): return (e["cx"], e["cy"] - e["h"] / 2)
def B(e): return (e["cx"], e["cy"] + e["h"] / 2)

F = []
def flow(s, t, name="", pts=None):
    S, Tt = E_[s], E_[t]
    if pts is None:
        if abs(S["cy"] - Tt["cy"]) < 1:
            pts = [R(S), L(Tt)]
        elif S["cx"] == Tt["cx"]:
            pts = [B(S), T(Tt)] if Tt["cy"] > S["cy"] else [T(S), B(Tt)]
        else:
            end = T(Tt) if Tt["cy"] > S["cy"] else B(Tt)
            pts = [R(S), (Tt["cx"], S["cy"]), end]
    F.append((f"Flow_{len(F)+1}", s, t, name, pts))

E = E_
cx = lambda k: E[k]["cx"]
cyy = lambda k: E[k]["cy"]
flow("Start", "T_reg")
flow("T_reg", "G_stock")
flow("G_stock", "T_recipe", "Нет")                      # вправо, затем вниз в L3
flow("G_stock", "T_reserve", "Да", [B(E["G_stock"]), (cx("G_stock"), cyy("T_reserve")), L(E["T_reserve"])])
flow("T_recipe", "G_m1", "", [R(E["T_recipe"]), (cx("G_m1"), cyy("T_recipe")), B(E["G_m1"])])
flow("Link_in", "G_m1")
flow("G_m1", "T_plan")
flow("T_plan", "G_forms")
flow("G_forms", "T_agree", "Нет", [T(E["G_forms"]), B(E["T_agree"])])
flow("T_agree", "G_m1", "", [L(E["T_agree"]), (cx("G_m1"), cyy("T_agree")), T(E["G_m1"])])
flow("G_forms", "T_task", "Да")
flow("T_task", "G_par1", "", [R(E["T_task"]), (cx("G_par1"), cyy("T_task")), T(E["G_par1"])])
flow("G_par1", "T_mix", "", [R(E["G_par1"]), (cx("G_par1") + 40, cyy("G_par1")), (cx("G_par1") + 40, cyy("T_mix")), L(E["T_mix"])])
flow("G_par1", "T_rebar", "", [B(E["G_par1"]), (cx("G_par1"), cyy("T_rebar")), L(E["T_rebar"])])
flow("T_mix", "G_par2", "", [R(E["T_mix"]), (cx("G_par2"), cyy("T_mix")), T(E["G_par2"])])
flow("T_rebar", "G_par2", "", [R(E["T_rebar"]), (cx("G_par2"), cyy("T_rebar")), B(E["G_par2"])])
flow("G_par2", "T_form", "", [R(E["G_par2"]), (cx("T_form"), cyy("G_par2")), T(E["T_form"])])
flow("T_form", "T_tvo")
flow("T_tvo", "T_test", "", [R(E["T_tvo"]), (cx("T_test"), cyy("T_tvo")), T(E["T_test"])])
flow("T_test", "G_str")
flow("G_str", "Timer", "Нет", [B(E["G_str"]), T(E["Timer"])])
flow("Timer", "T_test", "", [L(E["Timer"]), (cx("T_test"), cyy("Timer")), B(E["T_test"])])
flow("G_str", "T_accept", "Да")
flow("T_accept", "G_ok")
flow("G_ok", "T_mark", "Да")
flow("G_ok", "T_defect", "Нет", [B(E["G_ok"]), (cx("G_ok"), cyy("T_defect")), L(E["T_defect"])])
flow("T_defect", "Link_out")
flow("T_mark", "T_store", "", [R(E["T_mark"]), (cx("T_store"), cyy("T_mark")), T(E["T_store"])])
flow("T_store", "G_m2")
flow("T_reserve", "G_m2", "", [B(E["T_reserve"]), (cx("T_reserve"), lane_top["L7"][0] + 200), (cx("G_m2"), lane_top["L7"][0] + 200), B(E["G_m2"])])
flow("G_m2", "T_ship")
flow("T_ship", "End")

# ---- данные ----
DOBJ = [  # id, имя, dx-смещение, lane, task
    ("DO_order", "Заявка, спецификация", 0, "L1", "T_reg"),
    ("DO_recipe", "Рецептура, режим ТВО", 40, "L3", "T_recipe"),
    ("DO_plan", "График загрузки", 0, "L2", "T_plan"),
    ("DO_task", "Сменно-суточное задание", 0, "L2", "T_task"),
    ("DO_protocol", "Протокол испытаний", -40, "L6", "T_test"),
    ("DO_defect", "Акт о браке", 0, "L6r2", "T_defect"),
    ("DO_quality", "Документ о качестве", 0, "L6", "T_mark"),
    ("DO_ttn", "Товарно-транспортная накладная", 30, "L7", "T_ship"),
]
DS = ("DS_wh", "Учёт склада ГП", 0, "L7", ["T_store"])

CUST_Y, CUST_H = 40, 70
MSG = [  # id, from(task|'cust'), to, name
    ("Msg_1", "cust", "Start", "Заявка"),
    ("Msg_2", "T_agree", "cust", "Предложение срока"),
    ("Msg_3", "T_ship", "cust", "Продукция, документ о качестве, ТТН"),
]

TAG = {"userTask": "userTask", "manualTask": "manualTask", "task": "task",
       "exclusiveGateway": "exclusiveGateway", "parallelGateway": "parallelGateway",
       "startMsg": "startEvent", "endMsg": "endEvent", "timerCatch": "intermediateCatchEvent",
       "linkCatch": "intermediateCatchEvent", "linkThrow": "intermediateThrowEvent"}

out = []
w = out.append
w('<?xml version="1.0" encoding="UTF-8"?>')
w('<bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL" '
  'xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI" xmlns:dc="http://www.omg.org/spec/DD/20100524/DC" '
  'xmlns:di="http://www.omg.org/spec/DD/20100524/DI" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" '
  'id="Definitions_ZHBI" targetNamespace="http://bpmn.io/schema/bpmn" exporter="Camunda Modeler" exporterVersion="5.0.0">')
w('  <bpmn:collaboration id="Collaboration_ZHBI">')
w('    <bpmn:participant id="P_customer" name="Заказчик (строительная организация)" />')
w('    <bpmn:participant id="P_plant" name="Завод ЖБИ: выполнение заказа на изготовление и поставку ЖБИ" processRef="Process_Order" />')
for mid, s, t, n in MSG:
    w(f'    <bpmn:messageFlow id="{mid}" name="{escape(n)}" sourceRef="{"P_customer" if s=="cust" else s}" targetRef="{"P_customer" if t=="cust" else t}" />')
w('  </bpmn:collaboration>')
w('  <bpmn:process id="Process_Order" name="Выполнение заказа на изготовление и поставку ЖБИ" isExecutable="false">')
w('    <bpmn:laneSet id="LaneSet_1">')
for lid, ln, _ in LANES:
    w(f'      <bpmn:lane id="{lid}" name="{escape(ln)}">')
    for e in E.values():
        if e["lane"] == lid:
            w(f'        <bpmn:flowNodeRef>{e["id"]}</bpmn:flowNodeRef>')
    w('      </bpmn:lane>')
w('    </bpmn:laneSet>')
inc = {k: [] for k in E}; outg = {k: [] for k in E}
for fid, s, t, n, p in F:
    outg[s].append(fid); inc[t].append(fid)
assoc = []
for e in E.values():
    tag = TAG[e["kind"]]
    attrs = f' id="{e["id"]}" name="{escape(e["name"])}"'
    if e["kind"] in ("exclusiveGateway",) and len(outg[e["id"]]) > 1:
        pass
    w(f'    <bpmn:{tag}{attrs}>')
    for f in inc[e["id"]]:
        w(f'      <bpmn:incoming>{f}</bpmn:incoming>')
    for f in outg[e["id"]]:
        w(f'      <bpmn:outgoing>{f}</bpmn:outgoing>')
    for do in DOBJ:
        if do[4] == e["id"]:
            w(f'      <bpmn:dataOutputAssociation id="DOA_{do[0]}"><bpmn:targetRef>{do[0]}_ref</bpmn:targetRef></bpmn:dataOutputAssociation>')
    if e["id"] in DS[4]:
        w(f'      <bpmn:dataOutputAssociation id="DSA_{e["id"]}"><bpmn:targetRef>{DS[0]}</bpmn:targetRef></bpmn:dataOutputAssociation>')
    if e["kind"] in ("startMsg", "endMsg"):
        w(f'      <bpmn:messageEventDefinition id="MED_{e["id"]}" />')
    if e["kind"] == "timerCatch":
        w('      <bpmn:timerEventDefinition id="TED_1"><bpmn:timeDuration xsi:type="bpmn:tFormalExpression">PT2H</bpmn:timeDuration></bpmn:timerEventDefinition>')
    if e["kind"] in ("linkCatch", "linkThrow"):
        w(f'      <bpmn:linkEventDefinition id="LED_{e["id"]}" name="Перевыпуск" />')
    w(f'    </bpmn:{tag}>')
for fid, s, t, n, p in F:
    w(f'    <bpmn:sequenceFlow id="{fid}" name="{escape(n)}" sourceRef="{s}" targetRef="{t}" />')
for do in DOBJ:
    w(f'    <bpmn:dataObjectReference id="{do[0]}_ref" name="{escape(do[1])}" dataObjectRef="{do[0]}" />')
    w(f'    <bpmn:dataObject id="{do[0]}" />')
w(f'    <bpmn:dataStoreReference id="{DS[0]}" name="{escape(DS[1])}" />')
w('  </bpmn:process>')
# ---- DI ----
w('  <bpmndi:BPMNDiagram id="Diagram_1">')
w('    <bpmndi:BPMNPlane id="Plane_1" bpmnElement="Collaboration_ZHBI">')
w(f'      <bpmndi:BPMNShape id="P_customer_di" bpmnElement="P_customer" isHorizontal="true"><dc:Bounds x="{PX}" y="{CUST_Y}" width="{RIGHT-PX}" height="{CUST_H}" /></bpmndi:BPMNShape>')
w(f'      <bpmndi:BPMNShape id="P_plant_di" bpmnElement="P_plant" isHorizontal="true"><dc:Bounds x="{PX}" y="{POOL_Y}" width="{RIGHT-PX}" height="{POOL_H}" /></bpmndi:BPMNShape>')
for lid, ln, h in LANES:
    top, h = lane_top[lid]
    w(f'      <bpmndi:BPMNShape id="{lid}_di" bpmnElement="{lid}" isHorizontal="true"><dc:Bounds x="{PX+LBL}" y="{top}" width="{RIGHT-PX-LBL}" height="{h}" /></bpmndi:BPMNShape>')
for e in E.values():
    x, y0, ww, hh = b(e)
    extra = ' isMarkerVisible="true"' if e["kind"] == "exclusiveGateway" else ""
    lab = ""
    if kind_cls(e["kind"]) != "task" and e["name"]:
        lw = 120
        if kind_cls(e["kind"]) == "gw":
            lw = 130
            ly = y0 - 44
            lx = e["cx"] - lw / 2
            if e["id"] == "G_forms":
                ly = y0 + hh + 4; lw = 160; lx = e["cx"] - 80
        else:
            lw = 150
            ly = y0 + hh + 5
            lx = e["cx"] - lw / 2
        lab = f'<bpmndi:BPMNLabel><dc:Bounds x="{lx}" y="{ly}" width="{lw}" height="40" /></bpmndi:BPMNLabel>'
    w(f'      <bpmndi:BPMNShape id="{e["id"]}_di" bpmnElement="{e["id"]}"{extra}><dc:Bounds x="{x}" y="{y0}" width="{ww}" height="{hh}" />{lab}</bpmndi:BPMNShape>')
for do in DOBJ:
    lane = do[3]
    task = E[do[4]]
    if lane == "L6r2":
        x0, yy = task["cx"] + 52, task["cy"] + 48
        pts = [(task["cx"] + 40, task["cy"] + 40), (x0 + 10, yy)]
    else:
        x0, yy = task["cx"] - 18 + do[2], task["cy"] - 40 - 62
        pts = [(x0 + 18, task["cy"] - 40), (x0 + 18, yy + 50)]
    lxx = x0 - 112 if do[0] == "DO_protocol" else x0 + 40
    w(f'      <bpmndi:BPMNShape id="{do[0]}_di" bpmnElement="{do[0]}_ref"><dc:Bounds x="{x0}" y="{yy}" width="36" height="50" /><bpmndi:BPMNLabel><dc:Bounds x="{lxx}" y="{yy+5}" width="110" height="40" /></bpmndi:BPMNLabel></bpmndi:BPMNShape>')
    w(f'      <bpmndi:BPMNEdge id="DOA_{do[0]}_di" bpmnElement="DOA_{do[0]}">' + "".join(f'<di:waypoint x="{a}" y="{c}" />' for a, c in pts) + '</bpmndi:BPMNEdge>')
dsx, dsy = E["T_store"]["cx"] - 150, lane_top["L7"][0] + 85
w(f'      <bpmndi:BPMNShape id="{DS[0]}_di" bpmnElement="{DS[0]}"><dc:Bounds x="{dsx}" y="{dsy}" width="50" height="50" /><bpmndi:BPMNLabel><dc:Bounds x="{dsx-80}" y="{dsy+15}" width="78" height="30" /></bpmndi:BPMNLabel></bpmndi:BPMNShape>')
for tid in DS[4]:
    t = E[tid]
    if tid == "T_store":
        pts = [(t["cx"] - 70, t["cy"]), (dsx + 50, t["cy"])]
    else:
        pts = [(t["cx"] + 30, t["cy"] - 40), (t["cx"] + 30, dsy + 25), (dsx, dsy + 25)]
    w(f'      <bpmndi:BPMNEdge id="DSA_{tid}_di" bpmnElement="DSA_{tid}">' + "".join(f'<di:waypoint x="{a}" y="{c}" />' for a, c in pts) + '</bpmndi:BPMNEdge>')
for fid, s, t, n, p in F:
    lab = ""
    if n:
        (x1, y1), (x2, y2) = p[0], p[1]
        lx, ly = ((x1 + 8, y1 + 22) if y2 > y1 else (x1 + 8, y1 - 40)) if x1 == x2 else (x1 + 6, y1 - 22)
        lab = f'<bpmndi:BPMNLabel><dc:Bounds x="{lx}" y="{ly}" width="60" height="16" /></bpmndi:BPMNLabel>'
    w(f'      <bpmndi:BPMNEdge id="{fid}_di" bpmnElement="{fid}">' + "".join(f'<di:waypoint x="{a}" y="{c}" />' for a, c in p) + lab + '</bpmndi:BPMNEdge>')
for mid, s, t, n in MSG:
    if s == "cust":
        e = E[t]; pts = [(e["cx"], CUST_Y + CUST_H), (e["cx"], e["cy"] - 18)]
    else:
        e = E[s]
        x = e["cx"] if mid != "Msg_3" else e["cx"] - 55
        pts = [(x, e["cy"] - 40), (x, CUST_Y + CUST_H)]
    lx = pts[0][0] + 6; ly = CUST_Y + CUST_H + 8
    w(f'      <bpmndi:BPMNEdge id="{mid}_di" bpmnElement="{mid}">' + "".join(f'<di:waypoint x="{a}" y="{c}" />' for a, c in pts) + f'<bpmndi:BPMNLabel><dc:Bounds x="{lx}" y="{ly}" width="110" height="30" /></bpmndi:BPMNLabel></bpmndi:BPMNEdge>')
w('    </bpmndi:BPMNPlane>')
w('  </bpmndi:BPMNDiagram>')
w('</bpmn:definitions>')
import sys
open(sys.argv[1], "w", encoding="utf-8").write("\n".join(out) + "\n")
print("elements", len(E), "flows", len(F))
