# Eclipse Fang

A complete custom Minecraft weapon: a Paper plugin (logic) plus a resource pack (3D model and texture).

## The weapon

Eclipse Fang is an unbreakable netherite-sword base item with a custom model.

| Ability | Trigger | Effect | Cooldown |
|---|---|---|---|
| Umbral Hunger (passive) | Hit while holding it | Stacks up to 5. Each stack gives +4% damage. Speed I at 3+ stacks. Stacks fade after 8s without a hit | none |
| Rift Step | Shift + F (swap hand) | Dash up to 8 blocks forward (stops at walls). Leaves an afterimage that slows enemies for 2s | 20s |
| Eclipse Pull | F (swap hand) | Pulls living entities within 6 blocks toward you and blinds them for 3s. You get Resistance I for 4s | 35s |

## Folders

- `plugin/` - Paper plugin source (Maven). Build with `mvn package`, then drop `target/eclipsefang-1.0.0.jar` into `plugins/`.
- `resourcepack/` - resource pack (1.21.4+ item model format). Zip the contents (with `pack.mcmeta` at the root) and set it as the server resource pack.

## Use

1. Build and install the plugin on a Paper 1.21.4+ server.
2. Host the resource pack and set it in `server.properties` (`resource-pack=`), or add it to your client's resource packs for testing.
3. Run `/eclipsefang give` (alias `/fang`). Needs the `eclipsefang.give` permission (op by default).

## Notes

- The model is `altar:item/eclipse_fang`, applied with the item model component, so it works on any base item.
- The texture is a 32x32 starting point. Repaint `assets/altar/textures/item/eclipse_fang.png` to restyle it. UV layout matches the model's faces.
- Tune the constants at the top of `EclipseFangPlugin.java` to rebalance damage, cooldowns, range and radius.
