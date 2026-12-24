"""Version and changelog of Bloom. Used by tools/release.sh and the release workflow.

  python3 tools/version.py check            is this commit ready to be released? prints version and code
  python3 tools/version.py notes X.Y.Z      the changelog section of a version, as release notes
  python3 tools/version.py bump X.Y.Z       set the version and turn "Unreleased" into its section
                                            (add --dry-run to only print the result)

The version lives in app/build.gradle.kts (versionName, versionCode), the notes in CHANGELOG.md.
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


def check():
    version, code = read_version(GRADLE.read_text(encoding="utf-8"))
    last = last_release()
    if last and number(version) <= number(last[0]):
        fail(f"Version {version} is not newer than the last release {last[0]}. Run tools/release.sh X.Y.Z to prepare a new one.")
    if last and code <= last[1]:
        fail(f"versionCode {code} must be higher than {last[1]}, or phones will not install the update.")
    if not section(CHANGELOG.read_text(encoding="utf-8"), version):
        fail(f'CHANGELOG.md has no entries under "## {version}".')
    print(f"version={version}\ncode={code}")


def notes(version):
    body = section(CHANGELOG.read_text(encoding="utf-8"), version)
    if not body:
        fail(f'CHANGELOG.md has no entries under "## {version}".')
    print(body)


def bump(version, dry):
    gradle, log = GRADLE.read_text(encoding="utf-8"), CHANGELOG.read_text(encoding="utf-8")
    _, code = read_version(gradle)
    last = last_release()
    if last and number(version) <= number(last[0]):
        fail(f"{version} is not newer than the last release {last[0]}.")
    if last:
        code = max(code, last[1] + 1)
    if section(log, version) is not None:
        fail(f"CHANGELOG.md already has a section {version}.")
    body = section(log, "Unreleased")
    if body is None:
        fail('CHANGELOG.md has no section "## Unreleased".')
    if not body:
        # Nothing written down: fall back to the commit subjects.
        span = [f"v{last[0]}..HEAD"] if last else ["HEAD"]
        body = git("log", "--no-merges", "--pretty=- %s", *span).strip()
    if not body:
        fail("Nothing has changed since the last release.")
    print(f"Bloom {version} (versionCode {code})\n\n{body}")
    if dry:
        return
    head, rest = re.split(r"^## Unreleased.*\n", log, maxsplit=1, flags=re.M)
    older = re.search(r"^## ", rest, re.M)
    older = rest[older.start():] if older else ""
    today = datetime.date.today().isoformat()
    log = f"{head}## Unreleased\n\n## {version} ({today})\n\n{body}\n" + (f"\n{older}" if older else "")
    gradle = NAME.sub(rf'\g<1>"{version}"', CODE.sub(rf"\g<1>{code}", gradle))
    CHANGELOG.write_text(log, encoding="utf-8")
    GRADLE.write_text(gradle, encoding="utf-8")


def main(args):
    dry = "--dry-run" in args
    args = [a for a in args if a != "--dry-run"]
    if args == ["check"]:
        check()
    elif len(args) == 2 and args[0] in ("notes", "bump"):
        number(args[1])
        notes(args[1]) if args[0] == "notes" else bump(args[1], dry)
    else:
        sys.exit(__doc__)


main(sys.argv[1:])
