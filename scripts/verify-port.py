"""Check the actual distributable, excluding developer and source JARs."""
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile

root = Path(__file__).resolve().parents[1]
version = re.search(r"^modVersion=(.+)$", (root / "gradle.properties").read_text(), re.M)[1]
package = "dev/ctux/ynotfound/"


def verify(target):
    mc, loader = target.split("-")
    folder = root / "ports" / target
    path = folder / "build/libs" / f"y-not-found-{target}-{version}.jar"
    legacy = mc in ("1.7.10", "1.12.2", "1.16.5")
    expected = {"players.inventory", "players.armor", "players.enderChest"}
    if mc != "1.7.10":
        expected.add("players.offhand")
    if not legacy:
        expected.update(("vanilla.barrels", "vanilla.chests", "vanilla.shulkerBoxes"))
    ftb = target in ("1.20.1-forge", "1.20.1-fabric", "1.21.1-fabric")
    if ftb:
        expected.update(("players.partyInventories", "claims.ftbChunks"))
    options = (folder / "server.example.properties").read_text().splitlines()
    if {line.split("=")[0] for line in options} != expected:
        raise ValueError(f"{target} config does not match implemented readers")
    with ZipFile(path) as jar:
        if (package + "FtbAccess.class" in jar.namelist()) != ftb:
            raise ValueError(f"Wrong FTB profile in {path}")
        prefix = {"fabric": "Fabric", "forge": "Forge", "neoforge": "Neo"}[loader]
        for name in (prefix + "Keys", prefix + "Port", "PortConfig", "Target",
                     "InventorySearch"):
            data = jar.read(package + name + ".class")
            if name == "Target" and target.encode() not in data:
                raise ValueError(f"Unexpected target in {path}")
            major = int.from_bytes(data[6:8], "big")
            java = 8 if legacy else 25 if mc.startswith("26.") else 21 if mc == "1.21.1" else 17
            if major != java + 44:
                raise ValueError(f"Unexpected Java version in {name}: {major - 44}")
        if loader == "fabric":
            info = json.loads(jar.read("fabric.mod.json"))
            if (info["id"], info["version"], info["depends"]["minecraft"]) != ("ynotfound", version, mc):
                raise ValueError(f"Incorrect Fabric metadata in {path}")
            for classes in info["entrypoints"].values():
                for entry in classes:
                    jar.getinfo(entry.replace(".", "/") + ".class")
            mixin = json.loads(jar.read(info["mixins"][0]))
            if mixin["package"] != "dev.ctux.ynotfound.mixin" or mixin["client"] != ["SlotAccessor"]:
                raise ValueError(f"Invalid mixin package in {path}")
            accessor = jar.read(package + "mixin/SlotAccessor.class")
            if mc.startswith("26."):
                jar.getinfo(package + "HoveredSlot.class")
            if mc == "26.4.1" and (b"getHoveredSlot" not in accessor or b"SlotWidget" not in accessor
                                   or b"ynotfoundSlot" in accessor):
                raise ValueError(f"Missing hovered widget reader in {path}")
            if mc == "26.3" and b"hoveredSlot" not in accessor:
                raise ValueError(f"Missing hovered slot field in {path}")
            if not mc.startswith("26.") and b"hoveredSlot" not in jar.read(mixin["refmap"]):
                raise ValueError(f"Missing hover mappings in {path}")
        elif mc not in ("1.7.10", "1.12.2"):
            if loader == "forge":
                formats = {"1.16.5": 6, "1.18.2": 8, "1.19.2": 9, "1.20.1": 15}
                if json.loads(jar.read("pack.mcmeta"))["pack"]["pack_format"] != formats[mc]:
                    raise ValueError(f"Invalid resource pack format in {path}")
            if target == "1.20.1-forge":
                access = jar.read("META-INF/accesstransformer.cfg").decode().splitlines()
                field = "public net.minecraft.client.gui.screens.ConnectScreen f_95684_"
                if not any(line.partition("#")[0].strip() == field for line in access):
                    raise ValueError(f"Missing login connection access in {path}")
                if b"f_95684_" not in jar.read(package + "LoginRead.class"):
                    raise ValueError(f"Unmapped login connection in {path}")
            metadata = "neoforge.mods.toml" if loader == "neoforge" else "mods.toml"
            text = jar.read("META-INF/" + metadata).decode()
            for value in ('modId="ynotfound"', f'version="{version}"', f'versionRange="[{mc}]"'):
                if value not in text:
                    raise ValueError(f"Missing {value} in {path}")
        else:
            command = jar.read(package + "ForgePort$1.class")
            permission = b"func_71519_b" if mc == "1.7.10" else b"func_184882_a"
            if permission not in command or b"EntityPlayerMP" not in command:
                raise ValueError(f"Missing server player permission check in {path}")
            data = jar.read(package + "ForgePort.class")
            if not all(value.encode() in data for value in ("ynotfound", version, mc)):
                raise ValueError(f"Incorrect legacy metadata in {path}")
    print(f"Verified {path.name}")
    return path


if __name__ == "__main__":
    targets = sorted(p.parent.name for p in (root / "ports").glob("*/build.gradle"))
    bundle = sys.argv[1:] == ["--bundle"]
    names = targets if bundle or not sys.argv[1:] else sys.argv[1:]
    artifacts = {name: verify(name) for name in names}
    if bundle:
        output = root / "ports/build" / f"y-not-found-{version}-ports.zip"
        output.parent.mkdir(exist_ok=True)
        with ZipFile(output, "w") as archive:
            archive.write(root / "ports/README.md", "README.md")
            archive.write(root / "LICENSE", "LICENSE")
            for name, jar in artifacts.items():
                archive.write(jar, f"{name}/{jar.name}")
                example = root / "ports" / name / "server.example.properties"
                archive.write(example, f"{name}/{example.name}")
        print(output)
