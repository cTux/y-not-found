"""Check Discord receipts and prepare GitHub or CurseForge announcements."""
import json
import os
import subprocess
import time
from pathlib import Path
import re
import sys
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

CF = "https://www.curseforge.com/minecraft/mc-mods/y-not-found"


def curse_link(entry, version, filename):
    previous = json.loads(Path(".release-state.json").read_text()).get(entry["id"], {})
    if previous.get("version") == version and previous.get("curseFileId"):
        return f"{CF}/files/{int(previous['curseFileId'])}"
    # Publication can precede both the state commit and CurseForge indexing.
    try:
        with urlopen(f"https://api.cfwidget.com/minecraft/mc-mods/{entry['curseProjectId']}", timeout=10) as response:
            for item in json.load(response).get("files") or []:
                if item.get("name") == filename:
                    return f"{CF}/files/{int(item['id'])}"
    except (URLError, TimeoutError, ValueError, KeyError, TypeError):
        pass
    return CF + "/files/all"


def render(release):
    match = re.fullmatch(r"release-(\d+\.\d+\.\d+)", release["tag_name"])
    if not match or release["draft"] or not release["published_at"]:
        raise ValueError("Expected a published Y Not Found release")
    version = match[1]
    [entry] = json.loads(Path("scripts/release-matrix.json").read_text())
    expected = f"{entry['modName']}-{entry['minecraftVersion']}-{entry['loaderName']}-{version}.jar"
    jars = [asset for asset in release["assets"] if asset["name"].endswith(".jar")]
    if len(jars) != 1 or jars[0]["name"] != expected or jars[0]["state"] != "uploaded":
        raise ValueError(f"Expected only the uploaded {expected}")
    body = (release["body"] or "").strip()
    cf = curse_link(entry, version, expected)
    content = (f"**Y Not Found {version}**\n{release['html_url']}\n\n{body}\n\n"
               f"**JAR downloads**\n[{expected}]({jars[0]['browser_download_url']}) ([CF]({cf}))")
    return payload(content)


def payload(content):
    if len(content.encode("utf-16-le")) > 4000:
        raise ValueError("Discord announcement exceeds 2000 UTF-16 units")
    return {"content": content, "allowed_mentions": {"parse": []}, "flags": 4}


def render_curse(entry, record, version, notes):
    expected = f"{entry['modName']}-{entry['minecraftVersion']}-{entry['loaderName']}-{version}.jar"
    file_id = record["curseFileId"]
    if (record["version"] != version or record["jar"] != f"dist/{expected}"
            or type(file_id) is not int or file_id <= 0 or not notes.strip()):
        raise ValueError("Missing or inconsistent CurseForge receipt or notes")
    return payload(f"**Y Not Found {version}**\n{CF}/files/{file_id}\n\n"
                   f"## All versions\n\n{notes.strip()}\n\n**JAR downloads**\n"
                   f"[{expected}]({CF}/files/{file_id})")


def should_send(statuses, tag, retry):
    for status in statuses:  # GitHub returns newest first
        if status["context"] != f"discord/{tag}":
            continue
        if status["state"] == "success":
            print("Already announced:", status["target_url"])
            return False
        if not retry:
            raise RuntimeError("Delivery uncertain. Check Discord before authorizing a retry.")
        break
    print(f"Missing Discord receipt for {tag}")
    return True


def github(path):
    url = f"https://api.github.com/repos/{os.environ['GITHUB_REPOSITORY']}/{path}"
    request = Request(url, headers={"Authorization": "Bearer " + os.environ["GH_TOKEN"]})
    with urlopen(request, timeout=20) as response:
        return json.load(response)


def prepare(tag):
    if not re.fullmatch(r"release-\d+\.\d+\.\d+", tag):
        raise ValueError("Invalid release tag")
    version = tag.removeprefix("release-")
    [entry] = json.loads(Path("scripts/release-matrix.json").read_text())
    record = json.loads(Path(".release-state.json").read_text())[entry["id"]]
    try:
        ref = github(f"git/ref/tags/{tag}")["object"]
    except HTTPError as error:
        if error.code != 404 or record["version"] != version:
            raise
        sha = record["commit"]
    else:
        sha = ref["sha"] if ref["type"] == "commit" else github(f"commits/{tag}")["sha"]
    if not re.fullmatch(r"[a-f0-9]{40}", sha) or (
            record["version"] == version and record["commit"] != sha):
        raise ValueError("Release source does not match the recorded commit")
    pages = json.loads(subprocess.check_output([
        "gh", "api", "--paginate", "--slurp",
        f"repos/{os.environ['GITHUB_REPOSITORY']}/commits/{sha}/statuses?per_page=100"]))
    statuses = (status for page in pages for status in page)
    if not should_send(statuses, tag, os.getenv("RETRY") == "true"):
        return
    try:
        for attempt in range(12):
            release = github(f"releases/tags/{tag}")
            if any(a["state"] == "uploaded" and a["name"].endswith(".jar")
                   for a in release["assets"]):
                break
            time.sleep(5)
    except HTTPError as error:
        if error.code != 404 or os.environ["GITHUB_EVENT_NAME"] == "release":
            raise
        notes = Path(f"releases/{version}.md").read_text(encoding="utf-8")
        message = render_curse(entry, record, version, notes)
    else:
        if release["tag_name"] != tag:
            raise ValueError("Unexpected release")
        message = render(release)
    Path(os.environ["RUNNER_TEMP"], "message.json").write_text(json.dumps(message))
    with open(os.environ["GITHUB_OUTPUT"], "a") as output:
        print(f"sha={sha}", file=output)


if __name__ == "__main__":
    if len(sys.argv) == 2:
        prepare(sys.argv[1])
    else:
        json.dump(render(json.load(sys.stdin)), sys.stdout)
