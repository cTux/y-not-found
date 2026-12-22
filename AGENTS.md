# Y Not Found development rules

- For every request that changes repository files, commit only the task changes on a topic branch, push it, open or update a ready pull request, and merge it after checking CI and reviews on the current head. Verify the merge and report the PR link. Follow explicit exceptions such as draft-only or local-only requests. Never bypass protections, publish releases implicitly, or create empty PRs for questions without changes.
- Record each new feature, compatibility decision, and changed behavior as a durable rule here or in a linked target document. Update tests, examples and support tables in the same change.
- Port one Minecraft and loader pair at a time. Keep the production 1.21.1 NeoForge build working. Share behavior across targets and isolate mapping, loader, Java and dependency differences in adapters.
- Every target owns its config schema and example. Expose only sources with working readers in that target. Never copy a newer mod list onto an older target. In particular, 1.7.10 must never advertise Modern Industrialization. Test both included and excluded settings. Preserve user overrides on upgrades.
- Make each inventory source independently optional. Claims, team, storage and recipe viewer mods are optional integrations. Preserve public add-on contracts wherever the loader allows. Document any differences before declaring support.
- Authorize searches on the server. Never load chunks, reveal other players' inventories without permission, open locked containers or generate loot. Fall back to personal inventory when access is uncertain.
- Produce separate versioned, loader-specific JARs. Verify production mappings, metadata, configuration, automated tests and client/server behavior before marking a port supported. Keep unverified targets out of publishing. Update CI and deployment alongside supported targets.
- Show live storage as [Name]: amount with localized block or entity names. Keep dimensions and coordinates in hover text and beam commands. Preserve distinct locations and mobile entities.
- Show online player matches as [Name]: amount with the source in the tooltip and a beam at the sampled position. Never link offline history.
- Cache only completed, unskipped results for five seconds per requester and target. Recheck claims, provider, team, members, online state, stash access and settings. Bypass custom and regional claims. Clear affected entries on logout.
- Track the port order, verification and limitations in [ports/README.md](ports/README.md).
