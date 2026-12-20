"""Fetch the optional integration JARs used by CI into an isolated directory."""
from concurrent.futures import ThreadPoolExecutor
from hashlib import sha256
import json
from pathlib import Path
import subprocess

destination = Path("build/pack-mods")
destination.mkdir(parents=True, exist_ok=True)


def fetch(item):
    name, (artifact, version, digest) = item
    path = destination / name
    if path.exists() and sha256(path.read_bytes()).hexdigest() == digest:
        return
    url = f"https://cursemaven.com/curse/maven/{artifact}/{version}/{artifact}-{version}.jar"
    subprocess.run(["curl", "-fsSL", "--retry", "3", "-o", path, url], check=True)
    if sha256(path.read_bytes()).hexdigest() != digest:
        raise ValueError(f"Unexpected checksum for {name}")
    print(name)


with ThreadPoolExecutor(4) as pool:
    list(pool.map(fetch, json.loads(Path("scripts/pack-mods.json").read_text()).items()))
