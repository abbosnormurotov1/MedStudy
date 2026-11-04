"""Checks hosting/quizzes/catalog.json against the rules the app's parser enforces (Quiz.kt),
plus duplicate question texts. Prints each bank per topic. Usage: python -I validate_catalog.py <catalog.json>
"""
import json, re, sys

errors = []
def need(cond, msg):
    if not cond:
        errors.append(msg)

def trilingual(obj, where):
    ok = isinstance(obj, dict) and all(isinstance(obj.get(k), str) and obj[k].strip() for k in ("uz", "ru", "en"))
    need(ok, f"{where}: needs non-empty uz, ru and en")

doc = json.load(open(sys.argv[1], encoding="utf-8"))
need(doc.get("schema") == 1, "schema must be 1")
quiz_ids = set()
for quiz in doc.get("quizzes", []):
    qid = quiz.get("id", "?")
    need(re.fullmatch(r"[a-z0-9][a-z0-9-]{0,63}", qid) is not None, f"bad quiz id {qid}")
    need(qid not in quiz_ids, f"duplicate quiz id {qid}")
    quiz_ids.add(qid)
    trilingual(quiz.get("title"), f"{qid} title")
    questions = quiz.get("questions", [])
    need(len(questions) > 0, f"{qid} has no questions")
    ids, texts = set(), set()
    for q in questions:
        where = f"{qid}/{q.get('id')}"
        need(q.get("id") not in ids, f"{where}: duplicate question id")
        ids.add(q.get("id"))
        trilingual(q.get("text"), f"{where} text")
        text_uz = (q.get("text") or {}).get("uz", "")
        need(text_uz not in texts, f"{where}: duplicate question text")
        texts.add(text_uz)
        if "explanation" in q:
            trilingual(q["explanation"], f"{where} explanation")
        kind = q.get("type")
        if kind == "truefalse":
            need(isinstance(q.get("answer"), bool), f"{where}: truefalse needs answer true/false")
        elif kind in ("single", "multiple"):
            options = q.get("options", [])
            need(2 <= len(options) <= 8, f"{where}: 2-8 options")
            for i, o in enumerate(options):
                trilingual(o, f"{where} option {i}")
            correct = q.get("correct", [])
            need(len(correct) > 0 and all(isinstance(c, int) and 0 <= c < len(options) for c in correct), f"{where}: correct out of range")
            if kind == "single":
                need(len(correct) == 1, f"{where}: single needs exactly one answer")
        else:
            need(False, f"{where}: unknown type {kind}")
    per = quiz.get("perAttempt", len(questions))
    need(isinstance(per, int) and 1 <= per <= len(questions), f"{qid}: perAttempt out of range")
    print(f"{qid:32} topic={quiz.get('topic', '')!r:28} questions={len(questions):4} perAttempt={per}")

if errors:
    print("\nERRORS:")
    print("\n".join("  " + e for e in errors))
    sys.exit(1)
print("OK")
