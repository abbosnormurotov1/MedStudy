---
name: add-lesson
description: Add a new PDF lesson to MedStudy from the user's UZ/RU/EN PDFs — upload them to Cloudflare R2, register one language-switching lesson in BundledLessons.kt under the right Anatomy section, update tests and hosting docs. Use this whenever Mr. Abbos attaches lesson PDFs (often named like MedStudy_<Topic>_UZ.pdf / _RU / _EN) or says to put files into a section ("... bo'limiga joylashtir", "pdf qo'sh"), and also when removing or moving a lesson. Includes the R2 upload procedure used by every MedStudy skill.
---

# Add a PDF lesson

Mr. Abbos gives three PDFs of the same material (UZ, RU, EN) and names the section. The app shows **one** lesson whose file follows the interface language (Settings), opens straight into the fullscreen reader, and is followed in the topic by its quiz and flashcards. Content never goes into the APK: the files live on R2 and the app streams or downloads them.

Reply in Uzbek. If the section the user names is ambiguous (two topics with the same name, or the content clearly belongs elsewhere), pick the literal match, then say which one you used and offer to move it.

## 1. Read the PDFs

```bash
bash .claude/skills/quiz-bank/scripts/extract_pdf_text.sh <out-dir> <pdf>...
```

Read all three texts: you need the page counts per language (they can differ — the RU edition is often one page longer), the chapter list for the lesson description, and later the content for the quiz and flashcards.

## 2. Upload to R2

Name the files `lessons/<slug>_uz.pdf`, `_ru.pdf`, `_en.pdf` (slug: short English, lowercase, e.g. `osteology`).

```bash
cd /c/Users/abbos/Downloads   # or wherever the PDFs are
npx --yes wrangler r2 object put "medstudy-lessons/lessons/<slug>_uz.pdf" --file "<UZ file>" --content-type application/pdf --remote
# … same for ru and en
python -I /d/Games/GAMES/MedStudy-1.3.0-source/MedStudy/.claude/skills/add-lesson/scripts/file_specs.py <slug> "<UZ file>" "<RU file>" "<EN file>"
```

`file_specs.py` prints the `LessonFileSpec` lines for Kotlin, the `hosting/SHA256SUMS` lines, and checks that the public R2 copy has the same SHA-256 as the local file. Do not continue if any language shows `MISMATCH` or `MISSING`.

R2 notes (shared by all skills): bucket `medstudy-lessons`, public base `https://pub-8a1e868751c145b6b3d72fcf0f2ea1cb.r2.dev`. Wrangler is logged in; if a command says "not authenticated", run `NODE_OPTIONS=--dns-result-order=ipv4first npx --yes wrangler login` in the background and ask Mr. Abbos to click **Authorize** in Chrome (IPv6 loopback is broken on this PC, so plain `wrangler login` hangs). Deleting from R2 is irreversible: only do it when he asks, and make sure a copy exists first (old lesson files live only in `D:\Games\GAMES\MedStudy-1.3.0-source.zip`).

## 3. Register the lesson

In `app/src/main/java/com/medstudy/app/BundledLessons.kt`:

- Add a `BundledLesson("PDF", "lessons/<slug>.pdf", title, description, files = mapOf("UZ" to …, "RU" to …, "EN" to …), section = LessonSection.X)`. The asset path is logical — `lessonPath()` picks the file for the language. Title like `"<Topic> — PDF"` in all three languages; the description names the page count per language and the chapters.
- Add the three `LessonFileSpec` lines from the script.
- Section: `LessonSection.ANATOMY_INTRO` ("Anatomiyaga kirish") or `SPINE_GENERAL` (Osteologiya → Umurtqa pog‘onasi → "Umumiy tushunchalar"). For a new place, add an enum value and its topic id in `data/DatabaseInitializer.kt` (new topics go through `TopicEntity`; `sortOrder` decides the order, e.g. -1 keeps a topic first). Moving a lesson is just changing its section — the initializer moves the row and keeps its id, bookmarks and progress.
- Removing a lesson: delete its entry, add its paths to `retiredLessonPaths` (rows are deleted on upgrade and `LessonDownloads.pruneRetired` frees the offline copies).

## 4. Tests and docs

Counts of bundled materials are asserted in several tests; update them to the new totals and keep them meaningful rather than loosening them:
`DatabaseInitializationTest` (resource counts), `OsteologyStructureTest` (bundled lessons and their topics), `MediaMigrationTest` (file rows and topic), `BundledMediaTest` (`lessonPath` per language for the new lesson).

Append the SHA lines to `hosting/SHA256SUMS` and the sizes to the table in `hosting/README_UZ.md`.

## 5. Next

The user expects the order **PDF → test → flashcards** inside a topic. Offer the quiz bank (`/quiz-bank`) and a flashcard deck for the new PDF, then ship with `/release`.
