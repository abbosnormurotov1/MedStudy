"""Merges one quiz (a Python module exposing QUIZ, built with bank_common.quiz) into the catalog.

Replaces the quiz with the same id or appends it; every other quiz stays untouched, so banks are
never merged together. Usage: python -I merge_bank.py hosting/quizzes/catalog.json my_quiz.py
"""
import importlib.util, json, os, sys

catalog_path, module_path = sys.argv[1], sys.argv[2]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location("bank", module_path)
bank = importlib.util.module_from_spec(spec)
spec.loader.exec_module(bank)
quiz = bank.QUIZ

catalog = json.load(open(catalog_path, encoding="utf-8")) if os.path.exists(catalog_path) else {"schema": 1, "quizzes": []}
before = [q["id"] for q in catalog["quizzes"]]
catalog["quizzes"] = [q for q in catalog["quizzes"] if q["id"] != quiz["id"]] + [quiz]
with open(catalog_path, "w", encoding="utf-8", newline="\n") as f:
    json.dump(catalog, f, ensure_ascii=False, indent=2)
    f.write("\n")
action = "replaced" if quiz["id"] in before else "added"
print(f"{action} {quiz['id']}: {len(quiz['questions'])} questions; catalog now has", [q["id"] for q in catalog["quizzes"]])
