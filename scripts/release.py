"""Build changed targets and publish the verified mod to CurseForge and GitHub."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

from release_targets import REPO, downloads, filename, matrix

ROOT = Path(__file__).resolve().parents[1]
STATE = ROOT / ".release-state.json"
PROPERTIES = ROOT / "gradle.properties"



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
    parser.add_argument("--production-only", action="store_true",
                        help="Explicitly release only the original NeoForge target")
    args = parser.parse_args()
    entries = matrix()
    if args.production_only:
        entries = entries[:1]
    key = entries[0]["id"]
    props = PROPERTIES.read_text()
    version = re.search(r"(?m)^modVersion=(\d+\.\d+\.\d+)$", props)[1]
    major, minor, patch = map(int, version.split("."))
    following = f"{major}.{minor}.{patch + 1}"
    state = json.loads(STATE.read_text()) if STATE.exists() else {}
    previous = state.get(key)
    inputs = ["src/main", "src/api", "gradle", "build.gradle", "settings.gradle",
              "scripts/pack-mods.json", "scripts/release-matrix.json"]
    if not args.production_only:
        inputs.append("ports")
    content = git("ls-files", "--stage", "--", *inputs) + props.replace("modVersion=" + version, "")
    fingerprint = hashlib.sha256(content.encode()).hexdigest()
    dirty = git("status", "--porcelain")
    if previous and previous["fingerprint"] == fingerprint and not dirty:
        print(f"skip {key}: unchanged at {previous['version']}")
        return
    if previous and (major, minor, patch) <= tuple(map(int, previous["version"].split("."))):
        sys.exit("Increase modVersion before releasing changes.")
    jars = {e["id"]: Path("dist") / filename(e, version) for e in entries}
    tag = f"release-{version}"
    commit = git("rev-parse", "HEAD")
    for target, jar in jars.items():
        print(f"build {target}: {jar}", flush=True)
    if args.deploy:
        pending = [e["id"] for e in entries[1:] if e.get("verified") is not True]
        if pending:
            sys.exit("Gameplay verification pending: " + ", ".join(pending))
        notes = Path(f"releases/{version}.md").read_text(encoding="utf-8").strip()
        if not re.match(r"### (ADDED|FIXED|IMPROVED|DELETED|CHANGED)\n", notes) or "\n- " not in notes:
            sys.exit("Expected categorized release notes with bullet points.")
        print(notes, f"\nNext development version {following}", flush=True)
        if len(("**Y Not Found " + version + "**\nhttps://github.com/" + REPO +
                "/releases/tag/" + tag + "\n\n" + notes).encode("utf-16-le")) > 4000:
            sys.exit("Shorten release notes for Discord before publishing.")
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
    receipt = Path(f".curse-{version}.json")
    if not args.deploy or not receipt.exists():
        build_files(entries, jars)
    if not args.deploy:
        return
    if git("status", "--porcelain") or git("rev-parse", "HEAD") != commit:
        sys.exit("Release inputs changed during the build.")
    if git("ls-remote", "origin", "refs/heads/main").split()[0] != commit:
        sys.exit("Published main changed during the build.")
    records = publish_files(entries, jars, version, commit, fingerprint, receipt, notes)
    body = notes + "\n\n" + downloads(entries, version, records)
    subprocess.run(["gh", "release", "create", tag, *map(str, jars.values()), "--repo", REPO,
                    "--target", commit, "--title", version, "--notes-file", "-"],
                   input=body.encode("utf-8"), check=True)
    save(STATE, records)
    PROPERTIES.write_text(props.replace("modVersion=" + version, "modVersion=" + following))
    branch = "codex/release-" + version
    git("switch", "-c", branch)
    git("add", ".release-state.json", "gradle.properties")
    git("commit", "-m", f"chore(release): record {version}")
    git("push", "-u", "origin", branch)
    print(output("gh", "pr", "create", "--base", "main", "--head", branch,
                 "--title", f"Record {version}", "--body", "Record all file IDs and advance development."))
    receipt.unlink()


def build_files(entries, jars):
    if not Path("local.properties").exists() and not Path("mods").exists():
        subprocess.run([sys.executable, "scripts/fetch-pack.py"], check=True)
        options = ["-PpackMods=build/pack-mods"]
    else:
        options = []
    subprocess.run([str(ROOT / "gradlew.bat") if os.name == "nt" else "./gradlew", "distMod", *options], check=True)
    for entry in entries[1:]:
        target = entry["id"]
        modern = target.endswith("-fabric") or target == "1.7.10-forge"
        wrapper = ROOT / ("ports" if modern else ".") / ("gradlew.bat" if os.name == "nt" else "gradlew")
        env = os.environ.copy()
        java = "25" if modern else "21"
        env["JAVA_HOME"] = env.get("JAVA_HOME_" + java) or env.get("JAVA_HOME_" + java + "_X64") or env["JAVA_HOME"]
        command = [str(wrapper)] if os.name == "nt" else ["bash", str(wrapper)]
        subprocess.run([*command, "-p", "ports", "-Ptarget=" + target, "build", "--no-daemon"],
                       env=env, check=True)
        subprocess.run([sys.executable, "scripts/verify-port.py", target], check=True)
        jar = jars[target]
        shutil.copyfile(Path("ports") / target / "build/libs" / jar.name, jar)


def publish_files(entries, jars, version, commit, fingerprint, receipt, notes):
    planned = {}
    for key, jar in jars.items():
        digest = hashlib.sha256(jar.read_bytes()).hexdigest()
        planned[key] = dict(commit=commit, sha256=digest, version=version,
                            fingerprint=fingerprint, jar=jar.as_posix())
    records = json.loads(receipt.read_text()) if receipt.exists() else {
        key: dict(record, status="ready") for key, record in planned.items()
    }
    if set(records) != set(planned):
        raise ValueError("Target set differs from pending release")
    for key, record in records.items():
        if record == dict(planned[key], status="ready"):
            continue
        file_id = record.get("curseFileId")
        if type(file_id) is not int or file_id <= 0:
            raise ValueError(f"Check uncertain CurseForge delivery for {key} before retrying")
        if record != dict(planned[key], curseFileId=file_id):
            raise ValueError("Previous CurseForge upload differs. Check the pending receipt.")
    for entry in entries:
        key = entry["id"]
        if "curseFileId" not in records[key]:
            records[key] = planned[key]
            save(receipt, records)
            records[key]["curseFileId"] = upload(entry, jars[key], notes)
            save(receipt, records)
    return records


if __name__ == "__main__":
    main()
