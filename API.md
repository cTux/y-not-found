# Y Not Found integration API

For Minecraft 1.21.1, NeoForge 21.1 and Java 21. See the compiled [server example](examples/SearchAddon.java) and [client example](examples/ViewerAddon.java). Each registration is independent. A storage mod can register just its storage.

## Setup

Copy `build/api/y-not-found-1.21.1-NeoForge-1.0.0-api.jar` into the add-on project's `libs` directory. Attach the sibling `-api-sources.jar` in your IDE for documentation. Run `gradlew.bat apiJar apiSourcesJar compileApiExamples` to build and check these artifacts without a modpack. The `src/api/java` source set depends only on Minecraft and NeoForge. The full mod build still needs its adapter dependencies.

```groovy
dependencies {
    compileOnly files('libs/y-not-found-1.21.1-NeoForge-1.0.0-api.jar')
}
```

Install the full Y Not Found mod on the server and client. Keep the API JAR out of the mods folder and out of your published JAR. When integration is optional, isolate references in a separate class and call its installer from your mod constructor only when `ModList.get().isLoaded("ynotfound")`. Keep client references in a physical-client-only entry point.

Listen on `NeoForge.EVENT_BUS`. Y Not Found posts `RegisterSearchIntegrationsEvent` at each server start and `RegisterHoverProvidersEvent` during client key registration. Register synchronously. Never retain the registrar, search context, or world objects across server sessions. The mod rejects duplicate registrations. Built-in readers already handle [supported inventories](INVENTORIES.md) and [claims](CLAIMS.md).

## Compatibility checks

Run `gradlew.bat checkApiCompatibility compileApiExamples` with Java 21 to check the library without the optional modpack. The [1.0.0 baseline](gradle/api-1.0.0.txt) records the public declarations of the local API JAR. The build flags changed or removed declarations and new abstract methods on existing interfaces. Prefer default methods when extending provider interfaces. Keep the baseline under review when releasing new API versions.

The full `gradlew.bat check` also runs `checkApiPackaging`, which compares the API classes in both JARs byte for byte and checks that example add-ons stay out of the mod. These checks cover declarations and packaging. Changes to permissions, callback ordering or matching rules still need behavioral tests.

## Choose a server hook

| Registrar method | Key | Responsibility |
| --- | --- | --- |
| `claims` | Provider mod ID | Authorize one player's search, including any team, claims and stash |
| `block` | Exact block ID | Read one block type without affecting other blocks |
| `blocks` | Block namespace | Read local contents of a loaded block entity in an authorized area |
| `portableItem` | Exact item ID | Read one portable item type |
| `portable` | Item namespace | Read nested contents of a carried item |
| `equipment` | Unique resource location | Read a separate online inventory, such as a belt |

### Claims and teams

Return a fresh `ClaimAccess` for the requester or null to fall back to personal inventory. Y Not Found selects one authority. With several providers, set `Y_NOT_FOUND_CLAIMS` to the chosen ID or searches stay personal. FTB Teams alone remains a fallback.

- Use `ClaimAccess.Personal` for solo claims. For teams, return a stable team UUID from `id()`, current authorized player UUIDs from `members()` and a live membership check from `valid()`. Include the requester. A team-only provider can leave `areas()` empty.
- Return each authorized chunk once. Use `new Area(dimension, chunkPos, 0, token)` by default. Positive claim timestamps enable unloaded history, so use them only if they change on ownership changes and the entire historical total remains authorized.
- Recheck ownership, token, leases and container rights in `allowed(area)`. The default denies access. For partial chunks implement `ClaimAccess.Regional.contains` as well. Invalidate the grant when region boundaries or permissions change. Never load chunks to determine permissions.
- Implement `stash(search)` only for a permitted shared stash. Check current rights before reading. Server settings govern team inventory sharing, offline snapshots and stash access.

### Inventory readers

```java
registry.block(ResourceLocation.parse("examplecrates:crate"), (block, search) -> {
    if (!(block instanceof Crate crate)) return 0;
    var slots = crate.localContentsVisibleTo(search.requester());
    return slots == null ? 0 : search.count(slots);
});
```

Read only local, unlocked storage the requester may inspect. Do not generate loot, load chunks, change stacks or follow remote connections. The server applies its source filters before dispatch. Your reader must enforce any additional private or owner-specific rules. Equipment receives the inventory owner, who may differ from the requester.

Prefer `block` and `portableItem` for individual IDs. Multiple distinct IDs in a namespace can coexist. Use `blocks` or `portable` only if you handle the entire namespace for that category. Registration rejects overlapping readers, including built-ins, in either order. A namespace reader replaces fallback handling for every variant. Return zero for unsupported variants. A portable reader supplies the contents, including any fluid, while the engine counts the outer item. Use `search.count` for stacks, containers, item handlers and fluid handlers to reuse matching and depth limits. For raw storage, match `search.item()` or `search.fluid()` and return a nonnegative long in items or mB. Exactly one target is present. Use `search.first("yourmod", storageUuid)` before counting shared backing storage visible through several paths.

Callbacks run synchronously on the server thread. Keep work bounded. A failed inventory or stash reader contributes zero. The engine logs the first failure per reader per server session, preserves the outer item count and releases UUID and storage-object reservations made during that call, including nested reads. Reservations from before the call stay in effect. Authorization failures still deny access. Set `advanced.extensionInventories = false` to disable add-on block, portable and equipment readers. Stashes use `players.partyStash`. Built-in readers retain their existing settings. Custom block and portable readers isolate chunk history by requester and registered namespaces and IDs. The reader list is stored as a fixed-size identifier in history keys. Worlds using add-on block or portable readers rebuild their previous chunk history as loaded claims are searched again.

## Client hover providers

Use the [client example](examples/ViewerAddon.java) to provide a text-focus predicate and the currently displayed `Target.of(item)` or `Target.of(fluid)`. Return null when nothing is hovered. Text focus suppresses the key. EMI, JEI and REI get first choice in that order, followed by add-ons in registration order, vanilla slots and the last tooltip. The client sends only a registry ID and item/fluid flag. The server determines all permissions.
