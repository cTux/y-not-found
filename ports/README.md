# Minecraft and loader compatibility

The main [1.21.1 NeoForge build](../README.md) keeps its world-specific TOML config, integrations and public API. The additional builds support the features listed below. Verification covers stock loaders with the listed dependencies. Modpacks such as GT New Horizons require separate testing.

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

These additional builds lack fluid and placed-block searches, beams, history, nested storage, dedicated viewer adapters, the full add-on API and most mod integrations. The command is visible to server command logging. Use the original build for its full feature set.

## Verification for 1.0.3

The table above lists the tested Minecraft and loader pairs in port order.
Tests used the distributable JARs in isolated Codex VM worlds and loopback
servers. A separate test mod drove the in-game command and inventory key
handler. The checks used simulated key events, including a tooltip render
frame on Forge 1.7.10. No test mod ships in a release JAR.

- Each dedicated server registered the command and preserved an edited
  inventory setting across restart. A non-operator could search while the
  disabled source remained hidden. Forge 1.7.10 and 1.12.2 needed explicit
  player permission checks to pass this case.
- Private worlds used a seven-diamond hotbar stack. Storage-capable ports
  also used a barrel with eleven diamonds and a locked barrel with twelve.
  The command and key returned the accessible count and omitted locked loot.
- The three FTB targets were also tested with Architectury, FTB Library,
  Teams and Chunks. An unclaimed barrel stayed hidden. After a local claim,
  the search returned its 20 diamonds. A distant claimed chunk was unloaded
  both before and after the request. See [ftb.gradle](ftb.gradle) for versions.

## Forge 1.20.1 multiplayer login

In 1.0.3, joining a dedicated server sometimes timed out after 30 seconds.
The same failure occurred on Forge 47.4.29 without Y Not Found. The client
had automatic reads enabled but no read interest on its socket, with up to
65,536 bytes waiting. A reconnect could hide the problem.

Starting with 1.0.4 the Forge 1.20.1 client requests one read on the Netty
event loop one second into login. Only do this for an active connection still
in LOGIN with automatic reads enabled. Never change the timeout, force a paused
connection to read, or reconnect automatically. Keep the access transformer for
`ConnectScreen.connection` and its mapped field check specific to this port.

Run `verifyLoginRead` as part of the port build. For a gameplay regression
check in the Codex VM, use a dedicated loopback server and a non-operator
client with the packaged JAR on both sides. Run Java 17 and 21 separately,
each with and without the optional FTB mods in [ftb.gradle](ftb.gradle).
Start five fresh client processes per combination. In each process join,
run `/ynotfound minecraft:diamond`, disconnect and repeat. Require a search
response on all 40 joins, including every first attempt. A successful retry
does not count as a pass.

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

After building all targets, run `python scripts/verify-port.py` to check the full set. Add `--bundle` to package the verified JARs with their own examples in separate folders under one ZIP. Exclude development JARs. The optional ZIP is for local testing. Publish the individual JARs.
