# Compatibility previews

The main [1.21.1 NeoForge build](../README.md) keeps its world-specific TOML config, integrations and public API. The builds below are experimental. They have automated build, configuration and inventory checks. Client and dedicated server gameplay still need verification, including GT New Horizons.

## Install and use

Choose **one** JAR matching your exact Minecraft version and loader. Install it on both sides. Fabric also needs Fabric API. Hover an inventory slot and press **Y**, or run `/ynotfound minecraft:diamond`. The server looks up the item by registry ID and reports amounts by location. Variants with the same ID count together. The cooldown is two seconds per player. On 1.7.10 the key uses the current item tooltip.

Each target creates `config/ynotfound-<target>-server.properties` on the server or in the single-player instance. For example, Forge 1.20.1 uses `config/ynotfound-1.20.1-forge-server.properties`. Edit the file and restart. The mod preserves existing settings. Missing keys use their defaults. Ender chest search starts disabled. Unknown keys have no effect.

| Target and config example | Java | Search coverage |
| --- | --- | --- |
| [1.20.1 Forge](1.20.1-forge/server.example.properties) | 17 | Personal, nearby storage, optional FTB |
| [1.21.1 Fabric](1.21.1-fabric/server.example.properties) | 21 | Personal, nearby storage, optional FTB |
| [1.20.1 Fabric](1.20.1-fabric/server.example.properties) | 17 | Personal, nearby storage, optional FTB |
| [26.1.2 NeoForge](26.1.2-neoforge/server.example.properties) | 25 | Personal, nearby storage |
| [1.19.2 Forge](1.19.2-forge/server.example.properties) | 17 | Personal, nearby storage |
| [1.18.2 Forge](1.18.2-forge/server.example.properties) | 17 | Personal, nearby storage |
| [1.16.5 Forge](1.16.5-forge/server.example.properties) | 8 | Personal |
| [1.12.2 Forge](1.12.2-forge/server.example.properties) | 8 | Personal |
| [1.7.10 Forge](1.7.10-forge/server.example.properties) | 8 | Personal, no offhand |
| [26.3 Fabric](26.3-fabric/server.example.properties) | 25 | Personal, nearby storage |
| [26.4.1 Fabric](26.4.1-fabric/server.example.properties) | 25 | Personal, nearby storage |

- Personal searches cover hotbar, inventory, armor, offhand where available and optionally ender chest.
- Nearby storage covers vanilla chests, trapped chests, barrels and shulker boxes in the private single-player owner's loaded 3×3 chunks. Opening the world to LAN disables this fallback.
- On the three FTB targets, FTB Teams enables online party inventory searches by default. Set `players.partyInventories=false` to opt out server-wide. If ender chest search is enabled, it also applies to shared inventories. FTB Chunks searches permitted loaded claims instead of the nearby area. Disable this with `claims.ftbChunks=false`. Force personal searches with `Y_NOT_FOUND_CLAIMS=personal`.
- Storage results are limited to six locations, 512 block entities and 512 claims per request. Locked containers and unopened loot are skipped.

These previews lack fluid and placed-block searches, beams, history, nested storage, dedicated viewer adapters, the full add-on API and most mod integrations. The command is visible to server command logging. Use the original build for its full feature set.

## Promotion checks

Run game clients and dedicated servers only inside the Codex VM. Host builds
and artifact checks do not count as gameplay verification. Record evidence for
each target and the cases in rule 5 before changing that target's `verified`
flag in [the release matrix](../scripts/release-matrix.json). A successful
restart or command registration alone leaves the target in preview.
Forge 1.16.5, 1.18.2, 1.19.2 and 1.20.1 must ship their matching resource
pack metadata so the client can load the mod resources without warnings.

Fabric 26.4.1 reads the hovered widget and unwraps its slot. Earlier Fabric
versions read the hovered slot field directly.

On Forge 1.7.10 and 1.12.2, authorize the command only for a real server player
and search that sender's inventory. The vanilla permission-level check alone
rejects non-operators on dedicated servers. Console and proxy senders cannot
select another player.

## Development rules

Follow [AGENTS.md](../AGENTS.md). The table order is the port and verification order. Keep the following requirements in every change.

1. Keep shared inventory logic compatible with Java 8. Check hotbar, armor, offhand, ender chest, disabled sources and the per-player cooldown. Never read a nonexistent slot.
2. Keep each target's `Target.readers()`, example, implementation, dependency declarations and [artifact checks](../scripts/verify-port.py) in sync. Use the target ID in both the artifact and config names. Never overwrite edited files or apply settings from another target.
3. Load optional providers only when installed. Recheck team membership, chunk ownership and interaction rights before exposing results. Missing explicit providers must fail closed. Never force-load a chunk. Keep private-world fallback separate from multiplayer access.
4. Keep client key handling separate from server initialization. Fabric mixins go in a dedicated mixin package. Check the production mappings and entry points in the final JAR.
5. Rebuild all affected targets and the original build after shared changes. Add each new port to [CI](../.github/workflows/ports.yml). Before promotion, test Y and the command in game, with and without optional mods, on both private worlds and dedicated servers. Check denied access, unloaded chunks, disabled sources and restart persistence. Publish only verified production JARs through the release workflow.

## Building

Run from the repository root. The selected subproject writes its production JAR to `ports/<target>/build/libs/`. Never distribute a `-dev.jar`.

Use the root Gradle wrapper with Java 21 for Forge 1.12.2 through 1.20.1 and NeoForge 26.1.2. Use a separate Gradle process for older ForgeGradle builds to avoid stale project services.

```powershell
.\gradlew.bat -p ports "-Ptarget=1.20.1-forge" build --no-daemon
python scripts/verify-port.py 1.20.1-forge
```

Use the ports wrapper with Java 25 for all Fabric versions and Forge 1.7.10. Gradle selects the target Java toolchain separately.

```powershell
.\ports\gradlew.bat -p ports "-Ptarget=1.7.10-forge" build
python scripts/verify-port.py 1.7.10-forge
```

After building all targets, run `python scripts/verify-port.py` to check the full set. Add `--bundle` to package the verified JARs with their own examples in separate folders under one ZIP. Exclude development JARs. Preview artifacts stay outside the production release directory.
