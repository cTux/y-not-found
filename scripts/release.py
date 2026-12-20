"""Build changed targets and publish the verified mod to CurseForge and GitHub."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
STATE = ROOT / ".release-state.json"
PROPERTIES = ROOT / "gradle.properties"
REPO = "cTux/y-not-found"


def output(*args, **kwargs):
    return subprocess.check_output(args, text=True, **kwargs).strip()


def git(*args):
    return output("git", *args)


def save(path, data):
    temp = path.with_suffix(".tmp")
    temp.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    temp.replace(path)


def upload(entry, jar, notes):
    token = os.environ["CURSEFORGE_TOKEN"]
    metadata = {
        "changelog": notes, "changelogType": "markdown",
        "displayName": jar.stem,
        "gameVersionNames": [entry["minecraftVersion"], entry["loaderName"], "Client", "Server"],
        "releaseType": entry["releaseType"], "isMarkedForManualRelease": False,
    }
    path = ROOT / "build/curse-metadata.json"
    save(path, metadata)
    result = output("curl", "-fsS", "-H", "@-",
                    "-F", f"metadata=<{path};type=application/json",
                    "-F", f"file=@{jar};type=application/java-archive",
                    f"https://minecraft.curseforge.com/api/projects/{entry['curseProjectId']}/upload-file",
                    input=f"X-Api-Token: {token}\n")
    return int(json.loads(result)["id"])


def main():
    os.chdir(ROOT)
    parser = argparse.ArgumentParser()
    parser.add_argument("--deploy", action="store_true")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    [entry] = json.loads(Path("scripts/release-matrix.json").read_text())
    key = entry["id"]
    props = PROPERTIES.read_text()
    version = re.search(r"(?m)^modVersion=(\d+\.\d+\.\d+)$", props)[1]
    major, minor, patch = map(int, version.split("."))
    following = f"{major}.{minor}.{patch + 1}"
    state = json.loads(STATE.read_text()) if STATE.exists() else {}
    previous = state.get(key)
    inputs = ["src/main", "src/api", "gradle", "build.gradle", "settings.gradle",
              "scripts/pack-mods.json", "scripts/release-matrix.json"]
    content = git("ls-files", "--stage", "--", *inputs) + props.replace("modVersion=" + version, "")
    fingerprint = hashlib.sha256(content.encode()).hexdigest()
    dirty = git("status", "--porcelain")
    if previous and previous["fingerprint"] == fingerprint and not dirty:
        print(f"skip {key}: unchanged at {previous['version']}")
        return
    if previous and (major, minor, patch) <= tuple(map(int, previous["version"].split("."))):
        sys.exit("Increase modVersion before releasing changes.")
    jar = Path("dist") / f"{entry['modName']}-{entry['minecraftVersion']}-{entry['loaderName']}-{version}.jar"
    tag = f"release-{version}"
    commit = git("rev-parse", "HEAD")
    print(f"build {key}: {jar}", flush=True)
    if args.deploy:
        notes = Path(f"releases/{version}.md").read_text(encoding="utf-8").strip()
        if not re.match(r"### (ADDED|FIXED|IMPROVED|DELETED|CHANGED)\n", notes) or "\n- " not in notes:
            sys.exit("Expected categorized release notes with bullet points.")
        body = "## All versions\n\n" + notes
        print(f"CurseForge {entry['curseProjectId']} and GitHub {REPO} {tag} ({entry['releaseType']})")
        print(body, f"\n\nNext development version {following}", flush=True)
    if args.dry_run:
        return
    if args.deploy:
        if dirty or not os.getenv("CURSEFORGE_TOKEN"):
            sys.exit("Commit all changes and set CURSEFORGE_TOKEN before deploying.")
        if output("gh", "repo", "view", "--json", "nameWithOwner", "-q", ".nameWithOwner") != REPO:
            sys.exit("Unexpected GitHub repository.")
        if git("ls-remote", "origin", "refs/heads/main").split()[0] != commit:
            sys.exit("Deploy from the published main commit.")
        if git("ls-remote", "origin", "refs/tags/" + tag):
            sys.exit("Tag already exists. Check the published release before continuing.")
    if not Path("local.properties").exists() and not Path("mods").exists():
        subprocess.run([sys.executable, "scripts/fetch-pack.py"], check=True)
        options = ["-PpackMods=build/pack-mods"]
    else:
        options = []
    subprocess.run([str(ROOT / "gradlew.bat") if os.name == "nt" else "./gradlew", "distMod", *options], check=True)
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    if not args.deploy:
        return
    if git("status", "--porcelain") or git("rev-parse", "HEAD") != commit:
        sys.exit("Release inputs changed during the build.")
    receipt = Path(f".curse-{version}.json")
    if receipt.exists():
        record = json.loads(receipt.read_text())
        if record["sha256"] != digest or record["commit"] != commit:
            sys.exit("Previous CurseForge upload differs. Check the pending receipt.")
    else:
        record = {"commit": commit, "sha256": digest, "curseFileId": upload(entry, jar, notes)}
        save(receipt, record)
    print("CurseForge file", record["curseFileId"], flush=True)
    subprocess.run(["gh", "release", "create", tag, str(jar), "--repo", REPO,
                    "--target", commit, "--title", version, "--notes-file", "-",
                    *([] if entry["releaseType"] == "release" else ["--prerelease"])],
                   input=body.encode("utf-8"), check=True)
    state[key] = dict(record, version=version, fingerprint=fingerprint, jar=jar.as_posix())
    save(STATE, state)
    PROPERTIES.write_text(props.replace("modVersion=" + version, "modVersion=" + following))
    git("add", ".release-state.json", "gradle.properties")
    git("commit", "-m", f"chore(release): {key} {version}")
    git("push", "origin", "HEAD:main")
    receipt.unlink()


if __name__ == "__main__":
    main()
