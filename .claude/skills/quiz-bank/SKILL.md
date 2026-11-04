---
name: quiz-bank
description: Build or extend a trilingual (UZ/RU/EN) quiz question bank for MedStudy from a lesson PDF, validate it, attach it to its topic and upload it to R2. Use this whenever Mr. Abbos asks for tests or quiz questions from a PDF ("fayllar bo'yicha quiz yarat", "test tuz", "savollarni ko'paytir", "nechta test chiqsa hammasini tuz"), when a new lesson PDF was just added, or when quiz questions must be fixed, moved to another section or regenerated.
---

# Quiz bank from a PDF

A quiz in MedStudy is a **bank**: many questions, of which each attempt shows `perAttempt` (30). The app picks unseen questions first, then earlier mistakes, so a big bank lets a student work through the whole PDF and then revise. Mr. Abbos's rules, learned the hard way:

- **One bank per PDF.** Never merge two lessons' quizzes into one.
- **As many questions as the PDF supports** — roughly 100+ for a 15-page lesson. Cover every chapter and table, not just the review questions at the end.
- The quiz sits in the PDF's topic **after** the PDF (read first, then test); the topic is matched by its Uzbek title.
- Every visible text (question, each option, explanation, title) exists in **UZ, RU and EN**; the app rejects the whole catalog otherwise.

Reply to him in Uzbek, and say that the questions were written from the PDF and should be checked by him or a teacher before students use them.

## 1. Read the PDF in all three languages

```bash
bash .claude/skills/quiz-bank/scripts/extract_pdf_text.sh <out-dir> <uz.pdf> <ru.pdf> <en.pdf>
```

Read the full texts. Use the PDF's own terminology in each language (e.g. the Uzbek edition's "sagittal sath", the Russian "сагиттальная плоскость"), so a student meets the same words in the lesson and the quiz.

## 2. Write the questions

Write them as Python data with the helpers in `scripts/bank_common.py` (`t()`, `single()`, `multiple()`, `truefalse()`), then merge into `hosting/quizzes/catalog.json` with `scripts/merge_bank.py` — it replaces or appends the quiz by id and keeps every other quiz untouched.

Quiz object: `id` (lowercase-dashes), `subject` ("Anatomiya"), `topic` (the topic's Uzbek title, e.g. "Anatomiyaga kirish", "Umumiy tushunchalar"), `title` `{uz, ru, en}` like "Osteologiya — test", `perAttempt: 30`, `questions`.

Question guidance:
- Mix `single` (most), `multiple` (when the PDF lists several items), `truefalse` (for common misconceptions the PDF corrects, e.g. "medialis = internus").
- 4 plausible options taken from the same chapter, so a wrong answer still teaches. Don't worry about where the correct option sits: the app shuffles options.
- Every question gets a short explanation that teaches the fact, plus `source`: `"PDF n/N"` when all three editions have the same pages, otherwise the section `"PDF §4.1"`.
- Question ids continue the existing sequence (`q01`…); never reuse an id for a different question, since students' progress is stored by id.

## 3. Validate, test, upload

```bash
python -I .claude/skills/quiz-bank/scripts/validate_catalog.py hosting/quizzes/catalog.json
```

The validator mirrors the app's parser (trilingual texts, option ranges, single-choice has one answer, unique ids and question texts, `perAttempt` in range) and prints each bank's size per topic. Then run `QuizTest` and `GuestFlowTest` (`./gradlew :app:testDebugUnitTest --tests 'com.medstudy.app.QuizTest' --tests 'com.medstudy.app.GuestFlowTest'`); `QuizTest` asserts the hosted bank sizes, so update its expectations if you add a bank.

Upload only after the tests pass (an invalid catalog on R2 is rejected by phones, which keep their old copy):

```bash
npx --yes wrangler r2 object put medstudy-lessons/quizzes/catalog.json --file hosting/quizzes/catalog.json --content-type "application/json; charset=utf-8" --remote
curl -s -H "Cache-Control: no-cache" https://pub-8a1e868751c145b6b3d72fcf0f2ea1cb.r2.dev/quizzes/catalog.json | sha256sum; sha256sum hosting/quizzes/catalog.json
```

The two hashes must match. Then ship the app change, if any, with `/release`.
