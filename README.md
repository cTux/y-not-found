# Y Not Found

This guide covers **1.21.1 NeoForge**. See [version and loader coverage](ports/README.md) for the other Minecraft versions, their features and their separate server configs.

Hover over an item or fluid and press **Y** to find it in your inventory, your team's bags, or storage in claims you can access. Click a result in chat to mark the spot with a red beam. Only you see your results and beams.

[For players](#for-players) · [For server owners](#for-server-owners) · [For add-on developers](#for-add-on-developers) · [Supported mods](SUPPORTED_MODS.md)

## For players

### Find an item

1. Install the same Y Not Found mod JAR on the client and server. The mod targets Minecraft 1.21.1, NeoForge 21.1 and Java 21. You can search your own inventory without a party or a recipe viewer.
2. Hover over a slot, an item tooltip, or an ingredient in EMI, JEI or REI. Press **Y**. For a cycling recipe, the search uses the ingredient currently on screen.
3. Open chat and click an **underlined inventory name** or **player name**. A pulsing red beam shines through walls for 15 seconds. Click again to refresh it or click another result to mark both spots.

If the result is in another dimension, travel there and click again. A player link marks where they stood when the search ran. If they move, search again.

### Read the results

Suppose you search for a Clay Bucket and see these lines in chat.

```text
Clay Bucket — 38 stored, 10 placed
• [Barrel]: 23
• [Barrel]: 6
• [Barrel]: 5
• [cTux]: 4
```

Hover over a barrel name to see its dimension and coordinates. The barrels hold 34 buckets and cTux carries four. Hover over **[cTux]** to see which inventory held the items. Click the name to mark the player’s position at search time, or click **[Barrel]** to find that barrel. The 10 placed blocks are counted separately.

| Chat result | What it means |
| --- | --- |
| Stored | Items in accessible inventories. Hover a fluid ingredient to count millibuckets (mB). Hover a bucket item to count buckets. |
| Placed | Matching blocks in the world, including naturally generated ones. Fluid searches skip these. |
| Last seen | An older count from an unloaded claim or an offline player. It has no beam and adds nothing to the live total. Fluid searches skip offline players. |
| Checked | How many claims and inventories the search covered. Unloaded chunks stay unloaded. A busy server may return partial results. |

Chat lists up to six live locations and three historical matches. You can search again after two seconds. For five seconds after a complete search, repeating it can reuse your results, including counts and player positions. The server checks permissions again. Regional and custom claim providers always run fresh searches. See [supported inventories](INVENTORIES.md) for storage details.

**If Y does nothing**, check **Controls → Key Binds → Inventory → Search party inventories**. Move focus out of the viewer's search field. Custom screens need a supported slot, tooltip or hover provider. If you also use Ask ChatGPT, use version 0.7.5 or later to avoid a key conflict.

## For server owners

The server decides which claims and inventories each player may search. See [claims and team permissions](CLAIMS.md) and the [default server configuration](ynotfound-server.example.toml). NeoForge creates `ynotfound-server.toml` for each world.

- **Party sharing is on by default.** With a supported team provider, matching inventory and equipment results reveal the player's position at search time. Set `players.partyInventories = false` or `Y_NOT_FOUND_SHARE_INVENTORIES=false` to restrict personal searches to the requester and disable logout snapshots. The older `ASK_CHAT_GPT_SHARE_INVENTORIES` variable applies when the new variable is unset.
- **Storage sources are configurable.** Generic mod readers, Ender chests, EnderStorage, Dank Storage and QIO are off by default. Recipe viewers are optional on clients and unnecessary on the server.
- **History lasts up to 24 hours.** The overworld's `data/ynotfound_stock.dat` holds up to 4,096 records. These can include player names, UUIDs, team and claim identifiers, item IDs, quantities and timestamps. Expired records are ignored and pruned on load or save.

Searches share a budget of 64 steps or about 1.5 ms per server tick, whichever comes first. Each search has a 15-second deadline. Moving items during a scan can affect counts. Clicking a beam link runs locally without requesting chunks or another search.

## For add-on developers

Use the [public API](src/api/java/dev/ctux/ynotfound/api) to add support for your mod. Check [built-in integrations](SUPPORTED_MODS.md) first. Duplicate readers are rejected.

### 1. Build the API with Java 21

From this repository, run the following command. On Linux or macOS, use `./gradlew` in place of `.\gradlew.bat`.

```powershell
.\gradlew.bat apiJar apiSourcesJar compileApiExamples checkApiCompatibility
```

This works without a modpack. Copy the `-api.jar` from `build/api/` into your add-on's `libs/` folder. Attach the matching `-api-sources.jar` in your IDE. In your add-on's `build.gradle`, add the API to the compile classpath.

```groovy
dependencies {
    compileOnly files('libs/y-not-found-1.21.1-NeoForge-1.0.0-api.jar')
}
```

Install the full mod on the client and server for testing. Keep the API JAR out of your published JAR and the mods folder. For optional support, isolate the integration in a separate class and call its installer from your mod constructor only when `ModList.get().isLoaded("ynotfound")` is true.

### 2. Register the hook you need

| Your mod provides | Hook | Working example |
| --- | --- | --- |
| Claims, teams or a shared stash | `claims` and `ClaimAccess` | [SearchAddon.java](examples/SearchAddon.java) |
| A storage block, bag or equipment slot | `block`, `portableItem` or `equipment` | [SearchAddon.java](examples/SearchAddon.java) |
| A recipe screen or custom ingredient widget | `RegisterHoverProvidersEvent` on the physical client | [ViewerAddon.java](examples/ViewerAddon.java) |

For example, this listener lets a crate expose the slots the requester can inspect. Replace the block ID and `Crate` interface with your own. The [server example](examples/SearchAddon.java) includes the imports and interface.

```java
NeoForge.EVENT_BUS.addListener((RegisterSearchIntegrationsEvent event) -> {
    event.registrar().block(ResourceLocation.parse("examplecrates:crate"), (block, search) -> {
        if (!(block instanceof Crate crate)) return 0;
        var contents = crate.localContentsVisibleTo(search.requester());
        return contents == null ? 0 : search.count(contents);
    });
});
```

Register synchronously when the event fires at server start. Check access before counting. Read only local contents, leave stacks unchanged and avoid loading chunks. Keep the search context inside the callback. See the [API guide](API.md) for claim checks, shared storage, fluid matching and client hover priority.

### Build the full mod

The full build needs the MI Lost Favor 0.5.20 dependency JARs listed in [build.gradle](build.gradle). Set the path to your pack's mods directory. Gradle resolves the recipe viewer libraries from Maven. REI also needs Architectury and Cloth Config from the pack.

```powershell
.\gradlew.bat build "-PpackMods=C:/path/to/mods"
```

To reuse the path, put `packMods=C:/path/to/mods` in an untracked `local.properties` file at the repository root. The command-line option takes priority. Without either setting, Gradle looks in `mods/`.

The installable JAR goes to `build/libs/`. The build runs tests, compiles both example add-ons and checks that the public API matches the classes shipped in the mod.

[MIT license](LICENSE)

### Build and publish a release

Use Java 21 and Python 3.10 or newer. To reproduce CI without a local pack, run
`./scripts/build-all-versions.ps1 -UsePinnedPack` or
`bash scripts/build-all-versions.sh --use-pinned-pack`. The build checks each
download against [the pinned checksums](scripts/pack-mods.json), runs Gradle
verification and stages the installable JAR in `dist/`. Keep API JARs out of the mods folder.

1. Write `releases/<modVersion>.md` using [1.0.0](releases/1.0.0.md) as a template.
   Merge the notes through a PR. Check Build and Compatibility builds.
2. Preview with `./scripts/deploy-changed.ps1 -Deploy -DryRun`. Without either
   switch the script only builds changed inputs. It uses the local pack when configured.
3. Authenticate GitHub CLI, set `CURSEFORGE_TOKEN` and run
   `./scripts/deploy-changed.ps1 -Deploy` from a clean checkout of the published commit.
   Bash accepts `bash scripts/deploy-changed.sh --deploy` and `--dry-run`.

The [release matrix](scripts/release-matrix.json) covers the original build and
every target in [ports](ports/README.md). Use Java 21 for the main build and set
`JAVA_HOME_21` and `JAVA_HOME_25` for the two port wrappers. Install the Java 8
and 17 toolchains too. Run `python scripts/release.py` to build and check the set
without uploading. Only use `dist/` for local testing until promotion.

A full deployment stops before uploading if any port still needs gameplay
verification. For a separately requested original-only release, use
`-ProductionOnly` (`--production-only` in Bash). Never use that option as a
fallback for a failed full release.

The publisher records each CurseForge file ID locally before moving on to the
next JAR. Keep `.curse-<version>.json` and `dist/` after an interruption. The publisher
checks every staged checksum and skips rebuilding on retry. Check uncertain
uploads on CurseForge before recording a missing ID or setting a confirmed
unsent entry back to `"status": "ready"`. Retry from the same commit with identical files. If a GitHub tag
or draft exists, inspect it before retrying. The publisher opens a release-state
PR with the file IDs and next patch version. Check CI and reviews before merging.

GitHub notes list each JAR with direct GitHub and CurseForge links. Discord uses
the same list in a single embed and rejects missing, duplicate or pending assets.

### Discord announcements

Publishing a GitHub release or updating `.release-state.json` on main checks
the source commit for a `discord/release-<version>` status. A successful status
links to the message in #y-not-found. Both events share one delivery per tag.
For a CurseForge-only upload, commit the file ID, source commit, version and
JAR path in the release state with `releases/<version>.md` as in
[1.0.1](releases/1.0.1.md). The announcement links directly to CurseForge.

To recover a missed event, run **Announce release in Discord** on main with
the tag (for example `release-1.0.1`). This works for GitHub releases and the
latest recorded CurseForge-only version. If a delivery is pending, check the
channel and workflow log first. Select **retry** only if the post is missing.
If the post exists, restore the success status on the source commit with its
message URL. A confirmed delivery is always skipped.
