# Show Me Those Ores
## ~r u hacking?~

[中文](README.md) · [Downloads including prereleases](https://github.com/Hanaseinya/ShowMeThoseOres/releases)

>See selected blocks through terrain in Minecraft Java 26.3. Use this client-side Fabric mod in single-player or on servers that allow it.

## Preview
| Off (v1.0.0) | On (v1.0.0) |
| --- | --- |
| ![Stone wall](https://raw.githubusercontent.com/Hanaseinya/ShowMeThoseOres/v1.0.0/docs/screenshots/overlay-disabled.png) | ![Diamond ore behind the wall](https://raw.githubusercontent.com/Hanaseinya/ShowMeThoseOres/v1.0.0/docs/screenshots/overlay-enabled.png) |

1. Install Java 25 and Fabric Loader 0.20.1 or newer. Put [Fabric API](https://modrinth.com/mod/fabric-api) for Minecraft 26.3 and `showmethoseores-<version>.jar` in your instance’s `mods/` folder. Sodium is optional.
2. Open **Options → Video Settings → Show Me Those Ores**. Without Sodium, scroll to the bottom of Video Settings.
3. Click blocks on the left to add them or on the right to remove them. Enable the overlay after picking blocks. It starts disabled with an empty list.

Adjust distance, block limit, opacity and outlines in the same menu. Settings are saved in `config/showmethoseores.json`.

Only baked model geometry appears in the overlay. Special renderers, shaders and resource packs can affect what you see. Avoid pairing Iris 1.11.7 with Sodium 0.9.4.

[Development (中文)](docs/development.md) · [Testing (中文)](docs/testing.md) · [MIT license](LICENSE)
