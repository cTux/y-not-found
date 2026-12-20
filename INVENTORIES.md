# Inventory search

Edit the world's `serverconfig/ynotfound-server.toml`. See the [default configuration](ynotfound-server.example.toml) for every key and [claims guide](CLAIMS.md) for access rules. Use the same mod JAR with or without any of these integrations. The settings control server searches. They do not install mods or grant access.

To search your own inventory and local storage without sharing players' inventories, turn off `partyInventories` in the existing `[players]` section. Turn off `partyStash` separately to exclude the shared stash. To disable history, set `historicalResults` to false under `[advanced]`. This stops reading and writing search history. It does not erase existing records.

## What gets counted

| Source | Scope |
| --- | --- |
| Player | Main slots including hotbar, armor, offhand, Curios and permitted party stash have separate switches. The optional vanilla Ender chest is always the requester's own. |
| Vanilla blocks | Chests, barrels, shulkers, processing blocks and other local containers. Locked containers and unopened loot are skipped. |
| Mobile storage | Vanilla container boats and minecarts, plus chested horses such as donkeys, mules and llamas owned by the requester. Mobile results are live only. |
| Portable | Bundles, shulker boxes, container components, Supplementaries quivers, Traveler's Tool Belt and unlinked Sophisticated Backpacks. Backpack IDs count once across carried and placed copies. |
| Bank Storage and Tank Storage | Portable and docked storage by UUID. Multiple links to the same bank or tank count once per search. |
| Sophisticated Storage | Unlocked, unlinked local inventories. Only the primary half of a double chest is read. |
| Cooking for Blockheads | Local containers, toaster, milk and cow jars. |
| Modern Industrialization | Machine item slots and fluid storage, including compatible extension machines in supported namespaces. |
| AE2 and MEGA Cells | Basic item and fluid cells in drives and ME chests, plus MEGA bulk cells. Infinite and void cells are excluded. |
| Refined Storage 2 | Physical disks in drives and storage blocks by storage reference. |
| Tom's Simple Storage | Filing cabinets, open crates and local crafting grids. Connected storage is counted at the physical container. |
| Create | Individual vault sections, tank controllers and compatible local slots on toolboxes, basins and depots. |
| Mekanism | Public machine slots and tanks. Optional QIO scans only installed drives on the requester's own frequency. |
| EnderStorage | Off by default. Public and requester-owned chests, pouches and tanks share one count per backing store. |
| Occultism and RFTools Storage | Local controller stacks and modular storage inventories. |

## Coverage that depends on the installed mod version

These readers use local Minecraft containers, item components or NeoForge capabilities. A block or item must expose a compatible inventory. A switch does not guarantee that every variant in the mod is readable.

- Functional Storage and Storage Drawers drawers, Iron Chests, Ars Nouveau archwood chests and repositories.
- Farmer's Delight cabinets, baskets and cooking pots, Supplementaries sacks and jars, Immersive Engineering crates, toolboxes and barrels.
- Traveler's Backpack and optional Dank Storage item handlers. Linked Dank copies may duplicate results, so this reader defaults off.
- Oritech and Industrial Foregoing machines, Actually Additions processing blocks, Productive Bees advanced hives and centrifuges, Integrated Dynamics squeezers and drying basins, and compatible Botania crates and apothecaries.

Simple Storage Network, Integrated Terminals and other routing systems are covered through supported physical inventories in permitted loaded chunks. The search does not follow their remote links. Lootr, graves, private safes, linked Sophisticated endpoints and arbitrary network graphs have no dedicated reader.

## Limits and privacy

- A disabled parent inventory hides all items inside it. Disabling a bag reader hides its contents but still allows finding the bag item. Nesting defaults to four levels and accepts zero through eight.
- Search for a fluid ingredient to count millibuckets. Searching for a filled bucket finds the bucket item.
- Generic container, item handler and fluid handler readers default off. Enable them only for trusted packs. Unknown handlers can expose remote storage or different views of the same inventory. Known protected and remote endpoints are filtered. Generic readers never override a disabled dedicated block reader.
- Changing source settings separates previous counts from new searches. Offline snapshots cover enabled ordinary player slots only. History never increases live totals.
- Optional API differences can cause a source to be skipped. The automated checks cover configuration, routing, inventory counting and startup class loading without optional mods. Gameplay compatibility still needs testing on the target pack.
