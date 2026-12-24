"""Version and changelog of Bloom, used by the release workflow (.github/workflows/release.yml).

  python3 tools/version.py prepare          pick the next version and write it into the project
                                            (add --dry-run to only see the version and the release notes)
  python3 tools/version.py notes X.Y.Z      the changelog section of a version, as release notes
  python3 tools/version.py adopt X.Y.Z      take over a version released from the tag vX.Y.Z on a branch that has
                                            moved on: its new "Unreleased" entries stay unreleased

The next version is versionName in app/build.gradle.kts if that is newer than the last release, otherwise the
last release with its final number raised by one. The "Unreleased" section of CHANGELOG.md becomes the section of
the new version. If it is empty, the commit subjects since the last release are used.
"""
import datetime
import os
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
GRADLE = ROOT / "app" / "build.gradle.kts"
CHANGELOG = ROOT / "CHANGELOG.md"
NAME = re.compile(r'^( *versionName = )"([^"]*)"', re.M)
CODE = re.compile(r"^( *versionCode = )(\d+)", re.M)


def fail(msg):
    # GitHub Actions shows lines that start with ::error:: on the run's page.
    sys.exit(f"::error::{msg}" if "GITHUB_ACTIONS" in os.environ else msg)


def git(*args):
    return subprocess.run(["git", "-C", str(ROOT), *args], capture_output=True, text=True, check=True).stdout


def number(version):
    if not re.fullmatch(r"\d+\.\d+\.\d+", version):
        fail(f'"{version}" is not a version like 1.2.3.')
    return tuple(int(p) for p in version.split("."))


def read_version(text):
    return NAME.search(text).group(2), int(CODE.search(text).group(2))


def last_release():
    """(version, versionCode) of the newest tag vX.Y.Z, or None before the first release."""
    tags = [t[1:] for t in git("tag", "--list", "v*").split() if re.fullmatch(r"v\d+\.\d+\.\d+", t)]
    if not tags:
        return None
    newest = max(tags, key=number)
    return newest, read_version(git("show", f"v{newest}:app/build.gradle.kts"))[1]


def section(text, title):
    """Body of the changelog section "## <title>" (a date may follow the title), or None."""
    m = re.search(rf"^## {re.escape(title)}(?: [^\n]*)?\n(.*?)(?=^## |\Z)", text, re.M | re.S)
    return m and m.group(1).strip()


def notes(version):
    body = section(CHANGELOG.read_text(encoding="utf-8"), version)
    if not body:
        fail(f'CHANGELOG.md has no entries under "## {version}".')
    print(body)


def next_version(name, code, last):
    """(version, versionCode) of the next release. Phones only install updates with a higher versionCode."""
    if not last or number(name) > number(last[0]):
        version = name
    else:
        major, minor, patch = number(last[0])
        version = f"{major}.{minor}.{patch + 1}"
    return version, max(code, last[1] + 1) if last else code


def prepare(dry):
    gradle, log = GRADLE.read_text(encoding="utf-8"), CHANGELOG.read_text(encoding="utf-8")
    last = last_release()
    if last and subprocess.run(["git", "-C", str(ROOT), "merge-base", "--is-ancestor", f"v{last[0]}", "HEAD"]).returncode:
        fail(f"This commit does not contain the last release v{last[0]}. Merge that tag first.")
    version, code = next_version(*read_version(gradle), last)
    number(version)
    body, done = section(log, "Unreleased"), section(log, version)
    if body is None:
        fail('CHANGELOG.md has no section "## Unreleased".')
    if done and body:
        fail(f'CHANGELOG.md has entries under "## Unreleased" and "## {version}", which is not released yet. Merge the two.')
    if not body and not done:
        # Nothing written down: fall back to the commit subjects.
        body = git("log", "--no-merges", "--pretty=- %s", f"v{last[0]}..HEAD" if last else "HEAD").strip()
        if not body:
            fail(f"Nothing has changed since the last release {last[0]}.")
    if dry:
        print(f"Bloom {version} (versionCode {code})\n\n{done or body}")
        return
    if not done:
        head, rest = re.split(r"^## Unreleased.*\n", log, maxsplit=1, flags=re.M)
        older = re.search(r"^## ", rest, re.M)
        older = "\n" + rest[older.start():] if older else ""
        today = datetime.date.today().isoformat()
        CHANGELOG.write_text(f"{head}## Unreleased\n\n## {version} ({today})\n\n{body}\n{older}", encoding="utf-8")
    GRADLE.write_text(NAME.sub(rf'\g<1>"{version}"', CODE.sub(rf"\g<1>{code}", gradle)), encoding="utf-8")
    print(f"version={version}\ncode={code}")


def adopt(version):
    theirs, gradle = git("show", f"v{version}:CHANGELOG.md"), GRADLE.read_text(encoding="utf-8")
    log = CHANGELOG.read_text(encoding="utf-8")
    if section(log, version) is None:
        released = section(theirs, version)
        title = re.search(rf"^## {re.escape(version)}(?: .*)?$", theirs, re.M).group(0)
        gone = {line for line in released.splitlines() if line.strip()}
        left = "\n".join(line for line in (section(log, "Unreleased") or "").splitlines() if line not in gone)
        left = re.sub(r"\n{3,}", "\n\n", left).strip()
        head, rest = re.split(r"^## Unreleased.*\n", log, maxsplit=1, flags=re.M)
        older = re.search(r"^## ", rest, re.M)
        older = "\n" + rest[older.start():] if older else ""
        left = f"{left}\n\n" if left else ""
        CHANGELOG.write_text(f"{head}## Unreleased\n\n{left}{title}\n\n{released}\n{older}", encoding="utf-8")
    name, code = read_version(gradle)
    new_code = read_version(git("show", f"v{version}:app/build.gradle.kts"))[1]
    name = version if number(name) < number(version) else name
    GRADLE.write_text(NAME.sub(rf'\g<1>"{name}"', CODE.sub(rf"\g<1>{max(code, new_code)}", gradle)), encoding="utf-8")


def main(args):
    if args in (["prepare"], ["prepare", "--dry-run"]):
        prepare(dry=len(args) == 2)
    elif len(args) == 2 and args[0] == "notes":
        notes(args[1])
    elif len(args) == 2 and args[0] == "adopt":
        adopt(args[1])
    else:
        sys.exit(__doc__)


main(sys.argv[1:])
