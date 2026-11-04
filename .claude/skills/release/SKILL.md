---
name: release
description: Ship a new MedStudy version end to end — bump version, write release notes, build + test + lint, verify the APK signer, upload changed R2 catalogs, branch/commit/push, build the clean source ZIP, send APK + ZIP to the user and open the PR. Use this whenever a change in the MedStudy Android app is finished and the user wants it delivered, even if they only say "tayyor apk va zip fayllarni yubor", "apk tashlab ber", "yangi versiya", "push qil", "PR och", or just approve finished work.
---

# MedStudy release

The user (address him as **Mr. Abbos**, reply in **Uzbek**) installs the APK on his phone and merges the PR himself. Every release follows the same path; skipping a step has bitten us before, so do them in order.

Paths: repo `D:\Games\GAMES\MedStudy-1.3.0-source\MedStudy`, deliverables go one level up (`D:\Games\GAMES\MedStudy-1.3.0-source\`). Bash (Git Bash) is the shell; `JAVA_HOME=/c/Users/abbos/.jdks/temurin-21.0.13` (java is not on PATH).

## 1. Preflight

```bash
cd /d/Games/GAMES/MedStudy-1.3.0-source/MedStudy && git fetch -q origin && git status --short && git log --oneline -1 origin/main
```

- Every changed file must be one *you* changed. If something else changed (once Android Studio silently upgraded AGP/Gradle), stop and ask Mr. Abbos whether to keep it before committing.
- The previous release PR must be merged: start the release branch from an up-to-date `main` (`git checkout main && git merge --ff-only origin/main`, carrying your edits with `git stash` / `git stash pop` if needed).

## 2. Version and notes

- `app/build.gradle.kts`: `versionCode` +1. `versionName`: patch (1.5.0→1.5.1) for fixes and small UI changes, minor (1.5.1→1.6.0) for a new feature.
- `README_UZ.md`: replace the `# MedStudy x.y.z` header and add one Uzbek paragraph on what changed; update `versionNameX, versionCodeY` in the build line.
- `docs/VERSION_POLICY.md`: add a one-line note above `Joriy yangilanish:` and update that line.
- Write `RELEASE_x_y_z.md` in Uzbek: what changed and why, what was uploaded to R2, the test count, "Haqiqiy telefonda sinalmagan." unless it was, the signer, and the APK SHA256 (fill in after step 4).

## 3. Build, test, lint

Run in the background (about 7 minutes) and wait for the notification instead of polling:

```bash
bash .claude/skills/release/scripts/build_check.sh
```

It prints `BUILD SUCCESSFUL/FAILED`, the total tests/failures and the lint error count. Do not continue with failures. Tests also validate `hosting/**.json`, so only upload catalogs after this passes.

## 4. R2 and APK

- Upload any changed hosted catalog (`hosting/quizzes/catalog.json`, `hosting/flashcards/decks.json`) — see the `r2` notes in `.claude/skills/add-lesson/SKILL.md` for the exact command and the hash check.
- Verify and copy the APK:

```bash
bash .claude/skills/release/scripts/verify_apk.sh 1.6.0
```

The signer must be `d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b`; otherwise the phone refuses the update. Put the printed SHA256 into the release notes.

## 5. Git

```bash
git checkout -b release/<version>-<short-slug>
git add -A && git status --short
git -c user.name="Abbos" -c user.email="abbos.normurodov967@gmail.com" commit -F - <<'EOF'
MedStudy <version>: <Uzbek summary>

- <bullets>

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
EOF
git push -u origin release/<version>-<short-slug>
```

## 6. Source ZIP

```bash
python -I .claude/skills/release/scripts/make_source_zip.py <version>
```

The script clones the repo into a scratch folder so the ZIP carries only reachable git objects, keeps `main` and the release branch, reuses the real index (so an unpacked ZIP shows a clean `git status`), skips build outputs and `local.properties`, then unpacks the ZIP and checks `git status` and `git fsck`. Never run `git gc --prune` / reflog expiry on the real repo to shrink it: an orphan 78 MB video blob lives there and pruning is irreversible.

## 7. Deliver

1. `SendUserFile` with both files (`MedStudy-<version>.apk`, `MedStudy-<version>-source.zip`), `display: attach`.
2. Open the PR with the GitHub MCP `create_pull_request` (owner `abbosnormurotov1`, repo `MedStudy`, base `main`). It shows a form; Mr. Abbos clicks **Submit**, then merges on GitHub. Write the body in Uzbek: what changed, checks run, "Haqiqiy telefonda sinalmagan", and end with `🤖 Generated with [Claude Code](https://claude.com/claude-code)`.
3. Tell him in Uzbek what changed, what was verified and what was not, and that the PR form waits for Submit.
4. When he says it is merged, confirm it (`curl -s https://api.github.com/repos/abbosnormurotov1/MedStudy/pulls?state=all`), then `git checkout main && git merge --ff-only origin/main`.
