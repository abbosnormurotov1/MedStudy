"""Helpers for writing trilingual MedStudy quiz questions.

Example:
    from bank_common import t, single, truefalse
    Q = [
      single("q01", "PDF 2/16", t("Savol?", "Вопрос?", "Question?"),
             [t("A", "А", "A"), t("B", "Б", "B"), t("C", "В", "C"), t("D", "Г", "D")], 0,
             t("Izoh", "Пояснение", "Explanation")),
      truefalse("q02", "PDF §3.1", t("Tasdiq", "Утверждение", "Statement"), False, t("Izoh", "Пояснение", "Explanation")),
    ]
"""

def t(uz, ru, en):
    return {"uz": uz, "ru": ru, "en": en}

def single(qid, source, text, options, correct, explanation):
    return {"id": qid, "type": "single", "text": text, "options": options, "correct": [correct], "explanation": explanation, "source": source}

def multiple(qid, source, text, options, correct, explanation):
    return {"id": qid, "type": "multiple", "text": text, "options": options, "correct": list(correct), "explanation": explanation, "source": source}

def truefalse(qid, source, text, answer, explanation):
    return {"id": qid, "type": "truefalse", "text": text, "answer": bool(answer), "explanation": explanation, "source": source}

def quiz(qid, topic, title, questions, per_attempt=30, subject="Anatomiya"):
    return {"id": qid, "subject": subject, "topic": topic, "title": title, "perAttempt": min(per_attempt, len(questions)), "questions": questions}
