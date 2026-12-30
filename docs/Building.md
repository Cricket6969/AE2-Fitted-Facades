# Building AE2 Fitted Facades

Install JDK 21 and set `JAVA_HOME` to it. Run the following commands separately from the project directory. Allow network access for the first build.

## Windows PowerShell

```powershell
.\dev.ps1 build
.\dev.ps1 runGameTestServer
.\dev.ps1 smokeClient
```

The script uses the Gradle wrapper. It downloads AE2 and GuideME into `libs` if local development copies are unavailable, then verifies their SHA-256 checksums. The standalone addon is `build/libs/fittedfacades-0.2.1-dev.jar`. Use `.\dev.ps1 runClient` to play in the separate `run` directory.

## Other platforms

Place [AE2 19.2.20](https://modrinth.com/mod/ae2/version/7Ac6mXbf) at `libs/appliedenergistics2-19.2.20.jar` and [GuideME 21.1.22](https://modrinth.com/mod/guideme/version/QeYKsstN) at `libs/guideme.jar`. Run `./gradlew build`, then `./gradlew runGameTestServer` and, on a desktop, `./gradlew smokeClient` separately.

## Verification

- The build checks cable openings and bracket geometry across six faces at four widths. Open [Preview.html](../Preview.html) locally to compare software previews.
- Server tests use `build/gameTestRun`. Check the fresh `All 6 required tests passed` message in `logs/latest.log` there. Use `-PdiamondProvider` and `-PnetheriteProvider` separately or together to simulate other mods supplying nuggets.
- For the optional integration test, put [ae2compression-1.6.0-beta.6.jar](https://github.com/Cricket6969/AE2-Machine-Compression/releases/tag/v1.6.0-beta.6) in `libs` and run `.\dev.ps1 runGameTestServer -Pcompression`. The test places facades on all six sides of a Netherite Smart Dense Cable and checks the drops.
- `checkSmoke` compiles the gallery without opening a client. `smokeClient` creates a disposable world in `build/smokeRun`, checks inventory models and in-world openings, captures screenshots and exits. Open [Closeups.html](../Closeups.html) locally after capture to see the results.

The client also opens the Fitted Facades Creative tab and saves `build/smokeRun/creative-tab.png`. It checks that the tab uses the custom icon and the facade items keep their normal models.

Test sources and fixtures are excluded from the standalone addon JAR.

## Artwork

The Creative tab sprite, Mods list logo and README banner share the pixel grid in `art/tab_icon.json`. Run `.\art\render-brand.ps1` from the project directory to redraw the logo and banner.
