# CombatChestButtons

A small, client-side **Fabric** mod that adds vanilla-style buttons beside chests, barrels, ender chests and shulker boxes:

- **Deposit all** — puts everything from your main inventory into the container. Your hotbar and armor stay where they are.
- **Take all** — empties the container into your inventory (including the hotbar).
- **Shift+click** Deposit or Take to only move item types already on the other side (Deposit: only items the container already has; Take: only items you already have).
- **Sort** — merges partial stacks in the open container and sorts them (creative-tab / registry order, then name, then damage, with larger stacks first). Empty slots end up at the end.
- **Sort inventory** — the same, but for your main inventory (27 slots). The hotbar, armor and offhand are not changed.

Works on any server, including vanilla and Paper. The buttons send the same clicks the game already uses, so nothing is installed on the server. Sort uses ordinary left-click pickup and place, not a server-side rearrange.

Built for **Minecraft Java Edition 26.3** with Fabric Loader 0.20.1+ and Fabric API.

The Fabric mod id is `chestbuttons`, the same as the original "Chest Buttons" jar some players already have. If you still have `chest-buttons-1.0.0.jar` in your mods folder, delete it (or replace it) so you do not load two copies.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.3.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for 26.3 in your `mods` folder.
3. Download `combatchestbuttons-*.jar` from the [latest release](https://github.com/joshuaallgaier2-cmd/combatchestbuttons/releases/latest) and put it in the same `mods` folder (`%appdata%\.minecraft\mods` on Windows).
4. Launch the Fabric profile, open a chest, and use the buttons on the right (or in a grid above the chest if the window is narrow).

## Building

```
./gradlew build
```

The jar is written to `build/libs/`. Requires JDK 25 or newer. Tests cover the deposit/take/shift-click decisions, the sort plan (merging, permutation, item conservation) and check that the screen mixin applies against Minecraft 26.3.

## License

MIT, see [LICENSE](LICENSE).