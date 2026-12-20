## Optional claims integrations

Y Not Found runs with Minecraft 1.21.1 and NeoForge alone. Install Y Not Found on both the server and client. Add any claims mod according to that mod's own installation instructions. Search permissions come from the server.

| Integration | Mod ID for selection | Search scope | Other players' inventories |
| --- | --- | --- | --- |
| Ember's Teams and Claims 2.0.0 | `embersteamsandclaims` | Party claims with container permission, excluding active leases. Includes the permitted stash. | Party |
| FTB Chunks 2101.1.25 + FTB Teams 2101.1.12 | `ftbchunks` | Personal or party chunks with block interaction permission | Team |
| Open Parties and Claims 0.34.1 | `openpartiesandclaims` | Your claims and current party members' claims with chunk access | Party |
| Odyssey Claims (Cadmus) 2.0.0 | `cadmus` | Non-admin claims where you are a member with interaction rights | No |
| Flan 1.12.9 | `flan` | Your own regions within their exact bounds, excluding subclaims and admin land. Up to 16,384 chunks per region. | No |
| Elements: Claims 1.0.0 | `elements_claims` | Your own non-admin chunks with container permission at each position | No |
| RYSClaims 0.2.7 | `rysclaims` | Team chunks with opening rights, excluding releasing claims and tenant leases | Team |
| Holdfast Factions 1.0.1 | `holdfast_factions` | Personal core and faction chunks with container permission | No |

Versions identify the APIs used to build the adapters. The search checks loaded chunks only. Unloaded storage history is available for Ember and FTB Chunks, which supply claim timestamps. Each integration has separate history. The party inventory sharing setting applies to every integration that shares inventories.

Without a supported claims mod, multiplayer searches cover your own inventory. FTB Teams by itself also enables team inventory searches. In a private single-player world without a claims or team provider, search also covers the loaded chunks in the 3×3 square centered on you. Opening the world to LAN disables this nearby search.

If several supported claims mods are installed, the default is personal inventory only. To select the authoritative mod, set the server environment variable `Y_NOT_FOUND_CLAIMS` to one mod ID from the table before startup. Only that provider's rules apply. A missing or unknown selection limits searches to the requester.
