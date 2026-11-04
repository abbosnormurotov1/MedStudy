"""Builds MedStudy-<version>-source.zip next to the repo and verifies it.

The repo's own .git holds an unreachable 78 MB video blob that must not be pruned (irreversible),
so the ZIP gets the .git of a fresh `git clone --no-local` instead: only reachable objects, with
`main` and the current release branch tracking GitHub. The real index is reused so an unpacked
ZIP shows a clean `git status`. Usage: python -I make_source_zip.py 1.6.0
"""
import os, shutil, subprocess, sys, tempfile, zipfile

version = sys.argv[1]
repo = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "..", ".."))
parent = os.path.dirname(repo)
out = os.path.join(parent, f"MedStudy-{version}-source.zip")
origin = "https://github.com/abbosnormurotov1/MedStudy.git"
skip = {"build", ".gradle", ".wrangler", ".kotlin", "caches", ".git"}

def git(cwd, *args):
    return subprocess.run(["git", *args], cwd=cwd, check=True, capture_output=True, text=True).stdout.strip()

branch = git(repo, "branch", "--show-current")
work = tempfile.mkdtemp(prefix="medstudy-zip-")
clone = os.path.join(work, "clone")
git(work, "clone", "-q", "--no-local", repo, clone)
git(clone, "remote", "set-url", "origin", origin)
git(clone, "fetch", "-q", "--prune", "origin")
subprocess.run(["git", "remote", "set-head", "origin", "-d"], cwd=clone, capture_output=True)
if branch != "main":
    git(clone, "branch", "-q", "-f", "main", "origin/main")
git(clone, "branch", "-q", "-u", "origin/main", "main")
for b in git(clone, "for-each-ref", "--format=%(refname:short)", "refs/heads/").splitlines():
    if b not in ("main", branch):
        git(clone, "branch", "-D", "-q", b)
if branch != "main":
    subprocess.run(["git", "branch", "-q", "-u", f"origin/{branch}", branch], cwd=clone, capture_output=True)
shutil.copy(os.path.join(repo, ".git", "index"), os.path.join(clone, ".git", "index"))

if os.path.exists(out):
    os.remove(out)
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for d, dirs, files in os.walk(repo):
        dirs[:] = [x for x in dirs if x not in skip]
        for f in files:
            if f != "local.properties":
                p = os.path.join(d, f)
                z.write(p, "MedStudy/" + os.path.relpath(p, repo).replace(os.sep, "/"))
    gitdir = os.path.join(clone, ".git")
    for d, dirs, files in os.walk(gitdir):
        for f in files:
            p = os.path.join(d, f)
            z.write(p, "MedStudy/.git/" + os.path.relpath(p, gitdir).replace(os.sep, "/"))

check = os.path.join(work, "unzipped")
with zipfile.ZipFile(out) as z:
    z.extractall(check)
unpacked = os.path.join(check, "MedStudy")
dirty = git(unpacked, "status", "--short")
git(unpacked, "fsck", "--no-progress")
print(f"{out}  {os.path.getsize(out) / 1e6:.1f} MB")
print("branches:", git(unpacked, "branch", "--format=%(refname:short)").replace("\n", ", "))
print("last commit:", git(unpacked, "log", "--oneline", "-1"))
print("unpacked git status:", "clean" if not dirty else f"DIRTY ({len(dirty.splitlines())} files)")
shutil.rmtree(work, ignore_errors=True)
if dirty:
    sys.exit("ERROR: unpacked ZIP is not clean — commit everything before building the ZIP")
