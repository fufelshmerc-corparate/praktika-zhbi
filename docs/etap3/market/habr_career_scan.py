"""Срез вакансий Хабр Карьеры: число, навыки, зарплаты (только открытые данные)."""
import json, re, statistics, time, urllib.parse, urllib.request, collections, datetime

QUERIES = {
    "Java-разработчик": ("java", r"java"),
    "Python-разработчик": ("python", r"python"),
    "Go-разработчик": ("golang", r"\bgo\b|golang"),
    "Системный аналитик": ("системный аналитик", r"системн\w* аналитик"),
    "Бизнес-аналитик": ("бизнес-аналитик", r"бизнес.?аналитик"),
    "MES / промышленные системы": ("MES", r"\bmes\b"),
}
UA = "Mozilla/5.0 (X11; Linux x86_64) Chrome/130"


def page(q, n):
    url = "https://career.habr.com/vacancies?" + urllib.parse.urlencode(
        {"q": q, "type": "all", "page": n})
    html = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA}),
                                  timeout=30).read().decode("utf-8")
    m = re.search(r'"vacancies":\{"list":(\[.*?\]),"meta":(\{[^}]*\})', html, re.S)
    return json.loads(m.group(1)), json.loads(m.group(2))


report = {"snapshot": datetime.datetime.now().strftime("%Y-%m-%d %H:%M МСК"), "data": {}}
for title, (q, rx) in QUERIES.items():
    vacs, meta = page(q, 1)
    for n in range(2, min(meta["totalPages"], 4) + 1):
        vacs += page(q, n)[0]
        time.sleep(1)
    rel = [v for v in vacs if re.search(rx, v["title"], re.I)]
    skills = collections.Counter(s["title"] for v in rel for s in v.get("skills", []))
    mids = []
    for v in rel:
        s = v.get("salary") or {}
        if s.get("currency") == "rur" and (s.get("from") or s.get("to")):
            lo, hi = s.get("from") or s.get("to"), s.get("to") or s.get("from")
            mids.append((lo + hi) / 2)
    report["data"][title] = {
        "query": q, "total_found": meta["totalResults"], "scanned": len(vacs),
        "title_matched": len(rel), "with_salary": len(mids),
        "salary_mid_median": statistics.median(mids) if mids else None,
        "top_skills": skills.most_common(12),
    }
    time.sleep(1)
json.dump(report, open("habr_career_snapshot.json", "w"), ensure_ascii=False, indent=1)
print(report["snapshot"])
for t, d in report["data"].items():
    print(t, d["total_found"], d["scanned"], d["title_matched"], d["with_salary"],
          d["salary_mid_median"], d["top_skills"][:10])
