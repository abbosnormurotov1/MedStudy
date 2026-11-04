"""Prints Kotlin LessonFileSpec lines and SHA256SUMS lines for a lesson's UZ/RU/EN PDFs,
and checks each file against its public copy on R2.

Usage: python -I file_specs.py <slug> <uz.pdf> <ru.pdf> <en.pdf>
"""
import hashlib, sys, urllib.request

BASE = "https://pub-8a1e868751c145b6b3d72fcf0f2ea1cb.r2.dev"
slug, files = sys.argv[1], dict(zip(("uz", "ru", "en"), sys.argv[2:5]))
if len(files) != 3:
    sys.exit(__doc__)

specs, sums, problems = [], [], []
for lang, path in files.items():
    data = open(path, "rb").read()
    digest = hashlib.sha256(data).hexdigest()
    remote = f"lessons/{slug}_{lang}.pdf"
    specs.append(f'    LessonFileSpec("{remote}", {len(data)}L, "{digest}"),')
    sums.append(f"{digest}  {remote}")
    try:
        req = urllib.request.Request(f"{BASE}/{remote}", headers={"Cache-Control": "no-cache", "User-Agent": "medstudy-skill"})
        online = hashlib.sha256(urllib.request.urlopen(req, timeout=60).read()).hexdigest()
        status = "OK" if online == digest else "MISMATCH"
    except Exception as e:  # 404 or network
        status = f"MISSING ({e})"
    if status != "OK":
        problems.append(remote)
    print(f"{lang}: {len(data)} bytes  R2 {status}")

print("\n// BundledLessons.kt - lessonFileSpecs")
print("\n".join(specs))
print("\n# hosting/SHA256SUMS")
print("\n".join(sums))
if problems:
    sys.exit("ERROR: R2 copy missing or different for " + ", ".join(problems))
