"""Shared release filenames and direct download links."""
import json
from pathlib import Path

REPO = "cTux/y-not-found"
CF = "https://www.curseforge.com/minecraft/mc-mods/y-not-found"
PRIMARY = "1.21.1-neoforge"
HEADING = "## JAR downloads"
SINGLE = "## NeoForge 1.21.1 download"


def matrix():
    entries = json.loads(Path("scripts/release-matrix.json").read_text())
    ids = [e["id"] for e in entries]
    ports = {p.parent.name for p in Path("ports").glob("*/build.gradle")}
    if ids[0] != PRIMARY or len(ids) != len(set(ids)) or set(ids[1:]) != ports:
        raise ValueError("Release targets must match the production build and every port")
    for e in entries:
        if e["id"] != e["minecraftVersion"] + "-" + e["loaderName"].lower():
            raise ValueError("Incorrect loader or Minecraft version")
    return entries


def filename(entry, version):
    key = entry["id"]
    if key == PRIMARY:
        key = entry["minecraftVersion"] + "-" + entry["loaderName"]
    return f"{entry['modName']}-{key}-{version}.jar"


def downloads(entries, version, records):
    rows = []
    for entry in entries:
        name = filename(entry, version)
        url = f"https://github.com/{REPO}/releases/download/release-{version}/{name}"
        file_id = records[entry["id"]]["curseFileId"]
        rows.append(f"- [{name}]({url}) ([CurseForge]({CF}/files/{file_id}))")
    return (SINGLE if len(entries) == 1 else HEADING) + "\n\n" + "\n".join(rows)
