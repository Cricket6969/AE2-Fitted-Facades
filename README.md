![AE2 Fitted Facades](docs/images/banner.png)

# AE2 Fitted Facades

A Minecraft 1.21.1 addon for Applied Energistics 2. Run an ME cable through a floor, wall or ceiling with a flush opening and four bolted corner brackets. Look through glass cable to see what’s on the other side.

**[Download the 0.2.1-dev prerelease](https://github.com/Cricket6969/AE2-Fitted-Facades/releases/tag/v0.2.1-dev)** · [Installation](#installation) · [Crafting](#crafting) · [Changelog](CHANGELOG.md) · [Build and test](docs/Building.md)

**Compatible with [AE2 Machine Compression](https://github.com/Cricket6969/AE2-Machine-Compression).** Tested with [1.6.0-beta.6](https://github.com/Cricket6969/AE2-Machine-Compression/releases/tag/v1.6.0-beta.6) using the Netherite Smart Dense Cable. Machine Compression is optional.

| Ordinary AE2 facade | Fitted facade |
| --- | --- |
| ![Glass cable meeting an ordinary polished deepslate floor](docs/images/standard.png) | ![Glass cable passing through a fitted polished deepslate facade](docs/images/fitted.png) |

## Installation

1. Use Minecraft Java **1.21.1**, Java **21** and NeoForge **21.1.265** or a later 21.1 build.
2. Install [Applied Energistics 2 **19.2.20**](https://modrinth.com/mod/ae2/version/7Ac6mXbf) and [GuideME](https://modrinth.com/mod/guideme/version/QeYKsstN) (tested with **21.1.22**). This build requires that exact AE2 version.
3. Put [fittedfacades-0.2.1-dev.jar](https://github.com/Cricket6969/AE2-Fitted-Facades/releases/download/v0.2.1-dev/fittedfacades-0.2.1-dev.jar) in the `mods` folder. Use the same version on the server and every client. Remove older copies of Fitted Facades when updating.

## Crafting

Combine **one AE2 Cable Facade** with **one nugget** anywhere in a crafting grid. The facade keeps its block material. The nugget sets the finish of the rim and brackets.

| Iron | Gold |
| --- | --- |
| ![Iron brackets](docs/images/close-glass.png) | ![Gold brackets](docs/images/close-gold.png) |
| **Diamond** | **Netherite** |
| ![Diamond brackets](docs/images/close-diamond.png) | ![Netherite brackets](docs/images/close-netherite.png) |

Use the fitted facade on a cable face like an ordinary facade. Each of the six sides can have its own material and finish. The opening follows the cable where it crosses the panel. Disconnect that side and the panel closes. Existing iron fittings keep their finish, and ordinary AE2 facades keep their appearance.

| Through glass cable | Dense smart cable |
| --- | --- |
| ![A sea lantern visible through the cable opening](docs/images/fitted-detail.png) | ![A wider opening following the dense cable jacket](docs/images/close-dense-smart.png) |

### Nugget compatibility

Vanilla supplies iron and gold nuggets. The addon checks diamond and netherite separately. If a material has no provider, craft a diamond or netherite ingot into nine matching nuggets. Craft nine back into the original material.

Tested with Silent Gear’s Diamond Shard, Translocators’ Diamond Nugget and Immersive Engineering’s Netherite Nugget. A provider disables the corresponding fallback recipes and Creative entry. Item IDs stay registered to preserve saved stacks.

Pack authors can add equivalent items to `c:nuggets/iron`, `c:nuggets/gold`, `c:nuggets/diamond` or `c:nuggets/netherite`. Conventional item paths such as `diamond_nugget` and `nugget_diamond` also work without tags, as do the equivalent netherite paths.

## Credits

An independent addon for [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2). Original addon code and artwork are All Rights Reserved. The Gradle wrapper is distributed under [Apache 2.0](LICENSES/Apache-2.0.txt) with its [notices](LICENSES/Gradle-NOTICE.txt). Minecraft and third-party mods are separate downloads.
