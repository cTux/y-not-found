"""Render the GitHub release as a Discord webhook payload, without credentials."""
import json
from pathlib import Path
import re
import sys
from urllib.error import URLError
from urllib.request import urlopen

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
    if len(content.encode("utf-16-le")) > 4000:
        raise ValueError("Discord announcement exceeds 2000 UTF-16 units")
    return {"content": content, "allowed_mentions": {"parse": []}, "flags": 4}


if __name__ == "__main__":
    json.dump(render(json.load(sys.stdin)), sys.stdout)
