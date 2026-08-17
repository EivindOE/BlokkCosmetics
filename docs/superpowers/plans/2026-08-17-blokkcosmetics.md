# BlokkCosmetics Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Bygge en kosmetikkplugin for Paper 26.2 med ambient-, treff- og dødseffekter, der kosmetikk defineres som data i YAML framfor én Java-klasse per effekt.

**Architecture:** En sentral render-task tegner ambient-effekter hvert 5. tick til et begrenset antall nærliggende seere; treff og død er event-drevne. All logikk som kan gå galt (mønster-matematikk, budsjett, cooldowns, config-parsing, lagring) er isolert i Bukkit-frie klasser som enhetstestes. Bukkit-berørende klasser holdes tynne og verifiseres manuelt på server.

**Tech Stack:** Java 25, Gradle 9.7 (Kotlin DSL), Paper API 26.2, Adventure 5 / MiniMessage, Brigadier, HikariCP + SQLite/MySQL, JUnit 6.

**Spec:** `docs/superpowers/specs/2026-08-17-blokkcosmetics-design.md`

## Global Constraints

Disse gjelder implisitt i **alle** oppgaver:

- Målplattform er **Paper 26.2**. Bruk `io.papermc.paper:paper-api:26.2.build.112-stable` som `compileOnly`.
- **Java toolchain 25.** Paper 26.1+ krever Java 25. Utviklingsmaskinen har Java 21 — Gradle kjører på 21 og henter JDK 25 selv.
- **Gradle 9.7.0.** Java 25-toolchain krever Gradle ≥ 9.1.0.
- Manifest er **`paper-plugin.yml`** med `api-version: '26.2'`. Ikke lag `plugin.yml`.
- Kommandoer registreres via **Brigadier**. `paper-plugin.yml` støtter ikke `commands`-feltet.
- Tekst formateres med **MiniMessage** (Adventure 5), aldri `§`-koder.
- Pakkenavn er **`no.blokk.cosmetics`**.
- **Ingen NMS og ingen ProtocolLib.** Kun offentlig Paper-API.
- **Ingen `BukkitRunnable` per spiller.** Det finnes nøyaktig én repeterende task i hele pluginen.
- **Rendering rører aldri databasen.** All SQL går utenfor hovedtråden.
- Klasser under `effect/`, `combat/`, `config/` og `storage/` som er merket «Bukkit-fri» skal ikke importere `org.bukkit.*` med unntak av `org.bukkit.configuration.*` der det er eksplisitt angitt.
- All spillervendt tekst hentes fra `messages.yml`. Eneste unntak er kosmetikk-navn, som ligger i `cosmetics.yml`.
- Commit etter hver oppgave. Commit-meldinger på norsk, imperativ form.

## Filstruktur

Filer som opprettes, gruppert etter ansvar. Ingen fil har mer enn ett ansvar.

| Fil | Ansvar |
|---|---|
| `build.gradle.kts`, `settings.gradle.kts` | Bygg, toolchain, shading |
| `src/main/resources/paper-plugin.yml` | Manifest og permissions |
| `BlokkCosmeticsPlugin.java` | Oppstart, wiring, nedkobling |
| `api/CosmeticType.java` | AMBIENT / HIT / DEATH |
| `api/Rarity.java` | Fire sjeldenhetsnivåer |
| `api/CosmeticEffect.java` | Interface for en effekt |
| `api/EffectContext.java` | Input til `play()` |
| `effect/Vec3.java` | Bukkit-fri vektor |
| `effect/Pattern.java` | Seks ambient-mønstre |
| `effect/PatternMath.java` | **Bukkit-fri.** Mønster-geometri |
| `effect/BurstShape.java` | Fire burst-former |
| `effect/BurstGeometry.java` | **Bukkit-fri.** Burst-geometri |
| `effect/ColorUtil.java` | **Bukkit-fri.** Hex- og regnbuefarger |
| `effect/ParticleSpec.java` | Partikkel + farge, Bukkit-typer |
| `effect/AmbientEffect.java` | ParticleSpec × Pattern |
| `effect/BurstEffect.java` | ParticleSpec × BurstShape |
| `effect/EffectFactory.java` | Definisjon → effekt |
| `effect/CosmeticRegistry.java` | id → effekt |
| `combat/CooldownTracker.java` | **Bukkit-fri.** Combat-tag og treff-cooldown |
| `render/ParticleBudget.java` | **Bukkit-fri.** Token bucket |
| `render/ViewerResolver.java` | Hvem ser effekten |
| `render/EffectRenderer.java` | Sender partikler |
| `render/AmbientTask.java` | Den ene sentrale tasken |
| `config/EffectDefinition.java` | **Bukkit-fri.** Ren datadefinisjon |
| `config/CosmeticLoader.java` | YAML → definisjoner + feilliste |
| `config/PluginConfig.java` | Ytelses- og lagringsinnstillinger |
| `config/MessageMerge.java` | **Bukkit-fri.** Auto-oppgradering av nøkler |
| `config/Messages.java` | MiniMessage-oppslag |
| `storage/StoredProfile.java` | **Bukkit-fri.** Rad i databasen |
| `storage/Storage.java` | Interface |
| `storage/SqlDialect.java` | **Bukkit-fri.** DDL og SQL per dialekt |
| `storage/SqlStorage.java` | HikariCP-basert implementasjon |
| `player/PlayerCosmeticProfile.java` | **Bukkit-fri.** Valg i minnet |
| `player/ProfileManager.java` | Cache, last, lagre |
| `player/UnlockService.java` | Permission-sjekk og revalidering |
| `listener/ConnectionListener.java` | Join/quit |
| `listener/CombatListener.java` | Treffeffekt + combat-tag |
| `listener/DeathListener.java` | Dødseffekt |
| `gui/CosmeticMenuHolder.java` | InventoryHolder-markør |
| `gui/MainMenu.java` | Tre knapper |
| `gui/CategoryMenu.java` | Paginert liste |
| `gui/GuiListener.java` | Klikkhåndtering |
| `command/CosmeticsCommand.java` | Brigadier |

**Oppgaverekkefølge:** Oppgave 1–7 bygger Bukkit-frie byggeklosser med full testdekning. Oppgave 8–15 setter dem sammen med Bukkit og verifiseres manuelt. Rekkefølgen er valgt slik at alt som kan testes automatisk er ferdig og grønt før noe krever en kjørende server.

---

### Task 1: Prosjektoppsett og et plugin som laster

Leveranse: `gradlew build` produserer en jar som lastes av en Paper 26.2-server og logger at den er aktivert.

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle.properties`
- Create: `gradle/wrapper/gradle-wrapper.properties`
- Create: `gradle/wrapper/gradle-wrapper.jar` (lastes ned)
- Create: `gradlew`, `gradlew.bat` (lastes ned)
- Create: `.gitignore`
- Create: `src/main/resources/paper-plugin.yml`
- Create: `src/main/java/no/blokk/cosmetics/BlokkCosmeticsPlugin.java`
- Test: `src/test/java/no/blokk/cosmetics/ByggSmokeTest.java`

**Interfaces:**
- Consumes: ingenting
- Produces: `BlokkCosmeticsPlugin extends JavaPlugin` med `onEnable()` / `onDisable()`. Senere oppgaver henter tjenester herfra.

- [ ] **Step 1: Hent Gradle wrapper**

Vi har ingen Gradle installert lokalt, så wrapper-filene lastes ned direkte fra Gradles repo på tag `v9.7.0`.

```powershell
Set-Location "C:\Users\eivin\Desktop\BlokkCosmetics"
New-Item -ItemType Directory -Force -Path "gradle\wrapper" | Out-Null
$base = "https://raw.githubusercontent.com/gradle/gradle/v9.7.0"
Invoke-WebRequest "$base/gradle/wrapper/gradle-wrapper.jar" -OutFile "gradle\wrapper\gradle-wrapper.jar"
Invoke-WebRequest "$base/gradlew"     -OutFile "gradlew"
Invoke-WebRequest "$base/gradlew.bat" -OutFile "gradlew.bat"
```

Forventet: tre filer på disk, `gradle-wrapper.jar` rundt 43–65 KB.

- [ ] **Step 2: Skriv wrapper-konfigurasjon**

`gradle/wrapper/gradle-wrapper.properties`:

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-9.7.0-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

- [ ] **Step 3: Skriv `settings.gradle.kts`**

Foojay-resolveren er det som lar Gradle laste ned JDK 25 automatisk. Uten den feiler bygget med «No matching toolchains found».

```kotlin
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "BlokkCosmetics"
```

- [ ] **Step 4: Skriv `build.gradle.kts`**

```kotlin
plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

group = "no.blokk"
version = "1.0.0"

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.112-stable")

    implementation("com.zaxxer:HikariCP:7.1.0")
    implementation("org.xerial:sqlite-jdbc:3.53.2.1")
    implementation("com.mysql:mysql-connector-j:26.7.0")

    testImplementation("io.papermc.paper:paper-api:26.2.build.112-stable")
    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    testLogging { events("passed", "failed", "skipped") }
}

tasks.shadowJar {
    archiveClassifier.set("")
    // Relokering hindrer kollisjon med andre plugins som shader de samme bibliotekene.
    relocate("com.zaxxer.hikari", "no.blokk.cosmetics.lib.hikari")
    relocate("org.sqlite", "no.blokk.cosmetics.lib.sqlite")
    relocate("com.mysql", "no.blokk.cosmetics.lib.mysql")
    mergeServiceFiles()
    minimize {
        // Driverne lastes reflektivt; minimize ville fjernet dem.
        exclude(dependency("org.xerial:sqlite-jdbc:.*"))
        exclude(dependency("com.mysql:mysql-connector-j:.*"))
    }
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.processResources {
    filesMatching("paper-plugin.yml") {
        expand("version" to project.version)
    }
}
```

- [ ] **Step 5: Skriv `gradle.properties` og `.gitignore`**

`gradle.properties`:

```properties
org.gradle.jvmargs=-Xmx2g
org.gradle.caching=true
org.gradle.parallel=true
```

`.gitignore`:

```gitignore
.gradle/
build/
*.iml
.idea/
.vscode/
```

- [ ] **Step 6: Skriv `paper-plugin.yml`**

Permissions for kosmetikk registreres dynamisk i kode (Task 12), fordi de utledes fra katalogen. Kun de faste permissionene deklareres her.

```yaml
name: BlokkCosmetics
version: '${version}'
main: no.blokk.cosmetics.BlokkCosmeticsPlugin
api-version: '26.2'
description: Kosmetiske partikkeleffekter for PvP
authors: [ Blokk ]

# Vi laster etter PremiumVanish hvis den finnes, men krever den ikke.
dependencies:
  server:
    PremiumVanish:
      load: BEFORE
      required: false
      join-classpath: false
    SuperVanish:
      load: BEFORE
      required: false
      join-classpath: false

permissions:
  blokkcosmetics.bruk:
    description: Gir tilgang til /kosmetikk
    default: true
  blokkcosmetics.admin:
    description: Gir tilgang til administrative kommandoer
    default: op
```

- [ ] **Step 7: Skriv hovedklassen med versjonssjekk**

Versjonssjekken er der for at et feilplassert jar på en gammel server skal gi én tydelig loggline framfor `NoSuchMethodError` midt i drift.

`src/main/java/no/blokk/cosmetics/BlokkCosmeticsPlugin.java`:

```java
package no.blokk.cosmetics;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class BlokkCosmeticsPlugin extends JavaPlugin {

    /** Laveste serverversjon vi kompilerer mot. */
    private static final int MIN_MAJOR = 26;
    private static final int MIN_MINOR = 2;

    @Override
    public void onEnable() {
        if (!erStoetteVersjon()) {
            getLogger().severe("BlokkCosmetics krever Paper "
                    + MIN_MAJOR + "." + MIN_MINOR + " eller nyere. Fant "
                    + Bukkit.getMinecraftVersion() + ". Deaktiverer.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getLogger().info("BlokkCosmetics aktivert.");
    }

    @Override
    public void onDisable() {
        getLogger().info("BlokkCosmetics deaktivert.");
    }

    private boolean erStoetteVersjon() {
        String[] deler = Bukkit.getMinecraftVersion().split("\\.");
        try {
            int major = Integer.parseInt(deler[0]);
            int minor = deler.length > 1 ? Integer.parseInt(deler[1]) : 0;
            return major > MIN_MAJOR || (major == MIN_MAJOR && minor >= MIN_MINOR);
        } catch (NumberFormatException e) {
            // Ukjent versjonsformat: la pluginen starte framfor å blokkere en server
            // på grunn av et versjonsnavn vi ikke forutså.
            getLogger().warning("Kunne ikke tolke serverversjon '"
                    + Bukkit.getMinecraftVersion() + "'. Fortsetter.");
            return true;
        }
    }
}
```

- [ ] **Step 8: Skriv en røyktest som bekrefter at testoppsettet virker**

Denne testen har én jobb: bevise at JUnit faktisk kjører før vi bygger noe på den. Den slettes i Task 2.

`src/test/java/no/blokk/cosmetics/ByggSmokeTest.java`:

```java
package no.blokk.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ByggSmokeTest {

    @Test
    void testoppsettetKjoerer() {
        assertEquals(25, Runtime.version().feature(),
                "Testene skal kjøre på JDK 25 via toolchain");
    }
}
```

- [ ] **Step 9: Kjør bygget**

```powershell
.\gradlew.bat build --no-daemon
```

Forventet: Gradle laster ned distribusjonen og JDK 25 (tar noen minutter første gang), testen passerer, og `build/libs/BlokkCosmetics-1.0.0.jar` finnes.

Feiler den med «No matching toolchains found», mangler foojay-plugin i `settings.gradle.kts` (Step 3).

- [ ] **Step 10: Bekreft at jar-en inneholder manifestet**

```powershell
$jar = "build\libs\BlokkCosmetics-1.0.0.jar"
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path $jar))
$zip.Entries | Where-Object { $_.FullName -eq 'paper-plugin.yml' } | Select-Object FullName, Length
$zip.Dispose()
```

Forventet: én rad for `paper-plugin.yml`.

- [ ] **Step 11: Commit**

```bash
git add -A
git commit -m "Sett opp Gradle-prosjekt med Java 25-toolchain og Paper 26.2"
```

---

### Task 2: Mønster-geometri

Leveranse: alle seks ambient-mønstre som ren, testet matematikk uten en eneste Bukkit-import.

Dette er hjertet i «gjenbruk partiklene»-ideen fra spec § 5.2. Får vi disse riktige, er `smaragd_spiral` og `flamme_spiral` gratis.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/effect/Vec3.java`
- Create: `src/main/java/no/blokk/cosmetics/effect/Pattern.java`
- Create: `src/main/java/no/blokk/cosmetics/effect/PatternMath.java`
- Delete: `src/test/java/no/blokk/cosmetics/ByggSmokeTest.java`
- Test: `src/test/java/no/blokk/cosmetics/effect/PatternMathTest.java`

**Interfaces:**
- Consumes: ingenting
- Produces:
  - `record Vec3(double x, double y, double z)` med `double lengde()` og `double lengdeXZ()`
  - `enum Pattern { SIRKEL, SPIRAL, FOTSPOR, ORBIT, PULS, HELIX }`
  - `PatternMath.punkter(Pattern moenster, long tick, int antall, double intensitet) → List<Vec3>`
  - `PatternMath.skalertAntall(int antall, double intensitet) → int`

**Viktig konvensjon** som Task 10 er avhengig av: alle returnerte vektorer er **forskyvninger relativt til spillerens føtter**, i lokalt rom der `+x` er høyre og `+z` er framover. Kun `FOTSPOR` er retningsavhengig og roteres av rendereren etter spillerens yaw. De øvrige er rotasjonssymmetriske, så rotasjon er unødvendig arbeid for dem.

- [ ] **Step 1: Skriv `Vec3` og `Pattern`**

Disse to har ingen logikk å teste og skrives derfor før testen.

`Vec3.java`:

```java
package no.blokk.cosmetics.effect;

/** Bukkit-fri forskyvning. Brukes av all geometri slik at den kan enhetstestes. */
public record Vec3(double x, double y, double z) {

    public double lengde() {
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** Lengde i horisontalplanet. Brukes til å verifisere radius i mønstre. */
    public double lengdeXZ() {
        return Math.sqrt(x * x + z * z);
    }
}
```

`Pattern.java`:

```java
package no.blokk.cosmetics.effect;

public enum Pattern {
    SIRKEL,
    SPIRAL,
    FOTSPOR,
    ORBIT,
    PULS,
    HELIX
}
```

- [ ] **Step 2: Slett røyktesten**

```powershell
Remove-Item "src\test\java\no\blokk\cosmetics\ByggSmokeTest.java"
```

- [ ] **Step 3: Skriv de feilende testene**

`src/test/java/no/blokk/cosmetics/effect/PatternMathTest.java`:

```java
package no.blokk.cosmetics.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PatternMathTest {

    private static final double DELTA = 1e-6;

    @Nested
    class SkalertAntall {

        @Test
        void fullIntensitetGirUendretAntall() {
            assertEquals(6, PatternMath.skalertAntall(6, 1.0));
        }

        @Test
        void combatIntensitetReduserer() {
            // 6 * 0.35 = 2.1 -> 2
            assertEquals(2, PatternMath.skalertAntall(6, 0.35));
        }

        @Test
        void gaarAldriTilNullNaarAntalletErPositivt() {
            // En dempet effekt skal bli mindre, ikke forsvinne.
            assertEquals(1, PatternMath.skalertAntall(1, 0.01));
        }

        @Test
        void nullInnGirNullUt() {
            assertEquals(0, PatternMath.skalertAntall(0, 1.0));
        }
    }

    @Nested
    class Sirkel {

        @Test
        void girRiktigAntallPunkter() {
            assertEquals(6, PatternMath.punkter(Pattern.SIRKEL, 0L, 6, 1.0).size());
        }

        @Test
        void allePunkterHarSammeRadius() {
            for (Vec3 p : PatternMath.punkter(Pattern.SIRKEL, 13L, 8, 1.0)) {
                assertEquals(0.6, p.lengdeXZ(), DELTA);
            }
        }

        @Test
        void liggerVedFoettene() {
            for (Vec3 p : PatternMath.punkter(Pattern.SIRKEL, 13L, 8, 1.0)) {
                assertEquals(0.1, p.y(), DELTA);
            }
        }

        @Test
        void roterer() {
            Vec3 tidlig = PatternMath.punkter(Pattern.SIRKEL, 0L, 4, 1.0).getFirst();
            Vec3 senere = PatternMath.punkter(Pattern.SIRKEL, 25L, 4, 1.0).getFirst();
            assertTrue(Math.abs(tidlig.x() - senere.x()) > DELTA,
                    "sirkelen skal rotere over tid");
        }
    }

    @Nested
    class Spiral {

        @Test
        void stigerJevnt() {
            List<Vec3> p = PatternMath.punkter(Pattern.SPIRAL, 0L, 6, 1.0);
            for (int i = 1; i < p.size(); i++) {
                assertTrue(p.get(i).y() > p.get(i - 1).y(),
                        "y skal stige monotont gjennom spiralen");
            }
        }

        @Test
        void holderSegInnenforHoeyden() {
            for (Vec3 p : PatternMath.punkter(Pattern.SPIRAL, 7L, 10, 1.0)) {
                assertTrue(p.y() >= 0.0 && p.y() <= 2.0, "y utenfor [0, 2]: " + p.y());
            }
        }

        @Test
        void harKonstantRadius() {
            for (Vec3 p : PatternMath.punkter(Pattern.SPIRAL, 7L, 10, 1.0)) {
                assertEquals(0.5, p.lengdeXZ(), DELTA);
            }
        }
    }

    @Nested
    class Fotspor {

        @Test
        void girAldriMerEnnToPunkter() {
            assertEquals(2, PatternMath.punkter(Pattern.FOTSPOR, 0L, 12, 1.0).size());
        }

        @Test
        void vekslerSide() {
            double foerst = PatternMath.punkter(Pattern.FOTSPOR, 0L, 1, 1.0).getFirst().x();
            double senere = PatternMath.punkter(Pattern.FOTSPOR, 5L, 1, 1.0).getFirst().x();
            assertTrue(foerst * senere < 0, "fotsporene skal veksle mellom venstre og høyre");
        }

        @Test
        void liggerPaaBakken() {
            for (Vec3 p : PatternMath.punkter(Pattern.FOTSPOR, 0L, 2, 1.0)) {
                assertTrue(p.y() < 0.2, "fotspor skal ligge lavt, var " + p.y());
            }
        }
    }

    @Nested
    class Orbit {

        @Test
        void girAldriMerEnnTrePunkter() {
            assertEquals(3, PatternMath.punkter(Pattern.ORBIT, 0L, 9, 1.0).size());
        }

        @Test
        void liggerVedOverkroppen() {
            for (Vec3 p : PatternMath.punkter(Pattern.ORBIT, 3L, 3, 1.0)) {
                assertEquals(1.0, p.y(), DELTA);
            }
        }
    }

    @Nested
    class Puls {

        @Test
        void allePunkterIEnRenderHarSammeRadius() {
            List<Vec3> p = PatternMath.punkter(Pattern.PULS, 11L, 8, 1.0);
            double radius = p.getFirst().lengdeXZ();
            for (Vec3 v : p) {
                assertEquals(radius, v.lengdeXZ(), DELTA);
            }
        }

        @Test
        void radiusHolderSegInnenforGrensene() {
            for (long tick = 0; tick < 100; tick++) {
                for (Vec3 p : PatternMath.punkter(Pattern.PULS, tick, 4, 1.0)) {
                    double r = p.lengdeXZ();
                    assertTrue(r >= 0.2 - DELTA && r <= 1.2 + DELTA, "radius " + r);
                }
            }
        }

        @Test
        void radiusVarierer() {
            double a = PatternMath.punkter(Pattern.PULS, 0L, 4, 1.0).getFirst().lengdeXZ();
            double b = PatternMath.punkter(Pattern.PULS, 25L, 4, 1.0).getFirst().lengdeXZ();
            assertTrue(Math.abs(a - b) > 0.1, "pulsen skal utvide og trekke seg sammen");
        }
    }

    @Nested
    class Helix {

        @Test
        void deToTraadeneErIMotfase() {
            List<Vec3> p = PatternMath.punkter(Pattern.HELIX, 0L, 8, 1.0);
            // Indeks 0 og 1 tilhører hver sin tråd på samme høyde.
            Vec3 a = p.get(0);
            Vec3 b = p.get(1);
            assertEquals(a.y(), b.y(), DELTA, "tråd-parene skal ligge på samme høyde");
            assertEquals(-a.x(), b.x(), DELTA, "trådene skal være π ute av fase");
            assertEquals(-a.z(), b.z(), DELTA, "trådene skal være π ute av fase");
        }

        @Test
        void holderSegInnenforHoeyden() {
            for (Vec3 p : PatternMath.punkter(Pattern.HELIX, 4L, 10, 1.0)) {
                assertTrue(p.y() >= 0.0 && p.y() <= 2.0, "y utenfor [0, 2]: " + p.y());
            }
        }
    }

    @Test
    void alleMoenstreTaalerAntallNull() {
        for (Pattern m : Pattern.values()) {
            assertTrue(PatternMath.punkter(m, 0L, 0, 1.0).isEmpty(),
                    m + " skal gi tom liste ved antall 0");
        }
    }

    @Test
    void alleMoenstreGirEndeligeTall() {
        for (Pattern m : Pattern.values()) {
            for (Vec3 p : PatternMath.punkter(m, 42L, 6, 1.0)) {
                assertFalse(Double.isNaN(p.x()) || Double.isNaN(p.y()) || Double.isNaN(p.z()),
                        m + " produserte NaN");
            }
        }
    }
}
```

- [ ] **Step 4: Kjør testene og bekreft at de feiler**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: kompileringsfeil, `PatternMath` finnes ikke.

- [ ] **Step 5: Skriv `PatternMath`**

`src/main/java/no/blokk/cosmetics/effect/PatternMath.java`:

```java
package no.blokk.cosmetics.effect;

import java.util.ArrayList;
import java.util.List;

/**
 * Geometrien bak ambient-mønstrene. Rene funksjoner uten tilstand, uten Bukkit.
 *
 * <p>Alle punkter er forskyvninger fra spillerens føtter i lokalt rom
 * ({@code +x} = høyre, {@code +z} = framover). Kun {@link Pattern#FOTSPOR} er
 * retningsavhengig og roteres av rendereren; resten er rotasjonssymmetriske.
 */
public final class PatternMath {

    private static final double SIRKEL_RADIUS = 0.6;
    private static final double SIRKEL_Y = 0.1;

    private static final double SPIRAL_RADIUS = 0.5;
    private static final double SPIRAL_HOEYDE = 2.0;
    private static final double SPIRAL_OMDREININGER = 2.0;

    private static final double FOTSPOR_SIDE = 0.22;
    private static final double FOTSPOR_Y = 0.05;
    private static final int FOTSPOR_MAKS = 2;
    /** Ticks mellom hvert sidebytte. Matcher standard render-intervall. */
    private static final long FOTSPOR_BYTTE_TICKS = 5L;

    private static final double ORBIT_RADIUS = 0.8;
    private static final double ORBIT_Y = 1.0;
    private static final double ORBIT_FART = 2.0;
    private static final int ORBIT_MAKS = 3;

    private static final double PULS_MIN = 0.2;
    private static final double PULS_MAKS = 1.2;
    private static final double PULS_Y = 0.1;

    private static final double HELIX_RADIUS = 0.45;
    private static final double HELIX_HOEYDE = 2.0;
    private static final double HELIX_OMDREININGER = 1.5;

    /** Ticks i én full syklus. Bestemmer hvor fort mønstrene roterer. */
    private static final double SYKLUS_TICKS = 100.0;

    private PatternMath() {
    }

    public static List<Vec3> punkter(Pattern moenster, long tick, int antall, double intensitet) {
        int n = skalertAntall(antall, intensitet);
        if (n <= 0) {
            return List.of();
        }
        double fase = (Math.floorMod(tick, (long) SYKLUS_TICKS) / SYKLUS_TICKS) * Math.TAU;
        return switch (moenster) {
            case SIRKEL -> sirkel(fase, n);
            case SPIRAL -> spiral(fase, n);
            case FOTSPOR -> fotspor(tick, n);
            case ORBIT -> orbit(fase, n);
            case PULS -> puls(fase, n);
            case HELIX -> helix(fase, n);
        };
    }

    /**
     * Skalerer antall punkter etter intensitet. En dempet effekt blir mindre,
     * men forsvinner aldri helt så lenge den var påslått.
     */
    public static int skalertAntall(int antall, double intensitet) {
        if (antall <= 0) {
            return 0;
        }
        if (intensitet >= 1.0) {
            return antall;
        }
        return Math.max(1, (int) Math.round(antall * intensitet));
    }

    private static List<Vec3> sirkel(double fase, int n) {
        List<Vec3> ut = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double a = fase + Math.TAU * i / n;
            ut.add(new Vec3(Math.cos(a) * SIRKEL_RADIUS, SIRKEL_Y, Math.sin(a) * SIRKEL_RADIUS));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> spiral(double fase, int n) {
        List<Vec3> ut = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double t = (i + 1.0) / n;
            double a = fase + t * Math.TAU * SPIRAL_OMDREININGER;
            ut.add(new Vec3(
                    Math.cos(a) * SPIRAL_RADIUS,
                    t * SPIRAL_HOEYDE,
                    Math.sin(a) * SPIRAL_RADIUS));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> fotspor(long tick, int n) {
        int begrenset = Math.min(n, FOTSPOR_MAKS);
        boolean hoeyre = Math.floorMod(tick / FOTSPOR_BYTTE_TICKS, 2L) == 0L;
        List<Vec3> ut = new ArrayList<>(begrenset);
        for (int i = 0; i < begrenset; i++) {
            double side = (hoeyre ? 1.0 : -1.0) * FOTSPOR_SIDE;
            // Andre punkt legges litt bak det første, som et slep etter foten.
            ut.add(new Vec3(side, FOTSPOR_Y, -0.15 * i));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> orbit(double fase, int n) {
        int begrenset = Math.min(n, ORBIT_MAKS);
        List<Vec3> ut = new ArrayList<>(begrenset);
        for (int i = 0; i < begrenset; i++) {
            double a = fase * ORBIT_FART + Math.TAU * i / begrenset;
            ut.add(new Vec3(Math.cos(a) * ORBIT_RADIUS, ORBIT_Y, Math.sin(a) * ORBIT_RADIUS));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> puls(double fase, int n) {
        double svingning = (Math.sin(fase) + 1.0) / 2.0;
        double radius = PULS_MIN + svingning * (PULS_MAKS - PULS_MIN);
        List<Vec3> ut = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double a = Math.TAU * i / n;
            ut.add(new Vec3(Math.cos(a) * radius, PULS_Y, Math.sin(a) * radius));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> helix(double fase, int n) {
        List<Vec3> ut = new ArrayList<>(n);
        int par = Math.max(1, n / 2);
        for (int i = 0; i < n; i++) {
            int traad = i % 2;
            double t = (i / 2 + 1.0) / par;
            double a = fase + t * Math.TAU * HELIX_OMDREININGER + traad * Math.PI;
            ut.add(new Vec3(
                    Math.cos(a) * HELIX_RADIUS,
                    Math.min(t, 1.0) * HELIX_HOEYDE,
                    Math.sin(a) * HELIX_RADIUS));
        }
        return List.copyOf(ut);
    }
}
```

- [ ] **Step 6: Kjør testene og bekreft at de passerer**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: alle tester i `PatternMathTest` grønne.

- [ ] **Step 7: Commit**

```bash
git add -A
git commit -m "Legg til moenster-geometri for de seks ambient-moenstrene"
```

---

### Task 3: Cooldowns og partikkelbudsjett

Leveranse: de to mekanismene som hindrer at pluginen kan overbelaste serveren, begge Bukkit-frie og fullt testet.

Spec § 6.3 og § 7. `CooldownTracker` dekker både combat-taggen og treff-cooldownen — de har identisk form, og to klasser ville vært samme kode to ganger. Spec omtaler den som `CombatTagService`; her realiseres den som én gjenbrukbar klasse med to instanser.

Begge klassene tar en `LongSupplier` som klokke. Uten det kan ikke tidsavhengig oppførsel testes uten å sove, og tester som sover er tester folk slår av.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/combat/CooldownTracker.java`
- Create: `src/main/java/no/blokk/cosmetics/render/ParticleBudget.java`
- Test: `src/test/java/no/blokk/cosmetics/combat/CooldownTrackerTest.java`
- Test: `src/test/java/no/blokk/cosmetics/render/ParticleBudgetTest.java`

**Interfaces:**
- Consumes: ingenting
- Produces:
  - `new CooldownTracker(long varighetMillis, LongSupplier klokke)`
  - `boolean CooldownTracker.proevBruk(UUID id)` — true og starter cooldown hvis ledig
  - `void CooldownTracker.forny(UUID id)` — setter/forlenger uten å spørre
  - `boolean CooldownTracker.erAktiv(UUID id)`
  - `void CooldownTracker.glem(UUID id)`, `void CooldownTracker.ryddUtloepte()`
  - `new ParticleBudget(int perSekund, LongSupplier klokke)`
  - `int ParticleBudget.tillat(UUID id, int oensket)` — returnerer innvilget antall
  - `void ParticleBudget.glem(UUID id)`

- [ ] **Step 1: Skriv de feilende testene for `CooldownTracker`**

`src/test/java/no/blokk/cosmetics/combat/CooldownTrackerTest.java`:

```java
package no.blokk.cosmetics.combat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CooldownTrackerTest {

    private final AtomicLong klokke = new AtomicLong(1_000L);
    private final UUID spiller = UUID.randomUUID();
    private final UUID annen = UUID.randomUUID();

    private CooldownTracker tracker(long varighet) {
        return new CooldownTracker(varighet, klokke::get);
    }

    @Test
    void foersteBrukTillates() {
        assertTrue(tracker(120L).proevBruk(spiller));
    }

    @Test
    void andreBrukInnenforVinduetAvvises() {
        CooldownTracker t = tracker(120L);
        t.proevBruk(spiller);
        klokke.addAndGet(50L);
        assertFalse(t.proevBruk(spiller), "høy CPS skal ikke slippe gjennom");
    }

    @Test
    void brukTillatesIgjenEtterVinduet() {
        CooldownTracker t = tracker(120L);
        t.proevBruk(spiller);
        klokke.addAndGet(121L);
        assertTrue(t.proevBruk(spiller));
    }

    @Test
    void spillereErUavhengige() {
        CooldownTracker t = tracker(120L);
        t.proevBruk(spiller);
        assertTrue(t.proevBruk(annen), "en spillers cooldown skal ikke ramme andre");
    }

    @Test
    void fornyStarterVinduetPaaNytt() {
        CooldownTracker t = tracker(10_000L);
        t.forny(spiller);
        klokke.addAndGet(9_000L);
        t.forny(spiller);
        klokke.addAndGet(2_000L);
        assertTrue(t.erAktiv(spiller), "ny skade skal forlenge combat-taggen");
    }

    @Test
    void erAktivBlirFalskEtterUtloep() {
        CooldownTracker t = tracker(10_000L);
        t.forny(spiller);
        klokke.addAndGet(10_001L);
        assertFalse(t.erAktiv(spiller));
    }

    @Test
    void erAktivErFalskForUkjentSpiller() {
        assertFalse(tracker(10_000L).erAktiv(spiller));
    }

    @Test
    void glemFjernerTilstand() {
        CooldownTracker t = tracker(10_000L);
        t.forny(spiller);
        t.glem(spiller);
        assertFalse(t.erAktiv(spiller));
    }

    @Test
    void ryddUtloepteFjernerBareUtloepte() {
        CooldownTracker t = tracker(1_000L);
        t.forny(spiller);
        klokke.addAndGet(1_500L);
        t.forny(annen);
        t.ryddUtloepte();
        assertFalse(t.erAktiv(spiller));
        assertTrue(t.erAktiv(annen));
        assertEquals(1, t.stoerrelse());
    }
}
```

Merk: siste test bruker `assertEquals` og `stoerrelse()`. Legg til importen `static org.junit.jupiter.api.Assertions.assertEquals;` øverst, og eksponer `int stoerrelse()` på klassen — den finnes for at testen skal kunne bevise at ryddingen faktisk frigjør minne, ikke bare skjuler oppføringer.

- [ ] **Step 2: Skriv de feilende testene for `ParticleBudget`**

`src/test/java/no/blokk/cosmetics/render/ParticleBudgetTest.java`:

```java
package no.blokk.cosmetics.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ParticleBudgetTest {

    private final AtomicLong klokke = new AtomicLong(0L);
    private final UUID spiller = UUID.randomUUID();
    private final UUID annen = UUID.randomUUID();

    private ParticleBudget budsjett(int perSekund) {
        return new ParticleBudget(perSekund, klokke::get);
    }

    @Test
    void nySpillerFaarHeleForespoerselen() {
        assertEquals(6, budsjett(80).tillat(spiller, 6));
    }

    @Test
    void kapperVedTaket() {
        ParticleBudget b = budsjett(10);
        assertEquals(10, b.tillat(spiller, 25), "kan ikke gi mer enn kapasiteten");
    }

    @Test
    void toemmesVedGjentattBruk() {
        ParticleBudget b = budsjett(10);
        b.tillat(spiller, 10);
        assertEquals(0, b.tillat(spiller, 5), "bøtta er tom innenfor samme sekund");
    }

    @Test
    void fyllesPaaOverTid() {
        ParticleBudget b = budsjett(10);
        b.tillat(spiller, 10);
        klokke.addAndGet(500L);
        assertEquals(5, b.tillat(spiller, 10), "et halvt sekund gir halv kapasitet");
    }

    @Test
    void fyllesAldriOverKapasitet() {
        ParticleBudget b = budsjett(10);
        klokke.addAndGet(60_000L);
        assertEquals(10, b.tillat(spiller, 50), "et minutt uten bruk gir ikke et minutts lager");
    }

    @Test
    void spillereErUavhengige() {
        ParticleBudget b = budsjett(10);
        b.tillat(spiller, 10);
        assertEquals(10, b.tillat(annen, 10), "en spillers forbruk skal ikke ramme andre");
    }

    @Test
    void nullForespoerselGirNull() {
        assertEquals(0, budsjett(80).tillat(spiller, 0));
    }

    @Test
    void negativForespoerselGirNull() {
        assertEquals(0, budsjett(80).tillat(spiller, -5));
    }

    @Test
    void glemFrigjoerTilstand() {
        ParticleBudget b = budsjett(10);
        b.tillat(spiller, 10);
        b.glem(spiller);
        assertEquals(10, b.tillat(spiller, 10), "etter quit skal spilleren starte på nytt");
    }

    @Test
    void realistiskAmbientBrukTreffserAldriTaket() {
        // 6 punkter hvert 5. tick = 24 punkter per sekund mot et tak på 80.
        ParticleBudget b = budsjett(80);
        int totalt = 0;
        for (int i = 0; i < 40; i++) {
            totalt += b.tillat(spiller, 6);
            klokke.addAndGet(250L);
        }
        assertTrue(totalt >= 240, "normal ambient-bruk skal ikke bli strupet, fikk " + totalt);
    }
}
```

- [ ] **Step 3: Kjør testene og bekreft at de feiler**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: kompileringsfeil, klassene finnes ikke.

- [ ] **Step 4: Skriv `CooldownTracker`**

`src/main/java/no/blokk/cosmetics/combat/CooldownTracker.java`:

```java
package no.blokk.cosmetics.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Sporer per-spiller cooldowns basert på veggklokke.
 *
 * <p>Brukes til to ting: combat-taggen som demper ambient-effekter, og
 * cooldownen som hindrer at høy CPS spammer treffeffekter. Formen er den
 * samme, så det er én klasse med to instanser.
 *
 * <p>Klokka injiseres slik at tidsavhengig oppførsel kan testes uten å sove.
 * Kun trådsikker for bruk fra hovedtråden, som er der alle kallere er.
 */
public final class CooldownTracker {

    private final long varighetMillis;
    private final LongSupplier klokke;
    private final Map<UUID, Long> utloeper = new HashMap<>();

    public CooldownTracker(long varighetMillis, LongSupplier klokke) {
        this.varighetMillis = varighetMillis;
        this.klokke = klokke;
    }

    /** Returnerer true og starter en ny cooldown hvis spilleren ikke er sperret. */
    public boolean proevBruk(UUID id) {
        if (erAktiv(id)) {
            return false;
        }
        forny(id);
        return true;
    }

    /** Setter eller forlenger cooldownen uten å spørre om lov. */
    public void forny(UUID id) {
        utloeper.put(id, klokke.getAsLong() + varighetMillis);
    }

    public boolean erAktiv(UUID id) {
        Long slutt = utloeper.get(id);
        return slutt != null && klokke.getAsLong() < slutt;
    }

    public void glem(UUID id) {
        utloeper.remove(id);
    }

    /** Fjerner utløpte oppføringer. Kalles periodisk så kartet ikke vokser i det uendelige. */
    public void ryddUtloepte() {
        long naa = klokke.getAsLong();
        utloeper.values().removeIf(slutt -> naa >= slutt);
    }

    /** Antall oppføringer som fortsatt holdes i minnet. Finnes for testbarhet. */
    public int stoerrelse() {
        return utloeper.size();
    }
}
```

- [ ] **Step 5: Skriv `ParticleBudget`**

`src/main/java/no/blokk/cosmetics/render/ParticleBudget.java`:

```java
package no.blokk.cosmetics.render;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Token bucket per spiller. Taket gjelder antall <em>genererte punkter</em> per
 * kilde-spiller per sekund, uavhengig av hvor mange som ser dem — seer-antallet
 * begrenses separat av {@code max-viewers-per-effect}.
 *
 * <p>Gjelder kun ambient. Treff har sin egen cooldown og død er sjelden nok i
 * seg selv; hadde de delt bøtte med ambient, kunne en travel ambient-effekt
 * sultet ut dødseffekten akkurat i sekundet den skulle vises.
 */
public final class ParticleBudget {

    private final int perSekund;
    private final LongSupplier klokke;
    private final Map<UUID, Boette> boetter = new HashMap<>();

    public ParticleBudget(int perSekund, LongSupplier klokke) {
        this.perSekund = Math.max(0, perSekund);
        this.klokke = klokke;
    }

    /** Returnerer hvor mange av de ønskede punktene som kan tegnes nå. */
    public int tillat(UUID id, int oensket) {
        if (oensket <= 0 || perSekund <= 0) {
            return 0;
        }
        long naa = klokke.getAsLong();
        Boette b = boetter.computeIfAbsent(id, ignorert -> new Boette(perSekund, naa));
        b.fyllPaa(naa, perSekund);

        int innvilget = (int) Math.min(oensket, Math.floor(b.tokens));
        b.tokens -= innvilget;
        return innvilget;
    }

    public void glem(UUID id) {
        boetter.remove(id);
    }

    private static final class Boette {
        private double tokens;
        private long sistFylt;

        private Boette(double tokens, long naa) {
            this.tokens = tokens;
            this.sistFylt = naa;
        }

        private void fyllPaa(long naa, int perSekund) {
            long gaatt = naa - sistFylt;
            if (gaatt <= 0) {
                return;
            }
            tokens = Math.min(perSekund, tokens + (gaatt / 1000.0) * perSekund);
            sistFylt = naa;
        }
    }
}
```

- [ ] **Step 6: Kjør testene og bekreft at de passerer**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: alle tester i begge klasser grønne.

- [ ] **Step 7: Commit**

```bash
git add -A
git commit -m "Legg til cooldown-sporing og partikkelbudsjett"
```

---

### Task 4: Farger og burst-geometri

Leveranse: hex- og regnbuefarger, samt geometrien for treff- og dødseffekter. Fortsatt Bukkit-fritt.

Spec § 5.1 og § 5.3.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/effect/ColorUtil.java`
- Create: `src/main/java/no/blokk/cosmetics/effect/BurstShape.java`
- Create: `src/main/java/no/blokk/cosmetics/effect/BurstGeometry.java`
- Test: `src/test/java/no/blokk/cosmetics/effect/ColorUtilTest.java`
- Test: `src/test/java/no/blokk/cosmetics/effect/BurstGeometryTest.java`

**Interfaces:**
- Consumes: `Vec3` fra Task 2
- Produces:
  - `int ColorUtil.fraHex(String hex)` — kaster `IllegalArgumentException` ved ugyldig verdi
  - `int ColorUtil.regnbue(double fase)` — RGB pakket som `0xRRGGBB`
  - `enum BurstShape { PUNKT, RING, KULE, SOEYLE }`
  - `List<Vec3> BurstGeometry.punkter(BurstShape form, int antall, double radius, RandomGenerator tilfeldig)`

- [ ] **Step 1: Skriv de feilende testene for `ColorUtil`**

`src/test/java/no/blokk/cosmetics/effect/ColorUtilTest.java`:

```java
package no.blokk.cosmetics.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ColorUtilTest {

    @Test
    void leserHexMedFirkant() {
        assertEquals(0x39FF14, ColorUtil.fraHex("#39FF14"));
    }

    @Test
    void leserHexUtenFirkant() {
        assertEquals(0x39FF14, ColorUtil.fraHex("39FF14"));
    }

    @Test
    void erUfoelsomForStoreOgSmaaBokstaver() {
        assertEquals(ColorUtil.fraHex("#abcdef"), ColorUtil.fraHex("#ABCDEF"));
    }

    @Test
    void leserSvartOgHvitt() {
        assertEquals(0x000000, ColorUtil.fraHex("#000000"));
        assertEquals(0xFFFFFF, ColorUtil.fraHex("#FFFFFF"));
    }

    @Test
    void avviserForKortHex() {
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.fraHex("#FFF"));
    }

    @Test
    void avviserSoeppel() {
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.fraHex("#ZZZZZZ"));
    }

    @Test
    void avviserTom() {
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.fraHex(""));
    }

    @Test
    void avviserNull() {
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.fraHex(null));
    }

    @Test
    void regnbueStarterPaaRoedt() {
        assertEquals(0xFF0000, ColorUtil.regnbue(0.0));
    }

    @Test
    void regnbueTreffserGroenntPaaEnTredel() {
        assertEquals(0x00FF00, ColorUtil.regnbue(Math.TAU / 3.0));
    }

    @Test
    void regnbueTreffserBlaattPaaToTredeler() {
        assertEquals(0x0000FF, ColorUtil.regnbue(2.0 * Math.TAU / 3.0));
    }

    @Test
    void regnbueGaarRundt() {
        assertEquals(ColorUtil.regnbue(0.3), ColorUtil.regnbue(0.3 + Math.TAU));
    }

    @Test
    void regnbueTaalerNegativFase() {
        int farge = ColorUtil.regnbue(-1.0);
        assertTrue(farge >= 0 && farge <= 0xFFFFFF, "fargen skal være innenfor RGB");
    }
}
```

- [ ] **Step 2: Skriv de feilende testene for `BurstGeometry`**

`src/test/java/no/blokk/cosmetics/effect/BurstGeometryTest.java`:

```java
package no.blokk.cosmetics.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

class BurstGeometryTest {

    private static final double DELTA = 1e-6;

    private RandomGenerator fast() {
        return new Random(42L);
    }

    @Test
    void alleFormerGirBedtOmAntall() {
        for (BurstShape form : BurstShape.values()) {
            assertEquals(20, BurstGeometry.punkter(form, 20, 1.5, fast()).size(),
                    form + " ga feil antall punkter");
        }
    }

    @Test
    void alleFormerTaalerAntallNull() {
        for (BurstShape form : BurstShape.values()) {
            assertTrue(BurstGeometry.punkter(form, 0, 1.5, fast()).isEmpty());
        }
    }

    @Test
    void punktLiggerInnenforRadien() {
        for (Vec3 p : BurstGeometry.punkter(BurstShape.PUNKT, 200, 1.5, fast())) {
            assertTrue(p.lengde() <= 1.5 + DELTA, "punkt utenfor radius: " + p.lengde());
        }
    }

    @Test
    void ringLiggerPaaRadien() {
        for (Vec3 p : BurstGeometry.punkter(BurstShape.RING, 24, 1.5, fast())) {
            assertEquals(1.5, p.lengdeXZ(), DELTA);
        }
    }

    @Test
    void ringErFlat() {
        for (Vec3 p : BurstGeometry.punkter(BurstShape.RING, 24, 1.5, fast())) {
            assertEquals(0.0, p.y(), DELTA);
        }
    }

    @Test
    void kuleLiggerPaaOverflaten() {
        for (Vec3 p : BurstGeometry.punkter(BurstShape.KULE, 50, 1.5, fast())) {
            assertEquals(1.5, p.lengde(), 1e-3);
        }
    }

    @Test
    void soeyleStigerOgHolderSegSmal() {
        List<Vec3> p = BurstGeometry.punkter(BurstShape.SOEYLE, 20, 1.5, fast());
        for (int i = 1; i < p.size(); i++) {
            assertTrue(p.get(i).y() >= p.get(i - 1).y(), "søylen skal stige");
        }
        for (Vec3 v : p) {
            assertTrue(v.lengdeXZ() <= 1.5 * 0.3 + DELTA, "søylen skal være smal");
            assertTrue(v.y() <= 1.5 * 2.0 + DELTA, "søylen skal ikke vokse forbi høyden");
        }
    }

    @Test
    void erDeterministiskMedSammeFroe() {
        assertEquals(
                BurstGeometry.punkter(BurstShape.PUNKT, 10, 1.0, new Random(7L)),
                BurstGeometry.punkter(BurstShape.PUNKT, 10, 1.0, new Random(7L)));
    }

    @Test
    void radiusNullKollapserTilOrigo() {
        for (BurstShape form : BurstShape.values()) {
            for (Vec3 p : BurstGeometry.punkter(form, 5, 0.0, fast())) {
                assertEquals(0.0, p.lengde(), DELTA, form + " skal kollapse ved radius 0");
            }
        }
    }
}
```

- [ ] **Step 3: Kjør testene og bekreft at de feiler**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: kompileringsfeil, klassene finnes ikke.

- [ ] **Step 4: Skriv `ColorUtil`**

`src/main/java/no/blokk/cosmetics/effect/ColorUtil.java`:

```java
package no.blokk.cosmetics.effect;

/** Fargeberegning uten Bukkit-typer, slik at den kan enhetstestes. */
public final class ColorUtil {

    private ColorUtil() {
    }

    /**
     * Leser en sekssifret hex-farge, med eller uten ledende {@code #}.
     *
     * @throws IllegalArgumentException hvis verdien ikke er gyldig
     */
    public static int fraHex(String hex) {
        if (hex == null) {
            throw new IllegalArgumentException("farge kan ikke være null");
        }
        String reint = hex.startsWith("#") ? hex.substring(1) : hex;
        if (reint.length() != 6) {
            throw new IllegalArgumentException(
                    "farge må være seks hex-siffer, fikk '" + hex + "'");
        }
        try {
            return Integer.parseInt(reint, 16);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ugyldig hex-farge '" + hex + "'", e);
        }
    }

    /**
     * Regnbuefarge for en gitt mønsterfase. Fordi fargen følger fasen, roterer
     * regnbuen jevnt med effekten i stedet for å flimre tilfeldig.
     *
     * @param fase vinkel i radianer; tåler negative verdier og verdier over 2π
     */
    public static int regnbue(double fase) {
        double andel = Math.floorMod((long) Math.round(fase * 1_000_000L), 
                (long) Math.round(Math.TAU * 1_000_000L)) / (Math.TAU * 1_000_000.0);
        return fraHsv(andel);
    }

    /** HSV med full metning og lysstyrke, hue som andel av sirkelen [0, 1). */
    private static int fraHsv(double hue) {
        double h = hue * 6.0;
        int sektor = (int) Math.floor(h) % 6;
        double rest = h - Math.floor(h);

        int hoey = 255;
        int stigende = (int) Math.round(rest * 255.0);
        int synkende = 255 - stigende;

        return switch (sektor) {
            case 0 -> pakk(hoey, stigende, 0);
            case 1 -> pakk(synkende, hoey, 0);
            case 2 -> pakk(0, hoey, stigende);
            case 3 -> pakk(0, synkende, hoey);
            case 4 -> pakk(stigende, 0, hoey);
            default -> pakk(hoey, 0, synkende);
        };
    }

    private static int pakk(int r, int g, int b) {
        return (r << 16) | (g << 8) | b;
    }
}
```

- [ ] **Step 5: Skriv `BurstShape` og `BurstGeometry`**

`src/main/java/no/blokk/cosmetics/effect/BurstShape.java`:

```java
package no.blokk.cosmetics.effect;

public enum BurstShape {
    PUNKT,
    RING,
    KULE,
    SOEYLE
}
```

`src/main/java/no/blokk/cosmetics/effect/BurstGeometry.java`:

```java
package no.blokk.cosmetics.effect;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Geometrien bak treff- og dødseffekter. Punktene er forskyvninger fra
 * effektens origo. Bukkit-fri og dermed enhetstestbar.
 */
public final class BurstGeometry {

    /** Hvor smal en søyle er i forhold til radien. */
    private static final double SOEYLE_BREDDE = 0.3;
    /** Hvor høy en søyle er i forhold til radien. */
    private static final double SOEYLE_HOEYDE = 2.0;

    private BurstGeometry() {
    }

    public static List<Vec3> punkter(BurstShape form, int antall, double radius,
                                     RandomGenerator tilfeldig) {
        if (antall <= 0) {
            return List.of();
        }
        return switch (form) {
            case PUNKT -> punkt(antall, radius, tilfeldig);
            case RING -> ring(antall, radius);
            case KULE -> kule(antall, radius);
            case SOEYLE -> soeyle(antall, radius, tilfeldig);
        };
    }

    /** Jevnt fordelt inne i en kule. Kubikkroten hindrer klumping i sentrum. */
    private static List<Vec3> punkt(int antall, double radius, RandomGenerator tilfeldig) {
        List<Vec3> ut = new ArrayList<>(antall);
        for (int i = 0; i < antall; i++) {
            double u = tilfeldig.nextDouble();
            double r = radius * Math.cbrt(u);
            double theta = tilfeldig.nextDouble() * Math.TAU;
            double kosPhi = 2.0 * tilfeldig.nextDouble() - 1.0;
            double sinPhi = Math.sqrt(Math.max(0.0, 1.0 - kosPhi * kosPhi));
            ut.add(new Vec3(
                    r * sinPhi * Math.cos(theta),
                    r * kosPhi,
                    r * sinPhi * Math.sin(theta)));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> ring(int antall, double radius) {
        List<Vec3> ut = new ArrayList<>(antall);
        for (int i = 0; i < antall; i++) {
            double a = Math.TAU * i / antall;
            ut.add(new Vec3(Math.cos(a) * radius, 0.0, Math.sin(a) * radius));
        }
        return List.copyOf(ut);
    }

    /**
     * Fibonacci-kule: jevnt fordelte punkter på overflaten uten klumping ved
     * polene, som en naiv lengde-/breddegrad-løkke ville gitt.
     */
    private static List<Vec3> kule(int antall, double radius) {
        List<Vec3> ut = new ArrayList<>(antall);
        double gyldenVinkel = Math.PI * (3.0 - Math.sqrt(5.0));
        for (int i = 0; i < antall; i++) {
            double y = antall == 1 ? 0.0 : 1.0 - (2.0 * i) / (antall - 1.0);
            double r = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double a = gyldenVinkel * i;
            ut.add(new Vec3(
                    Math.cos(a) * r * radius,
                    y * radius,
                    Math.sin(a) * r * radius));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> soeyle(int antall, double radius, RandomGenerator tilfeldig) {
        List<Vec3> ut = new ArrayList<>(antall);
        double bredde = radius * SOEYLE_BREDDE;
        double hoeyde = radius * SOEYLE_HOEYDE;
        for (int i = 0; i < antall; i++) {
            double t = antall == 1 ? 0.0 : (double) i / (antall - 1.0);
            double a = tilfeldig.nextDouble() * Math.TAU;
            double r = bredde * Math.sqrt(tilfeldig.nextDouble());
            ut.add(new Vec3(Math.cos(a) * r, t * hoeyde, Math.sin(a) * r));
        }
        return List.copyOf(ut);
    }
}
```

- [ ] **Step 6: Kjør testene og bekreft at de passerer**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: alle tester grønne.

Feiler `radiusNullKollapserTilOrigo` for `SOEYLE`, er det fordi høyden også skaleres av radien — det er tilsiktet, og testen skal passere. Feiler den, sjekk at `hoeyde` bruker `radius * SOEYLE_HOEYDE` og ikke en fast verdi.

- [ ] **Step 7: Commit**

```bash
git add -A
git commit -m "Legg til fargeberegning og burst-geometri"
```

---

### Task 5: Katalogdefinisjoner og YAML-lasting

Leveranse: `cosmetics.yml` kan leses til rene datadefinisjoner, der én ødelagt oppføring aldri velter resten.

Dette er grensen som gjør datamodellen testbar: laster produserer **definisjoner** (ren data), ikke ferdige effekter. Bukkit-typene bygges først i Task 9. Uten dette skillet ville hver test av katalogen krevd en kjørende server.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/api/CosmeticType.java`
- Create: `src/main/java/no/blokk/cosmetics/api/Rarity.java`
- Create: `src/main/java/no/blokk/cosmetics/config/PartikkelDefinisjon.java`
- Create: `src/main/java/no/blokk/cosmetics/config/EffectDefinition.java`
- Create: `src/main/java/no/blokk/cosmetics/config/CosmeticLoader.java`
- Test: `src/test/java/no/blokk/cosmetics/config/CosmeticLoaderTest.java`

**Interfaces:**
- Consumes: `Pattern` (Task 2), `BurstShape` (Task 4)
- Produces:
  - `enum CosmeticType { AMBIENT, HIT, DEATH }`
  - `enum Rarity { VANLIG, SJELDEN, EPISK, LEGENDARISK }`
  - `record PartikkelDefinisjon(String partikkel, String farge, String tilFarge, double stoerrelse, String materiale, int antallPerPunkt, double offsetX, double offsetY, double offsetZ, double fart)`
  - `record EffectDefinition(String id, CosmeticType type, Rarity rarity, String navn, String ikon, Pattern moenster, BurstShape form, int antall, double radius, String lyd, PartikkelDefinisjon partikkel)`
  - `record CosmeticLoader.Resultat(List<EffectDefinition> definisjoner, List<String> feil)`
  - `static Resultat CosmeticLoader.last(ConfigurationSection rot)`

`moenster` er satt og `form` er `null` for AMBIENT; motsatt for HIT og DEATH. `radius` og `lyd` brukes kun av HIT og DEATH.

- [ ] **Step 1: Skriv enumene og recordene**

Disse har ingen logikk å teste og skrives før testen.

`src/main/java/no/blokk/cosmetics/api/CosmeticType.java`:

```java
package no.blokk.cosmetics.api;

public enum CosmeticType {
    AMBIENT,
    HIT,
    DEATH
}
```

`src/main/java/no/blokk/cosmetics/api/Rarity.java`:

```java
package no.blokk.cosmetics.api;

/**
 * Sjeldenhetsnivåene. Visningsnavn og farge ligger i messages.yml, ikke her —
 * enumet skal ikke måtte endres for å bytte en farge.
 */
public enum Rarity {
    VANLIG,
    SJELDEN,
    EPISK,
    LEGENDARISK
}
```

`src/main/java/no/blokk/cosmetics/config/PartikkelDefinisjon.java`:

```java
package no.blokk.cosmetics.config;

/**
 * Ren beskrivelse av en partikkel, uten Bukkit-typer. Navnene valideres mot
 * Bukkit først i EffectFactory, slik at lasteren kan testes uten server.
 *
 * @param farge sekssifret hex, {@code "rainbow"}, eller null
 */
public record PartikkelDefinisjon(
        String partikkel,
        String farge,
        String tilFarge,
        double stoerrelse,
        String materiale,
        int antallPerPunkt,
        double offsetX,
        double offsetY,
        double offsetZ,
        double fart) {
}
```

`src/main/java/no/blokk/cosmetics/config/EffectDefinition.java`:

```java
package no.blokk.cosmetics.config;

import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.Rarity;
import no.blokk.cosmetics.effect.BurstShape;
import no.blokk.cosmetics.effect.Pattern;

/**
 * En kosmetikk slik den står i cosmetics.yml.
 *
 * <p>{@code moenster} er satt og {@code form} er null for AMBIENT; motsatt for
 * HIT og DEATH. {@code radius} og {@code lyd} brukes kun av HIT og DEATH.
 */
public record EffectDefinition(
        String id,
        CosmeticType type,
        Rarity rarity,
        String navn,
        String ikon,
        Pattern moenster,
        BurstShape form,
        int antall,
        double radius,
        String lyd,
        PartikkelDefinisjon partikkel) {
}
```

- [ ] **Step 2: Skriv de feilende testene**

`src/test/java/no/blokk/cosmetics/config/CosmeticLoaderTest.java`:

```java
package no.blokk.cosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.Rarity;
import no.blokk.cosmetics.effect.BurstShape;
import no.blokk.cosmetics.effect.Pattern;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class CosmeticLoaderTest {

    private CosmeticLoader.Resultat last(String yaml) {
        YamlConfiguration cfg = new YamlConfiguration();
        try {
            cfg.loadFromString(yaml);
        } catch (InvalidConfigurationException e) {
            throw new AssertionError("testens YAML var ugyldig", e);
        }
        return CosmeticLoader.last(cfg);
    }

    private EffectDefinition finn(CosmeticLoader.Resultat r, String id) {
        return r.definisjoner().stream()
                .filter(d -> d.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new AssertionError("fant ikke " + id));
    }

    @Test
    void leserEnAmbientKosmetikk() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  smaragd_spiral:
                    navn: "<green>Smaragdspiral"
                    rarity: SJELDEN
                    ikon: EMERALD
                    monster: SPIRAL
                    punkter: 6
                    partikkel:
                      particle: DUST
                      color: "#39FF14"
                      size: 0.8
                """);

        assertTrue(r.feil().isEmpty(), "uventede feil: " + r.feil());
        EffectDefinition d = finn(r, "smaragd_spiral");
        assertEquals(CosmeticType.AMBIENT, d.type());
        assertEquals(Rarity.SJELDEN, d.rarity());
        assertEquals("<green>Smaragdspiral", d.navn());
        assertEquals("EMERALD", d.ikon());
        assertEquals(Pattern.SPIRAL, d.moenster());
        assertNull(d.form(), "ambient skal ikke ha burst-form");
        assertEquals(6, d.antall());
        assertEquals("DUST", d.partikkel().partikkel());
        assertEquals("#39FF14", d.partikkel().farge());
        assertEquals(0.8, d.partikkel().stoerrelse(), 1e-9);
    }

    @Test
    void leserEnDoedseffekt() {
        CosmeticLoader.Resultat r = last("""
                death:
                  blodmaane:
                    navn: "<dark_red>Blodmåne"
                    rarity: LEGENDARISK
                    ikon: REDSTONE_BLOCK
                    form: KULE
                    antall: 40
                    radius: 1.6
                    lyd: ENTITY_WITHER_SPAWN
                    partikkel:
                      particle: DUST
                      color: "#8B0000"
                      size: 1.4
                """);

        assertTrue(r.feil().isEmpty(), "uventede feil: " + r.feil());
        EffectDefinition d = finn(r, "blodmaane");
        assertEquals(CosmeticType.DEATH, d.type());
        assertEquals(BurstShape.KULE, d.form());
        assertNull(d.moenster(), "burst skal ikke ha ambient-mønster");
        assertEquals(40, d.antall());
        assertEquals(1.6, d.radius(), 1e-9);
        assertEquals("ENTITY_WITHER_SPAWN", d.lyd());
    }

    @Test
    void leserEnTreffeffekt() {
        CosmeticLoader.Resultat r = last("""
                hit:
                  hit_blod:
                    navn: "<red>Blod"
                    rarity: VANLIG
                    ikon: REDSTONE
                    form: PUNKT
                    antall: 10
                    radius: 0.5
                    partikkel:
                      particle: DUST
                      color: "#AA0000"
                """);

        assertTrue(r.feil().isEmpty(), "uventede feil: " + r.feil());
        EffectDefinition d = finn(r, "hit_blod");
        assertEquals(CosmeticType.HIT, d.type());
        assertNull(d.lyd(), "lyd er valgfri");
    }

    @Test
    void bruklerStandardverdierNaarValgfrieFelterMangler() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  enkel:
                    navn: "Enkel"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                """);

        assertTrue(r.feil().isEmpty(), "uventede feil: " + r.feil());
        EffectDefinition d = finn(r, "enkel");
        assertEquals(6, d.antall(), "standard antall punkter");
        assertEquals(1, d.partikkel().antallPerPunkt());
        assertEquals(1.0, d.partikkel().stoerrelse(), 1e-9);
        assertEquals(0.0, d.partikkel().fart(), 1e-9);
        assertNull(d.partikkel().farge());
    }

    @Test
    void enOedelagtOppfoeringStopperIkkeResten() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  god:
                    navn: "God"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                  daarlig:
                    navn: "Dårlig"
                    rarity: VANLIG
                    ikon: STONE
                    monster: BANANSPIRAL
                    partikkel:
                      particle: FLAME
                """);

        assertEquals(1, r.definisjoner().size(), "den gode skal fortsatt lastes");
        assertEquals(1, r.feil().size());
        assertTrue(r.feil().getFirst().contains("daarlig"),
                "feilmeldingen må navngi oppføringen: " + r.feil().getFirst());
        assertNotNull(finn(r, "god"));
    }

    @Test
    void ukjentRarityGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: MYTISK
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
    }

    @Test
    void manglendePartikkelGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
    }

    @Test
    void negativtAntallGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    punkter: -3
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
    }

    @Test
    void ambientUtenMoensterGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
    }

    @Test
    void burstUtenFormGirFeil() {
        CosmeticLoader.Resultat r = last("""
                death:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
    }

    @Test
    void duplikatIdPaaTversAvSeksjonerGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  duplikat:
                    navn: "A"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                hit:
                  duplikat:
                    navn: "B"
                    rarity: VANLIG
                    ikon: STONE
                    form: PUNKT
                    partikkel:
                      particle: FLAME
                """);
        assertEquals(1, r.definisjoner().size(), "kun den første skal beholdes");
        assertEquals(1, r.feil().size());
    }

    @Test
    void tomFilGirTomtResultatUtenFeil() {
        CosmeticLoader.Resultat r = last("ambient: {}\nhit: {}\ndeath: {}\n");
        assertTrue(r.definisjoner().isEmpty());
        assertTrue(r.feil().isEmpty());
    }

    @Test
    void manglendeSeksjonerTolereres() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                """);
        assertEquals(1, r.definisjoner().size());
        assertTrue(r.feil().isEmpty());
    }

    @Test
    void feilmeldingerErLesbare() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: TULL
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                """);
        String feil = r.feil().getFirst();
        assertTrue(feil.contains("x"), "må navngi oppføringen: " + feil);
        assertTrue(feil.contains("TULL"), "må vise den ugyldige verdien: " + feil);
    }

    @Test
    void listenErUforanderlig() {
        CosmeticLoader.Resultat r = last("ambient: {}\n");
        List<EffectDefinition> d = r.definisjoner();
        org.junit.jupiter.api.Assertions.assertThrows(
                UnsupportedOperationException.class,
                () -> d.add(null));
    }
}
```

- [ ] **Step 3: Kjør testene og bekreft at de feiler**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: kompileringsfeil, `CosmeticLoader` finnes ikke.

- [ ] **Step 4: Skriv `CosmeticLoader`**

`src/main/java/no/blokk/cosmetics/config/CosmeticLoader.java`:

```java
package no.blokk.cosmetics.config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.Rarity;
import no.blokk.cosmetics.effect.BurstShape;
import no.blokk.cosmetics.effect.Pattern;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Leser cosmetics.yml til rene definisjoner.
 *
 * <p>Én ødelagt oppføring skal aldri hindre resten i å laste — en skrivefeil i
 * kosmetikk nummer 40 skal ikke slå ut de 39 foran den. Feil samles opp og
 * returneres slik at kalleren kan logge dem samlet.
 *
 * <p>Rører kun {@code org.bukkit.configuration}, som er ren YAML uten server.
 */
public final class CosmeticLoader {

    private static final int STANDARD_ANTALL_AMBIENT = 6;
    private static final int STANDARD_ANTALL_BURST = 20;
    private static final double STANDARD_RADIUS = 1.0;
    private static final double STANDARD_STOERRELSE = 1.0;
    private static final int MAKS_ANTALL = 200;

    public record Resultat(List<EffectDefinition> definisjoner, List<String> feil) {
    }

    private CosmeticLoader() {
    }

    public static Resultat last(ConfigurationSection rot) {
        List<EffectDefinition> ut = new ArrayList<>();
        List<String> feil = new ArrayList<>();
        Set<String> sette = new HashSet<>();

        lesSeksjon(rot, "ambient", CosmeticType.AMBIENT, ut, feil, sette);
        lesSeksjon(rot, "hit", CosmeticType.HIT, ut, feil, sette);
        lesSeksjon(rot, "death", CosmeticType.DEATH, ut, feil, sette);

        return new Resultat(List.copyOf(ut), List.copyOf(feil));
    }

    private static void lesSeksjon(ConfigurationSection rot, String navn, CosmeticType type,
                                   List<EffectDefinition> ut, List<String> feil,
                                   Set<String> sette) {
        ConfigurationSection seksjon = rot.getConfigurationSection(navn);
        if (seksjon == null) {
            return;
        }
        for (String id : seksjon.getKeys(false)) {
            ConfigurationSection s = seksjon.getConfigurationSection(id);
            if (s == null) {
                feil.add("'" + id + "' i " + navn + " er ikke en gyldig oppføring");
                continue;
            }
            if (!sette.add(id)) {
                feil.add("'" + id + "' i " + navn + " er en duplikat-id og ble hoppet over");
                continue;
            }
            try {
                ut.add(les(id, type, s));
            } catch (IllegalArgumentException e) {
                feil.add("'" + id + "' i " + navn + ": " + e.getMessage());
            }
        }
    }

    private static EffectDefinition les(String id, CosmeticType type, ConfigurationSection s) {
        String kosmetikkNavn = paakrevdTekst(s, "navn");
        Rarity rarity = tilEnum(Rarity.class, paakrevdTekst(s, "rarity"), "rarity");
        String ikon = paakrevdTekst(s, "ikon");

        Pattern moenster = null;
        BurstShape form = null;
        int antall;
        double radius = 0.0;
        String lyd = null;

        if (type == CosmeticType.AMBIENT) {
            moenster = tilEnum(Pattern.class, paakrevdTekst(s, "monster"), "monster");
            antall = positivtAntall(s, "punkter", STANDARD_ANTALL_AMBIENT);
        } else {
            form = tilEnum(BurstShape.class, paakrevdTekst(s, "form"), "form");
            antall = positivtAntall(s, "antall", STANDARD_ANTALL_BURST);
            radius = positivtDesimal(s, "radius", STANDARD_RADIUS);
            lyd = s.getString("lyd");
        }

        ConfigurationSection p = s.getConfigurationSection("partikkel");
        if (p == null) {
            throw new IllegalArgumentException("mangler 'partikkel'-seksjonen");
        }

        return new EffectDefinition(id, type, rarity, kosmetikkNavn, ikon,
                moenster, form, antall, radius, lyd, lesPartikkel(p));
    }

    private static PartikkelDefinisjon lesPartikkel(ConfigurationSection p) {
        String partikkel = paakrevdTekst(p, "particle");
        List<Double> offset = p.getDoubleList("offset");
        return new PartikkelDefinisjon(
                partikkel.toUpperCase(Locale.ROOT),
                p.getString("color"),
                p.getString("to-color"),
                positivtDesimal(p, "size", STANDARD_STOERRELSE),
                p.getString("material"),
                positivtAntall(p, "count", 1),
                offset.size() > 0 ? offset.get(0) : 0.0,
                offset.size() > 1 ? offset.get(1) : 0.0,
                offset.size() > 2 ? offset.get(2) : 0.0,
                Math.max(0.0, p.getDouble("speed", 0.0)));
    }

    private static String paakrevdTekst(ConfigurationSection s, String noekkel) {
        String verdi = s.getString(noekkel);
        if (verdi == null || verdi.isBlank()) {
            throw new IllegalArgumentException("mangler '" + noekkel + "'");
        }
        return verdi;
    }

    private static <E extends Enum<E>> E tilEnum(Class<E> type, String verdi, String felt) {
        try {
            return Enum.valueOf(type, verdi.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "'" + verdi + "' er ikke en gyldig " + felt);
        }
    }

    private static int positivtAntall(ConfigurationSection s, String noekkel, int standard) {
        if (!s.contains(noekkel)) {
            return standard;
        }
        int verdi = s.getInt(noekkel, standard);
        if (verdi <= 0) {
            throw new IllegalArgumentException("'" + noekkel + "' må være positiv, var " + verdi);
        }
        if (verdi > MAKS_ANTALL) {
            throw new IllegalArgumentException(
                    "'" + noekkel + "' overstiger taket på " + MAKS_ANTALL + ", var " + verdi);
        }
        return verdi;
    }

    private static double positivtDesimal(ConfigurationSection s, String noekkel, double standard) {
        if (!s.contains(noekkel)) {
            return standard;
        }
        double verdi = s.getDouble(noekkel, standard);
        if (verdi <= 0.0) {
            throw new IllegalArgumentException("'" + noekkel + "' må være positiv, var " + verdi);
        }
        return verdi;
    }
}
```

- [ ] **Step 5: Kjør testene og bekreft at de passerer**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: alle tester i `CosmeticLoaderTest` grønne.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "Legg til katalogdefinisjoner og YAML-lasting med feiltoleranse"
```

---

### Task 6: Innstillinger og meldingsfletting

Leveranse: `config.yml` leses med fornuftige grenser, og `messages.yml` auto-oppgraderes uten å overskrive spillerens egne endringer.

Spec § 12.1 og § 12.3. Auto-oppgraderingen er det som hindrer «kunne ikke finne melding»-feil hver gang vi legger til en funksjon.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/config/PluginConfig.java`
- Create: `src/main/java/no/blokk/cosmetics/config/MessageMerge.java`
- Test: `src/test/java/no/blokk/cosmetics/config/PluginConfigTest.java`
- Test: `src/test/java/no/blokk/cosmetics/config/MessageMergeTest.java`

**Interfaces:**
- Consumes: ingenting
- Produces:
  - `record PluginConfig.Ytelse(int ambientIntervalTicks, double synsavstand, double doedsavstand, int maksPunkterPerEffekt, int maksPunkterPerSekund, int maksSeerePerEffekt, double combatIntensitet)` med `double synsavstandKvadrert()` og `double doedsavstandKvadrert()`
  - `record PluginConfig(Ytelse ytelse, long combatTagMillis, long treffCooldownMillis, boolean hvitliste, Set<String> verdener)` med `boolean verdenTillatt(String verdensnavn)`
  - `static PluginConfig PluginConfig.fra(ConfigurationSection rot)`
  - `record MessageMerge.Resultat(Map<String, Object> flettet, List<String> lagtTil)`
  - `static Resultat MessageMerge.flett(Map<String, Object> eksisterende, Map<String, Object> standard)`

- [ ] **Step 1: Skriv de feilende testene for `PluginConfig`**

`src/test/java/no/blokk/cosmetics/config/PluginConfigTest.java`:

```java
package no.blokk.cosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class PluginConfigTest {

    private PluginConfig fra(String yaml) {
        YamlConfiguration cfg = new YamlConfiguration();
        try {
            cfg.loadFromString(yaml);
        } catch (InvalidConfigurationException e) {
            throw new AssertionError("testens YAML var ugyldig", e);
        }
        return PluginConfig.fra(cfg);
    }

    @Test
    void tomConfigGirSpecensStandardverdier() {
        PluginConfig c = fra("");
        assertEquals(5, c.ytelse().ambientIntervalTicks());
        assertEquals(32.0, c.ytelse().synsavstand(), 1e-9);
        assertEquals(48.0, c.ytelse().doedsavstand(), 1e-9);
        assertEquals(12, c.ytelse().maksPunkterPerEffekt());
        assertEquals(80, c.ytelse().maksPunkterPerSekund());
        assertEquals(8, c.ytelse().maksSeerePerEffekt());
        assertEquals(0.35, c.ytelse().combatIntensitet(), 1e-9);
        assertEquals(10_000L, c.combatTagMillis());
        assertEquals(120L, c.treffCooldownMillis());
    }

    @Test
    void leserOppgitteVerdier() {
        PluginConfig c = fra("""
                performance:
                  ambient-interval-ticks: 10
                  view-distance: 24
                  death-view-distance: 40
                  max-particles-per-effect: 8
                  max-particles-per-player-per-second: 60
                  max-viewers-per-effect: 4
                  combat-intensity: 0.5
                combat:
                  tag-duration-seconds: 15
                hit:
                  cooldown-millis: 150
                """);
        assertEquals(10, c.ytelse().ambientIntervalTicks());
        assertEquals(24.0, c.ytelse().synsavstand(), 1e-9);
        assertEquals(4, c.ytelse().maksSeerePerEffekt());
        assertEquals(0.5, c.ytelse().combatIntensitet(), 1e-9);
        assertEquals(15_000L, c.combatTagMillis());
        assertEquals(150L, c.treffCooldownMillis());
    }

    @Test
    void intervallUnderEnTickLoeftesTilEn() {
        // Et intervall på 0 ville betydd hver tick, som er nøyaktig det vi
        // designet oss bort fra.
        assertEquals(1, fra("performance:\n  ambient-interval-ticks: 0\n")
                .ytelse().ambientIntervalTicks());
    }

    @Test
    void negativSynsavstandKlemmesTilNull() {
        assertEquals(0.0, fra("performance:\n  view-distance: -5\n")
                .ytelse().synsavstand(), 1e-9);
    }

    @Test
    void combatIntensitetKlemmesTilOmraadet() {
        assertEquals(1.0, fra("performance:\n  combat-intensity: 4.0\n")
                .ytelse().combatIntensitet(), 1e-9);
        assertEquals(0.0, fra("performance:\n  combat-intensity: -1.0\n")
                .ytelse().combatIntensitet(), 1e-9);
    }

    @Test
    void seertakUnderEnLoeftesTilEn() {
        assertEquals(1, fra("performance:\n  max-viewers-per-effect: 0\n")
                .ytelse().maksSeerePerEffekt());
    }

    @Test
    void avstanderKvadreresForBilligeSammenligninger() {
        PluginConfig c = fra("performance:\n  view-distance: 32\n  death-view-distance: 48\n");
        assertEquals(1024.0, c.ytelse().synsavstandKvadrert(), 1e-9);
        assertEquals(2304.0, c.ytelse().doedsavstandKvadrert(), 1e-9);
    }

    @Test
    void svartelisteSperrerOppfoerteVerdener() {
        PluginConfig c = fra("""
                worlds:
                  mode: BLACKLIST
                  list: [ build, lobby ]
                """);
        assertFalse(c.verdenTillatt("build"));
        assertTrue(c.verdenTillatt("world"));
    }

    @Test
    void hvitlisteSlipperKunOppfoerteVerdener() {
        PluginConfig c = fra("""
                worlds:
                  mode: WHITELIST
                  list: [ arena ]
                """);
        assertTrue(c.verdenTillatt("arena"));
        assertFalse(c.verdenTillatt("world"));
    }

    @Test
    void tomSvartelisteTillaterAlt() {
        assertTrue(fra("").verdenTillatt("hva-som-helst"));
    }

    @Test
    void verdensnavnErUfoelsomtForStoreBokstaver() {
        PluginConfig c = fra("""
                worlds:
                  mode: BLACKLIST
                  list: [ Lobby ]
                """);
        assertFalse(c.verdenTillatt("lobby"));
    }

    @Test
    void ukjentModusBehandlesSomSvarteliste() {
        // Trygt fallback: en skrivefeil skal ikke skru av kosmetikk overalt.
        PluginConfig c = fra("""
                worlds:
                  mode: TULL
                  list: [ lobby ]
                """);
        assertFalse(c.verdenTillatt("lobby"));
        assertTrue(c.verdenTillatt("world"));
    }
}
```

- [ ] **Step 2: Skriv de feilende testene for `MessageMerge`**

`src/test/java/no/blokk/cosmetics/config/MessageMergeTest.java`:

```java
package no.blokk.cosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MessageMergeTest {

    private Map<String, Object> kart(Object... parvis) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < parvis.length; i += 2) {
            m.put((String) parvis[i], parvis[i + 1]);
        }
        return m;
    }

    @Test
    void beholderEksisterendeVerdier() {
        MessageMerge.Resultat r = MessageMerge.flett(
                kart("hilsen", "Min egen tekst"),
                kart("hilsen", "Standardtekst"));
        assertEquals("Min egen tekst", r.flettet().get("hilsen"));
        assertTrue(r.lagtTil().isEmpty());
    }

    @Test
    void leggerTilManglendeNoekler() {
        MessageMerge.Resultat r = MessageMerge.flett(
                kart("a", "min"),
                kart("a", "std", "b", "ny"));
        assertEquals("min", r.flettet().get("a"));
        assertEquals("ny", r.flettet().get("b"));
        assertEquals(1, r.lagtTil().size());
        assertEquals("b", r.lagtTil().getFirst());
    }

    @Test
    void fletterNestedeSeksjoner() {
        MessageMerge.Resultat r = MessageMerge.flett(
                kart("gui", kart("tittel", "Min tittel")),
                kart("gui", kart("tittel", "Std", "neste", "Neste side")));

        @SuppressWarnings("unchecked")
        Map<String, Object> gui = (Map<String, Object>) r.flettet().get("gui");
        assertEquals("Min tittel", gui.get("tittel"));
        assertEquals("Neste side", gui.get("neste"));
        assertEquals("gui.neste", r.lagtTil().getFirst(), "stien skal være punktnotert");
    }

    @Test
    void beholderEkstraNoeklerBrukerenHarLagtTil() {
        MessageMerge.Resultat r = MessageMerge.flett(
                kart("min_egen", "beholdes"),
                kart("std", "ny"));
        assertEquals("beholdes", r.flettet().get("min_egen"));
        assertEquals("ny", r.flettet().get("std"));
    }

    @Test
    void tomEksisterendeGirAlleStandardverdier() {
        MessageMerge.Resultat r = MessageMerge.flett(kart(), kart("a", "1", "b", "2"));
        assertEquals(2, r.flettet().size());
        assertEquals(2, r.lagtTil().size());
    }

    @Test
    void identiskeKartGirIngenEndringer() {
        MessageMerge.Resultat r = MessageMerge.flett(kart("a", "1"), kart("a", "1"));
        assertTrue(r.lagtTil().isEmpty());
    }

    @Test
    void seksjonSomManglerHeltLeggesTilMedAlleBarn() {
        MessageMerge.Resultat r = MessageMerge.flett(
                kart(),
                kart("gui", kart("a", "1", "b", "2")));
        assertEquals(2, r.lagtTil().size());
        assertTrue(r.lagtTil().contains("gui.a"));
        assertTrue(r.lagtTil().contains("gui.b"));
    }

    @Test
    void brukerVerdiVinnerOverStandardSeksjon() {
        // Har brukeren erstattet en seksjon med en enkel verdi, skal vi ikke
        // overstyre valget deres.
        MessageMerge.Resultat r = MessageMerge.flett(
                kart("gui", "min tekst"),
                kart("gui", kart("a", "1")));
        assertEquals("min tekst", r.flettet().get("gui"));
        assertTrue(r.lagtTil().isEmpty());
    }
}
```

- [ ] **Step 3: Kjør testene og bekreft at de feiler**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: kompileringsfeil, begge klassene mangler.

- [ ] **Step 4: Skriv `PluginConfig`**

`src/main/java/no/blokk/cosmetics/config/PluginConfig.java`:

```java
package no.blokk.cosmetics.config;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Innstillinger fra config.yml, ferdig validert.
 *
 * <p>Alle verdier klemmes til forsvarlige grenser ved lasting framfor å bli
 * sjekket ved hver render. En feilskrevet config skal gi en dempet plugin, ikke
 * en server på kne.
 */
public record PluginConfig(
        Ytelse ytelse,
        long combatTagMillis,
        long treffCooldownMillis,
        boolean hvitliste,
        Set<String> verdener) {

    public record Ytelse(
            int ambientIntervalTicks,
            double synsavstand,
            double doedsavstand,
            int maksPunkterPerEffekt,
            int maksPunkterPerSekund,
            int maksSeerePerEffekt,
            double combatIntensitet) {

        public double synsavstandKvadrert() {
            return synsavstand * synsavstand;
        }

        public double doedsavstandKvadrert() {
            return doedsavstand * doedsavstand;
        }
    }

    public static PluginConfig fra(ConfigurationSection rot) {
        ConfigurationSection y = seksjon(rot, "performance");
        Ytelse ytelse = new Ytelse(
                Math.max(1, y.getInt("ambient-interval-ticks", 5)),
                Math.max(0.0, y.getDouble("view-distance", 32.0)),
                Math.max(0.0, y.getDouble("death-view-distance", 48.0)),
                Math.max(0, y.getInt("max-particles-per-effect", 12)),
                Math.max(0, y.getInt("max-particles-per-player-per-second", 80)),
                Math.max(1, y.getInt("max-viewers-per-effect", 8)),
                klem(y.getDouble("combat-intensity", 0.35), 0.0, 1.0));

        long combatTag = Math.max(0L,
                seksjon(rot, "combat").getLong("tag-duration-seconds", 10L)) * 1000L;
        long treff = Math.max(0L,
                seksjon(rot, "hit").getLong("cooldown-millis", 120L));

        ConfigurationSection w = seksjon(rot, "worlds");
        // Ukjent modus tolkes som svarteliste: en skrivefeil skal ikke skru av
        // kosmetikk i alle verdener.
        boolean hvitliste = "WHITELIST".equalsIgnoreCase(w.getString("mode", "BLACKLIST"));
        Set<String> verdener = new HashSet<>();
        for (String navn : w.getStringList("list")) {
            verdener.add(navn.toLowerCase(Locale.ROOT));
        }

        return new PluginConfig(ytelse, combatTag, treff, hvitliste, Set.copyOf(verdener));
    }

    public boolean verdenTillatt(String verdensnavn) {
        boolean oppfoert = verdener.contains(verdensnavn.toLowerCase(Locale.ROOT));
        return hvitliste ? oppfoert : !oppfoert;
    }

    private static ConfigurationSection seksjon(ConfigurationSection rot, String navn) {
        ConfigurationSection s = rot.getConfigurationSection(navn);
        return s != null ? s : rot.createSection(navn);
    }

    private static double klem(double verdi, double min, double maks) {
        return Math.max(min, Math.min(maks, verdi));
    }

    /** Brukes av tester og av verdensfilteret. */
    public List<String> verdensliste() {
        return List.copyOf(verdener);
    }
}
```

- [ ] **Step 5: Skriv `MessageMerge`**

`src/main/java/no/blokk/cosmetics/config/MessageMerge.java`:

```java
package no.blokk.cosmetics.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fletter standardmeldinger inn i en eksisterende messages.yml.
 *
 * <p>Brukerens verdier vinner alltid; kun nøkler som mangler legges til. Uten
 * dette ville hver nye funksjon gitt «manglende melding»-feil for alle som
 * hadde tilpasset fila si.
 *
 * <p>Bukkit-fri: opererer på vanlige kart.
 */
public final class MessageMerge {

    public record Resultat(Map<String, Object> flettet, List<String> lagtTil) {
    }

    private MessageMerge() {
    }

    public static Resultat flett(Map<String, Object> eksisterende, Map<String, Object> standard) {
        List<String> lagtTil = new ArrayList<>();
        Map<String, Object> flettet = flettInn(eksisterende, standard, "", lagtTil);
        return new Resultat(flettet, List.copyOf(lagtTil));
    }

    private static Map<String, Object> flettInn(Map<String, Object> eksisterende,
                                                Map<String, Object> standard,
                                                String sti,
                                                List<String> lagtTil) {
        Map<String, Object> ut = new LinkedHashMap<>(eksisterende);

        for (Map.Entry<String, Object> post : standard.entrySet()) {
            String noekkel = post.getKey();
            String fullSti = sti.isEmpty() ? noekkel : sti + "." + noekkel;
            Object standardVerdi = post.getValue();
            Object naavaerende = ut.get(noekkel);

            if (naavaerende == null) {
                ut.put(noekkel, standardVerdi);
                registrer(fullSti, standardVerdi, lagtTil);
            } else if (naavaerende instanceof Map<?, ?> a && standardVerdi instanceof Map<?, ?> b) {
                ut.put(noekkel, flettInn(tilKart(a), tilKart(b), fullSti, lagtTil));
            }
            // Ellers: brukeren har en verdi her. Den røres ikke, selv om typen
            // avviker fra standarden — det er deres valg.
        }
        return ut;
    }

    /** Registrerer en ny nøkkel, og alle bladene hvis den er en hel seksjon. */
    private static void registrer(String sti, Object verdi, List<String> lagtTil) {
        if (verdi instanceof Map<?, ?> m) {
            for (Map.Entry<String, Object> post : tilKart(m).entrySet()) {
                registrer(sti + "." + post.getKey(), post.getValue(), lagtTil);
            }
        } else {
            lagtTil.add(sti);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> tilKart(Map<?, ?> m) {
        return (Map<String, Object>) m;
    }
}
```

- [ ] **Step 6: Kjør testene og bekreft at de passerer**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: alle tester i begge klasser grønne.

- [ ] **Step 7: Commit**

```bash
git add -A
git commit -m "Legg til innstillinger med grenser og fletting av meldingsnoekler"
```

---

### Task 7: Lagring

Leveranse: profiler kan lagres og hentes fra SQLite, med MySQL som konfigurerbart alternativ.

Spec § 10. Merk at `Storage` er et **blokkerende** grensesnitt. Asynkroniteten hører hjemme i `ProfileManager` (Task 8), som eier plugin-schedulereren. Det holder lagringslaget rent og trivielt testbart — en `CompletableFuture` i grensesnittet ville tvunget hver test til å håndtere tråder uten å gi noe igjen.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/storage/StoredProfile.java`
- Create: `src/main/java/no/blokk/cosmetics/storage/Storage.java`
- Create: `src/main/java/no/blokk/cosmetics/storage/SqlDialect.java`
- Create: `src/main/java/no/blokk/cosmetics/storage/SqlStorage.java`
- Create: `src/main/java/no/blokk/cosmetics/storage/StorageFactory.java`
- Test: `src/test/java/no/blokk/cosmetics/storage/SqlStorageTest.java`

**Interfaces:**
- Consumes: ingenting
- Produces:
  - `record StoredProfile(UUID uuid, String ambient, String hit, String death, boolean skjulAndre, long oppdatert)` — valgfeltene kan være null
  - `interface Storage extends AutoCloseable` med `void initialiser()`, `Optional<StoredProfile> last(UUID)`, `void lagre(StoredProfile)`, `void close()` — alle kaster `SQLException` unntatt `close`
  - `enum SqlDialect { SQLITE, MYSQL }` med `String ddl()` og `String upsert()`
  - `SqlStorage(SqlDialect dialekt, DataSource kilde)`
  - `static Storage StorageFactory.opprett(ConfigurationSection lagringsSeksjon, File datamappe)`

- [ ] **Step 1: Skriv `StoredProfile` og `Storage`**

`src/main/java/no/blokk/cosmetics/storage/StoredProfile.java`:

```java
package no.blokk.cosmetics.storage;

import java.util.UUID;

/**
 * Én rad i cosmetic_profiles.
 *
 * <p>Kun <em>valg</em> lagres. Opplåsning er permissions, så det finnes ingen
 * unlocks-tabell — kista tildeler tilgang via LuckPerms og rører aldri denne
 * databasen.
 *
 * @param ambient id på valgt ambient-kosmetikk, eller null
 * @param hit     id på valgt treffeffekt, eller null
 * @param death   id på valgt dødseffekt, eller null
 */
public record StoredProfile(
        UUID uuid,
        String ambient,
        String hit,
        String death,
        boolean skjulAndre,
        long oppdatert) {
}
```

`src/main/java/no/blokk/cosmetics/storage/Storage.java`:

```java
package no.blokk.cosmetics.storage;

import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

/**
 * Blokkerende lagringsgrensesnitt.
 *
 * <p>Kallere har ansvar for å kjøre utenfor hovedtråden. ProfileManager er den
 * eneste kalleren og gjør nettopp det.
 */
public interface Storage extends AutoCloseable {

    void initialiser() throws SQLException;

    Optional<StoredProfile> last(UUID uuid) throws SQLException;

    void lagre(StoredProfile profil) throws SQLException;

    @Override
    void close();
}
```

- [ ] **Step 2: Skriv de feilende testene**

`src/test/java/no/blokk/cosmetics/storage/SqlStorageTest.java`:

```java
package no.blokk.cosmetics.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqlStorageTest {

    @TempDir
    Path mappe;

    private HikariDataSource kilde;
    private SqlStorage lagring;

    @BeforeEach
    void settOpp() throws SQLException {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl("jdbc:sqlite:" + mappe.resolve("test.db"));
        cfg.setMaximumPoolSize(1);
        kilde = new HikariDataSource(cfg);
        lagring = new SqlStorage(SqlDialect.SQLITE, kilde);
        lagring.initialiser();
    }

    @AfterEach
    void riv() {
        lagring.close();
        kilde.close();
    }

    @Test
    void ukjentSpillerGirTomtResultat() throws SQLException {
        assertTrue(lagring.last(UUID.randomUUID()).isEmpty());
    }

    @Test
    void lagreOgLastGirSammeVerdier() throws SQLException {
        UUID id = UUID.randomUUID();
        lagring.lagre(new StoredProfile(id, "smaragd_spiral", "hit_blod",
                "death_lyn", true, 12_345L));

        StoredProfile hentet = lagring.last(id).orElseThrow();
        assertEquals(id, hentet.uuid());
        assertEquals("smaragd_spiral", hentet.ambient());
        assertEquals("hit_blod", hentet.hit());
        assertEquals("death_lyn", hentet.death());
        assertTrue(hentet.skjulAndre());
        assertEquals(12_345L, hentet.oppdatert());
    }

    @Test
    void nullValgLagresSomNull() throws SQLException {
        UUID id = UUID.randomUUID();
        lagring.lagre(new StoredProfile(id, null, null, null, false, 1L));

        StoredProfile hentet = lagring.last(id).orElseThrow();
        assertNull(hentet.ambient());
        assertNull(hentet.hit());
        assertNull(hentet.death());
        assertFalse(hentet.skjulAndre());
    }

    @Test
    void lagringOverskriverEksisterendeRad() throws SQLException {
        UUID id = UUID.randomUUID();
        lagring.lagre(new StoredProfile(id, "foerste", null, null, false, 1L));
        lagring.lagre(new StoredProfile(id, "andre", null, null, true, 2L));

        StoredProfile hentet = lagring.last(id).orElseThrow();
        assertEquals("andre", hentet.ambient());
        assertTrue(hentet.skjulAndre());
        assertEquals(2L, hentet.oppdatert());
    }

    @Test
    void spillereErIsolerte() throws SQLException {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        lagring.lagre(new StoredProfile(a, "a_valg", null, null, false, 1L));
        lagring.lagre(new StoredProfile(b, "b_valg", null, null, false, 1L));

        assertEquals("a_valg", lagring.last(a).orElseThrow().ambient());
        assertEquals("b_valg", lagring.last(b).orElseThrow().ambient());
    }

    @Test
    void initialiserErIdempotent() throws SQLException {
        // Kjøres ved hver oppstart; må tåle at tabellen finnes fra før.
        lagring.initialiser();
        lagring.initialiser();
        assertTrue(lagring.last(UUID.randomUUID()).isEmpty());
    }

    @Test
    void dataOverleverEnNyTilkobling() throws SQLException {
        UUID id = UUID.randomUUID();
        lagring.lagre(new StoredProfile(id, "varig", null, null, false, 1L));
        lagring.close();

        SqlStorage ny = new SqlStorage(SqlDialect.SQLITE, kilde);
        ny.initialiser();
        Optional<StoredProfile> hentet = ny.last(id);
        assertEquals("varig", hentet.orElseThrow().ambient());
        ny.close();
    }

    @Test
    void beggeDialekterHarSqlSomIkkeErTom() {
        for (SqlDialect d : SqlDialect.values()) {
            assertFalse(d.ddl().isBlank(), d + " mangler DDL");
            assertFalse(d.upsert().isBlank(), d + " mangler upsert");
        }
    }
}
```

- [ ] **Step 3: Kjør testene og bekreft at de feiler**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: kompileringsfeil, `SqlStorage` og `SqlDialect` finnes ikke.

- [ ] **Step 4: Skriv `SqlDialect`**

`src/main/java/no/blokk/cosmetics/storage/SqlDialect.java`:

```java
package no.blokk.cosmetics.storage;

/**
 * Dialektforskjellene, samlet ett sted. Resten av lagringslaget er felles.
 */
public enum SqlDialect {

    SQLITE("""
            CREATE TABLE IF NOT EXISTS cosmetic_profiles (
                uuid        CHAR(36)    NOT NULL PRIMARY KEY,
                ambient     VARCHAR(64),
                hit         VARCHAR(64),
                death       VARCHAR(64),
                hide_others INTEGER     NOT NULL DEFAULT 0,
                updated_at  BIGINT      NOT NULL
            )
            """,
            """
            INSERT INTO cosmetic_profiles (uuid, ambient, hit, death, hide_others, updated_at)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT(uuid) DO UPDATE SET
                ambient     = excluded.ambient,
                hit         = excluded.hit,
                death       = excluded.death,
                hide_others = excluded.hide_others,
                updated_at  = excluded.updated_at
            """),

    MYSQL("""
            CREATE TABLE IF NOT EXISTS cosmetic_profiles (
                uuid        CHAR(36)    NOT NULL PRIMARY KEY,
                ambient     VARCHAR(64) NULL,
                hit         VARCHAR(64) NULL,
                death       VARCHAR(64) NULL,
                hide_others TINYINT     NOT NULL DEFAULT 0,
                updated_at  BIGINT      NOT NULL
            )
            """,
            """
            INSERT INTO cosmetic_profiles (uuid, ambient, hit, death, hide_others, updated_at)
            VALUES (?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                ambient     = VALUES(ambient),
                hit         = VALUES(hit),
                death       = VALUES(death),
                hide_others = VALUES(hide_others),
                updated_at  = VALUES(updated_at)
            """);

    private final String ddl;
    private final String upsert;

    SqlDialect(String ddl, String upsert) {
        this.ddl = ddl;
        this.upsert = upsert;
    }

    public String ddl() {
        return ddl;
    }

    public String upsert() {
        return upsert;
    }
}
```

- [ ] **Step 5: Skriv `SqlStorage`**

`src/main/java/no/blokk/cosmetics/storage/SqlStorage.java`:

```java
package no.blokk.cosmetics.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/** Felles JDBC-implementasjon for SQLite og MySQL. */
public final class SqlStorage implements Storage {

    private static final String SELECT =
            "SELECT ambient, hit, death, hide_others, updated_at "
            + "FROM cosmetic_profiles WHERE uuid = ?";

    private final SqlDialect dialekt;
    private final DataSource kilde;

    public SqlStorage(SqlDialect dialekt, DataSource kilde) {
        this.dialekt = dialekt;
        this.kilde = kilde;
    }

    @Override
    public void initialiser() throws SQLException {
        try (Connection c = kilde.getConnection();
             Statement s = c.createStatement()) {
            s.executeUpdate(dialekt.ddl());
        }
    }

    @Override
    public Optional<StoredProfile> last(UUID uuid) throws SQLException {
        try (Connection c = kilde.getConnection();
             PreparedStatement p = c.prepareStatement(SELECT)) {
            p.setString(1, uuid.toString());
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) {
                    return Optional.empty();
                }
                return Optional.of(new StoredProfile(
                        uuid,
                        r.getString("ambient"),
                        r.getString("hit"),
                        r.getString("death"),
                        r.getInt("hide_others") != 0,
                        r.getLong("updated_at")));
            }
        }
    }

    @Override
    public void lagre(StoredProfile profil) throws SQLException {
        try (Connection c = kilde.getConnection();
             PreparedStatement p = c.prepareStatement(dialekt.upsert())) {
            p.setString(1, profil.uuid().toString());
            p.setString(2, profil.ambient());
            p.setString(3, profil.hit());
            p.setString(4, profil.death());
            p.setInt(5, profil.skjulAndre() ? 1 : 0);
            p.setLong(6, profil.oppdatert());
            p.executeUpdate();
        }
    }

    @Override
    public void close() {
        // Poolen eies av den som opprettet den (StorageFactory), og lukkes der.
    }
}
```

- [ ] **Step 6: Skriv `StorageFactory`**

`src/main/java/no/blokk/cosmetics/storage/StorageFactory.java`:

```java
package no.blokk.cosmetics.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.File;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;

/** Bygger riktig lagring ut fra config.yml. */
public final class StorageFactory {

    private StorageFactory() {
    }

    public static Storage opprett(ConfigurationSection lagring, File datamappe) {
        String type = lagring == null
                ? "SQLITE"
                : lagring.getString("type", "SQLITE").toUpperCase(Locale.ROOT);

        HikariConfig cfg = new HikariConfig();
        cfg.setPoolName("BlokkCosmetics");
        SqlDialect dialekt;

        if ("MYSQL".equals(type)) {
            ConfigurationSection m = lagring.getConfigurationSection("mysql");
            if (m == null) {
                throw new IllegalStateException(
                        "storage.type er MYSQL, men storage.mysql-seksjonen mangler");
            }
            dialekt = SqlDialect.MYSQL;
            cfg.setJdbcUrl("jdbc:mysql://" + m.getString("host", "localhost")
                    + ":" + m.getInt("port", 3306)
                    + "/" + m.getString("database", "blokkcosmetics")
                    + "?useSSL=false&allowPublicKeyRetrieval=true");
            cfg.setUsername(m.getString("username", "root"));
            cfg.setPassword(m.getString("password", ""));
            cfg.setMaximumPoolSize(Math.max(1, m.getInt("pool-size", 6)));
        } else {
            dialekt = SqlDialect.SQLITE;
            if (!datamappe.exists() && !datamappe.mkdirs()) {
                throw new IllegalStateException(
                        "kunne ikke opprette datamappen " + datamappe);
            }
            cfg.setJdbcUrl("jdbc:sqlite:" + new File(datamappe, "data.db"));
            // SQLite tåler ikke skriving fra flere tilkoblinger samtidig.
            cfg.setMaximumPoolSize(1);
        }

        HikariDataSource kilde = new HikariDataSource(cfg);
        return new PoolEiendeLagring(new SqlStorage(dialekt, kilde), kilde);
    }

    /** Wrapper som sørger for at poolen faktisk lukkes ved nedkobling. */
    private record PoolEiendeLagring(SqlStorage delegat, HikariDataSource kilde)
            implements Storage {

        @Override
        public void initialiser() throws SQLException {
            delegat.initialiser();
        }

        @Override
        public Optional<StoredProfile> last(UUID uuid) throws SQLException {
            return delegat.last(uuid);
        }

        @Override
        public void lagre(StoredProfile profil) throws SQLException {
            delegat.lagre(profil);
        }

        @Override
        public void close() {
            delegat.close();
            kilde.close();
        }
    }
}
```

- [ ] **Step 7: Kjør testene og bekreft at de passerer**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: alle tester i `SqlStorageTest` grønne.

- [ ] **Step 8: Commit**

```bash
git add -A
git commit -m "Legg til SQLite- og MySQL-lagring av kosmetikkvalg"
```

---

### Task 8: Spillerprofil i minnet

Leveranse: profilen som holder spillerens valg i RAM, med et skittent-flagg som gjør at vi kun skriver til databasen når noe faktisk er endret.

Spec § 10. `PlayerCosmeticProfile` er Bukkit-fri og testes fullt ut. `ProfileManager` binder den til plugin-schedulereren og verifiseres manuelt i Task 15.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/player/PlayerCosmeticProfile.java`
- Create: `src/main/java/no/blokk/cosmetics/player/ProfileManager.java`
- Test: `src/test/java/no/blokk/cosmetics/player/PlayerCosmeticProfileTest.java`

**Interfaces:**
- Consumes: `CosmeticType` (Task 5), `StoredProfile` og `Storage` (Task 7)
- Produces:
  - `PlayerCosmeticProfile(UUID uuid)` og `static PlayerCosmeticProfile fraLagret(StoredProfile)`
  - `Optional<String> valg(CosmeticType)`, `void velg(CosmeticType, String id)`, `void fjern(CosmeticType)`
  - `boolean skjulAndre()`, `void settSkjulAndre(boolean)`
  - `boolean erSkitten()`, `StoredProfile tilLagret(long naa)` — nullstiller skittent-flagget
  - `ProfileManager(Plugin, Storage, Logger)` med `void lastInn(UUID)`, `PlayerCosmeticProfile hent(UUID)`, `void lagreOgGlem(UUID)`, `void lagreAlleSynkront()`

- [ ] **Step 1: Skriv de feilende testene**

`src/test/java/no/blokk/cosmetics/player/PlayerCosmeticProfileTest.java`:

```java
package no.blokk.cosmetics.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.storage.StoredProfile;
import org.junit.jupiter.api.Test;

class PlayerCosmeticProfileTest {

    private final UUID id = UUID.randomUUID();

    @Test
    void nyProfilHarIngenValg() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        for (CosmeticType t : CosmeticType.values()) {
            assertTrue(p.valg(t).isEmpty(), t + " skulle vært tom");
        }
        assertFalse(p.skjulAndre());
    }

    @Test
    void nyProfilErIkkeSkitten() {
        assertFalse(new PlayerCosmeticProfile(id).erSkitten(),
                "en uendret profil skal ikke utløse en database-skriving");
    }

    @Test
    void velgSetterValgetOgMarkererSkittent() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.velg(CosmeticType.AMBIENT, "smaragd_spiral");
        assertEquals("smaragd_spiral", p.valg(CosmeticType.AMBIENT).orElseThrow());
        assertTrue(p.erSkitten());
    }

    @Test
    void aaVelgeSammeIgjenMarkererIkkeSkittent() {
        PlayerCosmeticProfile p = PlayerCosmeticProfile.fraLagret(
                new StoredProfile(id, "a", null, null, false, 0L));
        p.velg(CosmeticType.AMBIENT, "a");
        assertFalse(p.erSkitten(), "et valg uten endring skal ikke gi unødig skriving");
    }

    @Test
    void typerErUavhengige() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.velg(CosmeticType.AMBIENT, "a");
        p.velg(CosmeticType.HIT, "h");
        assertEquals("a", p.valg(CosmeticType.AMBIENT).orElseThrow());
        assertEquals("h", p.valg(CosmeticType.HIT).orElseThrow());
        assertTrue(p.valg(CosmeticType.DEATH).isEmpty());
    }

    @Test
    void fjernTommerValgetOgMarkererSkittent() {
        PlayerCosmeticProfile p = PlayerCosmeticProfile.fraLagret(
                new StoredProfile(id, "a", null, null, false, 0L));
        p.fjern(CosmeticType.AMBIENT);
        assertTrue(p.valg(CosmeticType.AMBIENT).isEmpty());
        assertTrue(p.erSkitten());
    }

    @Test
    void aaFjerneEtTomtValgMarkererIkkeSkittent() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.fjern(CosmeticType.AMBIENT);
        assertFalse(p.erSkitten());
    }

    @Test
    void skjulAndreKanSlaasPaa() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.settSkjulAndre(true);
        assertTrue(p.skjulAndre());
        assertTrue(p.erSkitten());
    }

    @Test
    void sammeSkjulVerdiMarkererIkkeSkittent() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.settSkjulAndre(false);
        assertFalse(p.erSkitten());
    }

    @Test
    void fraLagretGjenoppretterAlt() {
        PlayerCosmeticProfile p = PlayerCosmeticProfile.fraLagret(
                new StoredProfile(id, "a", "h", "d", true, 99L));
        assertEquals("a", p.valg(CosmeticType.AMBIENT).orElseThrow());
        assertEquals("h", p.valg(CosmeticType.HIT).orElseThrow());
        assertEquals("d", p.valg(CosmeticType.DEATH).orElseThrow());
        assertTrue(p.skjulAndre());
        assertFalse(p.erSkitten(), "en nettopp lastet profil er ikke endret");
    }

    @Test
    void tilLagretGjengirValgene() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.velg(CosmeticType.AMBIENT, "a");
        p.settSkjulAndre(true);

        StoredProfile s = p.tilLagret(555L);
        assertEquals(id, s.uuid());
        assertEquals("a", s.ambient());
        assertTrue(s.skjulAndre());
        assertEquals(555L, s.oppdatert());
    }

    @Test
    void tilLagretNullstillerSkittentFlagget() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.velg(CosmeticType.AMBIENT, "a");
        p.tilLagret(1L);
        assertFalse(p.erSkitten(), "etter skriving skal profilen regnes som ren");
    }

    @Test
    void rundturenOverlagringBevarerAlt() {
        PlayerCosmeticProfile foer = new PlayerCosmeticProfile(id);
        foer.velg(CosmeticType.DEATH, "death_lyn");
        PlayerCosmeticProfile etter = PlayerCosmeticProfile.fraLagret(foer.tilLagret(1L));
        assertEquals("death_lyn", etter.valg(CosmeticType.DEATH).orElseThrow());
    }
}
```

- [ ] **Step 2: Kjør testene og bekreft at de feiler**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: kompileringsfeil, `PlayerCosmeticProfile` finnes ikke.

- [ ] **Step 3: Skriv `PlayerCosmeticProfile`**

`src/main/java/no/blokk/cosmetics/player/PlayerCosmeticProfile.java`:

```java
package no.blokk.cosmetics.player;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.storage.StoredProfile;

/**
 * En spillers valg, i minnet.
 *
 * <p>Rendering leser herfra og aldri fra databasen. Skittent-flagget gjør at vi
 * kun skriver når noe faktisk er endret — uten det ville hver quit gitt en
 * unødig spørring.
 *
 * <p>Bukkit-fri og kun ment for hovedtråden.
 */
public final class PlayerCosmeticProfile {

    private final UUID uuid;
    private final Map<CosmeticType, String> valg = new EnumMap<>(CosmeticType.class);
    private boolean skjulAndre;
    private boolean skitten;

    public PlayerCosmeticProfile(UUID uuid) {
        this.uuid = uuid;
    }

    public static PlayerCosmeticProfile fraLagret(StoredProfile lagret) {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(lagret.uuid());
        settHvisSatt(p.valg, CosmeticType.AMBIENT, lagret.ambient());
        settHvisSatt(p.valg, CosmeticType.HIT, lagret.hit());
        settHvisSatt(p.valg, CosmeticType.DEATH, lagret.death());
        p.skjulAndre = lagret.skjulAndre();
        p.skitten = false;
        return p;
    }

    public UUID uuid() {
        return uuid;
    }

    public Optional<String> valg(CosmeticType type) {
        return Optional.ofNullable(valg.get(type));
    }

    public void velg(CosmeticType type, String id) {
        if (Objects.equals(valg.get(type), id)) {
            return;
        }
        valg.put(type, id);
        skitten = true;
    }

    public void fjern(CosmeticType type) {
        if (valg.remove(type) != null) {
            skitten = true;
        }
    }

    public boolean skjulAndre() {
        return skjulAndre;
    }

    public void settSkjulAndre(boolean verdi) {
        if (skjulAndre != verdi) {
            skjulAndre = verdi;
            skitten = true;
        }
    }

    public boolean erSkitten() {
        return skitten;
    }

    /** Bygger en lagringsrad og markerer profilen som ren. */
    public StoredProfile tilLagret(long naa) {
        skitten = false;
        return new StoredProfile(
                uuid,
                valg.get(CosmeticType.AMBIENT),
                valg.get(CosmeticType.HIT),
                valg.get(CosmeticType.DEATH),
                skjulAndre,
                naa);
    }

    private static void settHvisSatt(Map<CosmeticType, String> kart,
                                     CosmeticType type, String verdi) {
        if (verdi != null && !verdi.isBlank()) {
            kart.put(type, verdi);
        }
    }
}
```

- [ ] **Step 4: Kjør testene og bekreft at de passerer**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: alle tester i `PlayerCosmeticProfileTest` grønne.

- [ ] **Step 5: Skriv `ProfileManager`**

Denne er Bukkit-bundet og verifiseres manuelt i Task 15.

`src/main/java/no/blokk/cosmetics/player/ProfileManager.java`:

```java
package no.blokk.cosmetics.player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import no.blokk.cosmetics.storage.Storage;
import no.blokk.cosmetics.storage.StoredProfile;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

/**
 * Holder profiler i minnet og flytter all databasetrafikk utenfor hovedtråden.
 *
 * <p>Dette er det eneste stedet i pluginen som rører {@link Storage}.
 */
public final class ProfileManager {

    private final Plugin plugin;
    private final Storage lagring;
    private final Logger logg;
    private final Map<UUID, PlayerCosmeticProfile> cache = new ConcurrentHashMap<>();

    public ProfileManager(Plugin plugin, Storage lagring, Logger logg) {
        this.plugin = plugin;
        this.lagring = lagring;
        this.logg = logg;
    }

    /** Laster en profil asynkront ved join. Feiler den, får spilleren en tom profil. */
    public void lastInn(UUID uuid) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            PlayerCosmeticProfile profil;
            try {
                profil = lagring.last(uuid)
                        .map(PlayerCosmeticProfile::fraLagret)
                        .orElseGet(() -> new PlayerCosmeticProfile(uuid));
            } catch (Exception e) {
                logg.log(Level.WARNING, "Kunne ikke laste kosmetikkprofil for " + uuid, e);
                profil = new PlayerCosmeticProfile(uuid);
            }
            cache.put(uuid, profil);
        });
    }

    /**
     * Henter profilen fra minnet. Returnerer en tom profil hvis lastingen ennå
     * ikke er ferdig, slik at rendering aldri blokkerer på databasen.
     */
    public PlayerCosmeticProfile hent(UUID uuid) {
        return cache.computeIfAbsent(uuid, PlayerCosmeticProfile::new);
    }

    /** Lagrer asynkront hvis noe er endret, og fjerner profilen fra cachen. */
    public void lagreOgGlem(UUID uuid) {
        PlayerCosmeticProfile profil = cache.remove(uuid);
        if (profil == null || !profil.erSkitten()) {
            return;
        }
        StoredProfile rad = profil.tilLagret(System.currentTimeMillis());
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> skriv(rad));
    }

    /** Lagrer en enkelt profil asynkront. Kalles når spilleren velger noe. */
    public void lagre(UUID uuid) {
        PlayerCosmeticProfile profil = cache.get(uuid);
        if (profil == null || !profil.erSkitten()) {
            return;
        }
        StoredProfile rad = profil.tilLagret(System.currentTimeMillis());
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> skriv(rad));
    }

    /**
     * Skriver alt som ligger igjen, synkront. Kalles ved nedkobling, der
     * scheduleren allerede er stengt og asynkrone oppgaver aldri ville kjørt.
     */
    public void lagreAlleSynkront() {
        long naa = System.currentTimeMillis();
        for (PlayerCosmeticProfile profil : cache.values()) {
            if (profil.erSkitten()) {
                skriv(profil.tilLagret(naa));
            }
        }
        cache.clear();
    }

    private void skriv(StoredProfile rad) {
        try {
            lagring.lagre(rad);
        } catch (Exception e) {
            logg.log(Level.WARNING, "Kunne ikke lagre kosmetikkprofil for " + rad.uuid(), e);
        }
    }
}
```

- [ ] **Step 6: Bygg og commit**

```powershell
.\gradlew.bat build --no-daemon
```

```bash
git add -A
git commit -m "Legg til spillerprofil i minnet med asynkron lagring"
```

---

### Task 9: Effektlaget og registeret

Leveranse: definisjoner fra Task 5 blir til kjørbare effekter, og registeret gir oppslag og sortert liste per kategori.

Her møter dataene Bukkit for første gang. **Én avvik fra spec-ens filliste:** `EffectRenderer` er droppet. Den ville vært et tomt mellomledd — `ParticleSpec.send(...)` er det eneste stedet som snakker med Bukkits partikkel-API, og både ambient og burst går gjennom den.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/api/EffectContext.java`
- Create: `src/main/java/no/blokk/cosmetics/api/CosmeticEffect.java`
- Create: `src/main/java/no/blokk/cosmetics/effect/ParticleSpec.java`
- Create: `src/main/java/no/blokk/cosmetics/effect/AmbientEffect.java`
- Create: `src/main/java/no/blokk/cosmetics/effect/BurstEffect.java`
- Create: `src/main/java/no/blokk/cosmetics/effect/EffectFactory.java`
- Create: `src/main/java/no/blokk/cosmetics/effect/CosmeticRegistry.java`
- Test: `src/test/java/no/blokk/cosmetics/effect/CosmeticRegistryTest.java`

**Interfaces:**
- Consumes: `EffectDefinition` (Task 5), `PatternMath` (Task 2), `BurstGeometry` og `ColorUtil` (Task 4)
- Produces:
  - `record EffectContext(Location origo, float yaw, List<Player> seere, long tick, double intensitet, int maksPunkter)`
  - `interface CosmeticEffect` med `String id()`, `CosmeticType type()`, `Rarity rarity()`, `Component visningsnavn()`, `Material ikon()`, `void spill(EffectContext)`
  - `static CosmeticEffect EffectFactory.bygg(EffectDefinition)` — kaster `IllegalArgumentException` ved ukjent partikkel, materiale eller lyd
  - `CosmeticRegistry(List<CosmeticEffect>)` med `Optional<CosmeticEffect> finn(String)`, `List<CosmeticEffect> avType(CosmeticType)`, `int stoerrelse()`

- [ ] **Step 1: Skriv `EffectContext` og `CosmeticEffect`**

`src/main/java/no/blokk/cosmetics/api/EffectContext.java`:

```java
package no.blokk.cosmetics.api;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Alt en effekt trenger for å tegne seg selv.
 *
 * @param origo       der effekten tegnes
 * @param yaw         kildens retning i grader; kun FOTSPOR bruker den
 * @param seere       ferdig filtrert og kappet liste
 * @param tick        global tick, driver mønsterets fase
 * @param intensitet  1.0 normalt, lavere under combat
 * @param maksPunkter hardt tak fra budsjettet
 */
public record EffectContext(
        Location origo,
        float yaw,
        List<Player> seere,
        long tick,
        double intensitet,
        int maksPunkter) {
}
```

`src/main/java/no/blokk/cosmetics/api/CosmeticEffect.java`:

```java
package no.blokk.cosmetics.api;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;

/**
 * En kosmetikk. Det finnes nøyaktig to implementasjoner — AmbientEffect og
 * BurstEffect — fordi kosmetikk beskrives som data, ikke som klasser.
 */
public interface CosmeticEffect {

    String id();

    CosmeticType type();

    Rarity rarity();

    Component visningsnavn();

    /** Ikonet i menyen. */
    Material ikon();

    void spill(EffectContext kontekst);
}
```

- [ ] **Step 2: Skriv `ParticleSpec`**

`src/main/java/no/blokk/cosmetics/effect/ParticleSpec.java`:

```java
package no.blokk.cosmetics.effect;

import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Hvordan én partikkel ser ut, og det eneste stedet i pluginen som kaller
 * Bukkits partikkel-API.
 *
 * <p>Vi sender ett punkt per pakke framfor å bruke Bukkits {@code count}. Det
 * er dyrere, men {@code count} sprer partiklene tilfeldig innenfor
 * offset-boksen, og da forsvinner formen på en spiral fullstendig.
 *
 * @param fastFarge RGB, eller null hvis partikkelen ikke er farget
 * @param regnbue   true hvis fargen skal følge mønsterets fase
 */
public record ParticleSpec(
        Particle partikkel,
        Integer fastFarge,
        boolean regnbue,
        Integer tilFarge,
        float stoerrelse,
        Material materiale,
        int antallPerPunkt,
        double offsetX,
        double offsetY,
        double offsetZ,
        double fart) {

    /** Sender ett punkt til alle seere. */
    public void send(List<Player> seere, Location punkt, double fase) {
        Object data = data(fase);
        for (Player seer : seere) {
            seer.spawnParticle(partikkel, punkt, antallPerPunkt,
                    offsetX, offsetY, offsetZ, fart, data);
        }
    }

    /** Partikkeldata for gjeldende fase, eller null for partikler uten data. */
    private Object data(double fase) {
        if (partikkel == Particle.DUST) {
            return new Particle.DustOptions(farge(fase), stoerrelse);
        }
        if (partikkel == Particle.DUST_COLOR_TRANSITION) {
            Color fra = farge(fase);
            Color til = tilFarge != null ? Color.fromRGB(tilFarge) : fra;
            return new Particle.DustTransition(fra, til, stoerrelse);
        }
        if (partikkel == Particle.ITEM && materiale != null) {
            return new ItemStack(materiale);
        }
        if ((partikkel == Particle.BLOCK || partikkel == Particle.FALLING_DUST)
                && materiale != null) {
            return materiale.createBlockData();
        }
        return null;
    }

    private Color farge(double fase) {
        if (regnbue) {
            return Color.fromRGB(ColorUtil.regnbue(fase));
        }
        return Color.fromRGB(fastFarge != null ? fastFarge : 0xFFFFFF);
    }
}
```

- [ ] **Step 3: Skriv `AmbientEffect`**

`src/main/java/no/blokk/cosmetics/effect/AmbientEffect.java`:

```java
package no.blokk.cosmetics.effect;

import java.util.List;
import net.kyori.adventure.text.Component;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.api.Rarity;
import org.bukkit.Location;
import org.bukkit.Material;

/**
 * Ambient-kosmetikk: et mønster tegnet med en partikkel.
 *
 * <p>Alle varianter av «spiral» deler denne klassen. Forskjellen mellom
 * smaragdspiral og flammespiral er to linjer YAML.
 */
public final class AmbientEffect implements CosmeticEffect {

    private final String id;
    private final Rarity rarity;
    private final Component navn;
    private final Material ikon;
    private final Pattern moenster;
    private final int antall;
    private final ParticleSpec partikkel;

    public AmbientEffect(String id, Rarity rarity, Component navn, Material ikon,
                         Pattern moenster, int antall, ParticleSpec partikkel) {
        this.id = id;
        this.rarity = rarity;
        this.navn = navn;
        this.ikon = ikon;
        this.moenster = moenster;
        this.antall = antall;
        this.partikkel = partikkel;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public CosmeticType type() {
        return CosmeticType.AMBIENT;
    }

    @Override
    public Rarity rarity() {
        return rarity;
    }

    @Override
    public Component visningsnavn() {
        return navn;
    }

    @Override
    public Material ikon() {
        return ikon;
    }

    public Pattern moenster() {
        return moenster;
    }

    public int antall() {
        return antall;
    }

    @Override
    public void spill(EffectContext k) {
        int oensket = Math.min(antall, k.maksPunkter());
        List<Vec3> punkter = PatternMath.punkter(moenster, k.tick(), oensket, k.intensitet());
        if (punkter.isEmpty() || k.seere().isEmpty()) {
            return;
        }

        double fase = k.tick() * 0.05;
        // Kun fotspor er retningsavhengige. De øvrige mønstrene er
        // rotasjonssymmetriske, så å rotere dem ville vært regnekraft uten effekt.
        boolean roter = moenster == Pattern.FOTSPOR;
        double kos = 1.0;
        double sin = 0.0;
        if (roter) {
            double radianer = Math.toRadians(k.yaw());
            kos = Math.cos(radianer);
            sin = Math.sin(radianer);
        }

        Location punkt = k.origo().clone();
        for (Vec3 v : punkter) {
            double x = roter ? v.x() * kos - v.z() * sin : v.x();
            double z = roter ? v.x() * sin + v.z() * kos : v.z();
            punkt.setX(k.origo().getX() + x);
            punkt.setY(k.origo().getY() + v.y());
            punkt.setZ(k.origo().getZ() + z);
            partikkel.send(k.seere(), punkt, fase);
        }
    }
}
```

- [ ] **Step 4: Skriv `BurstEffect`**

`src/main/java/no/blokk/cosmetics/effect/BurstEffect.java`:

```java
package no.blokk.cosmetics.effect;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.api.Rarity;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;

/**
 * Treff- og dødseffekter. Samme klasse for begge — forskjellen er antall,
 * radius, seer-avstand og eventuell lyd, som alt sammen står i config.
 */
public final class BurstEffect implements CosmeticEffect {

    private final String id;
    private final CosmeticType type;
    private final Rarity rarity;
    private final Component navn;
    private final Material ikon;
    private final BurstShape form;
    private final int antall;
    private final double radius;
    private final Sound lyd;
    private final ParticleSpec partikkel;

    public BurstEffect(String id, CosmeticType type, Rarity rarity, Component navn,
                       Material ikon, BurstShape form, int antall, double radius,
                       Sound lyd, ParticleSpec partikkel) {
        this.id = id;
        this.type = type;
        this.rarity = rarity;
        this.navn = navn;
        this.ikon = ikon;
        this.form = form;
        this.antall = antall;
        this.radius = radius;
        this.lyd = lyd;
        this.partikkel = partikkel;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public CosmeticType type() {
        return type;
    }

    @Override
    public Rarity rarity() {
        return rarity;
    }

    @Override
    public Component visningsnavn() {
        return navn;
    }

    @Override
    public Material ikon() {
        return ikon;
    }

    @Override
    public void spill(EffectContext k) {
        if (k.seere().isEmpty()) {
            return;
        }
        int oensket = Math.min(antall, k.maksPunkter());
        List<Vec3> punkter = BurstGeometry.punkter(
                form, oensket, radius, ThreadLocalRandom.current());

        double fase = k.tick() * 0.05;
        Location punkt = k.origo().clone();
        for (Vec3 v : punkter) {
            punkt.setX(k.origo().getX() + v.x());
            punkt.setY(k.origo().getY() + v.y());
            punkt.setZ(k.origo().getZ() + v.z());
            partikkel.send(k.seere(), punkt, fase);
        }

        if (lyd != null) {
            for (var seer : k.seere()) {
                seer.playSound(k.origo(), lyd, 0.7f, 1.0f);
            }
        }
    }
}
```

- [ ] **Step 5: Skriv `EffectFactory`**

`src/main/java/no/blokk/cosmetics/effect/EffectFactory.java`:

```java
package no.blokk.cosmetics.effect;

import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.EffectDefinition;
import no.blokk.cosmetics.config.PartikkelDefinisjon;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;

/**
 * Gjør en definisjon om til en kjørbar effekt.
 *
 * <p>Her, og bare her, oversettes navn fra YAML til Bukkit-typer. Ugyldige navn
 * gir {@link IllegalArgumentException}, som kalleren logger som en hoppet-over
 * oppføring framfor å la den velte hele katalogen.
 */
public final class EffectFactory {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private EffectFactory() {
    }

    public static CosmeticEffect bygg(EffectDefinition d) {
        Component navn = MM.deserialize(d.navn());
        Material ikon = materiale(d.ikon(), "ikon");
        ParticleSpec spec = partikkel(d.partikkel());

        if (d.type() == CosmeticType.AMBIENT) {
            return new AmbientEffect(d.id(), d.rarity(), navn, ikon,
                    d.moenster(), d.antall(), spec);
        }
        return new BurstEffect(d.id(), d.type(), d.rarity(), navn, ikon,
                d.form(), d.antall(), d.radius(), lyd(d.lyd()), spec);
    }

    private static ParticleSpec partikkel(PartikkelDefinisjon p) {
        Particle partikkel;
        try {
            partikkel = Particle.valueOf(p.partikkel());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "'" + p.partikkel() + "' er ikke en kjent partikkel");
        }

        boolean regnbue = "rainbow".equalsIgnoreCase(p.farge());
        Integer fastFarge = (p.farge() == null || regnbue) ? null : ColorUtil.fraHex(p.farge());
        Integer tilFarge = p.tilFarge() == null ? null : ColorUtil.fraHex(p.tilFarge());
        Material materiale = p.materiale() == null ? null : materiale(p.materiale(), "material");

        return new ParticleSpec(partikkel, fastFarge, regnbue, tilFarge,
                (float) p.stoerrelse(), materiale, p.antallPerPunkt(),
                p.offsetX(), p.offsetY(), p.offsetZ(), p.fart());
    }

    private static Material materiale(String navn, String felt) {
        Material m = Material.matchMaterial(navn);
        if (m == null) {
            throw new IllegalArgumentException("'" + navn + "' er ikke et kjent " + felt);
        }
        return m;
    }

    /**
     * Slår opp en lyd. Godtar både {@code ENTITY_WITHER_SPAWN} og
     * {@code entity.wither.spawn}, siden begge skrivemåter er utbredt.
     */
    private static Sound lyd(String navn) {
        if (navn == null || navn.isBlank()) {
            return null;
        }
        String noekkel = navn.trim().toLowerCase(Locale.ROOT).replace('_', '.');
        Sound s = Registry.SOUNDS.get(NamespacedKey.minecraft(noekkel));
        if (s == null) {
            throw new IllegalArgumentException("'" + navn + "' er ikke en kjent lyd");
        }
        return s;
    }
}
```

- [ ] **Step 6: Skriv de feilende testene for `CosmeticRegistry`**

Registeret testes med en minimal falsk effekt, slik at testen aldri trenger Bukkit-typer.

`src/test/java/no/blokk/cosmetics/effect/CosmeticRegistryTest.java`:

```java
package no.blokk.cosmetics.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.kyori.adventure.text.Component;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.api.Rarity;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class CosmeticRegistryTest {

    /** Minimal effekt. Rører aldri Bukkit, så testen trenger ingen server. */
    private record Falsk(String id, CosmeticType type, Rarity rarity)
            implements CosmeticEffect {

        @Override
        public Component visningsnavn() {
            return null;
        }

        @Override
        public Material ikon() {
            return null;
        }

        @Override
        public void spill(EffectContext kontekst) {
            // gjør ingenting
        }
    }

    private CosmeticEffect e(String id, CosmeticType type, Rarity rarity) {
        return new Falsk(id, type, rarity);
    }

    @Test
    void finnerEffektPaaId() {
        CosmeticRegistry r = new CosmeticRegistry(
                List.of(e("a", CosmeticType.AMBIENT, Rarity.VANLIG)));
        assertEquals("a", r.finn("a").orElseThrow().id());
    }

    @Test
    void ukjentIdGirTomt() {
        CosmeticRegistry r = new CosmeticRegistry(List.of());
        assertTrue(r.finn("finnes_ikke").isEmpty());
    }

    @Test
    void oppslagErUfoelsomtForStoreBokstaver() {
        CosmeticRegistry r = new CosmeticRegistry(
                List.of(e("smaragd_spiral", CosmeticType.AMBIENT, Rarity.VANLIG)));
        assertTrue(r.finn("SMARAGD_SPIRAL").isPresent());
    }

    @Test
    void nullIdGirTomt() {
        assertTrue(new CosmeticRegistry(List.of()).finn(null).isEmpty());
    }

    @Test
    void filtrererPaaType() {
        CosmeticRegistry r = new CosmeticRegistry(List.of(
                e("a", CosmeticType.AMBIENT, Rarity.VANLIG),
                e("h", CosmeticType.HIT, Rarity.VANLIG),
                e("d", CosmeticType.DEATH, Rarity.VANLIG)));
        assertEquals(1, r.avType(CosmeticType.AMBIENT).size());
        assertEquals("h", r.avType(CosmeticType.HIT).getFirst().id());
    }

    @Test
    void tomTypeGirTomListe() {
        CosmeticRegistry r = new CosmeticRegistry(
                List.of(e("a", CosmeticType.AMBIENT, Rarity.VANLIG)));
        assertTrue(r.avType(CosmeticType.DEATH).isEmpty());
    }

    @Test
    void sorteresEtterSjeldenhetSaaId() {
        // Menyen skal se lik ut hver gang, uavhengig av rekkefølgen i YAML.
        CosmeticRegistry r = new CosmeticRegistry(List.of(
                e("z_vanlig", CosmeticType.AMBIENT, Rarity.VANLIG),
                e("legendarisk", CosmeticType.AMBIENT, Rarity.LEGENDARISK),
                e("a_vanlig", CosmeticType.AMBIENT, Rarity.VANLIG),
                e("episk", CosmeticType.AMBIENT, Rarity.EPISK)));

        assertEquals(List.of("a_vanlig", "z_vanlig", "episk", "legendarisk"),
                r.avType(CosmeticType.AMBIENT).stream().map(CosmeticEffect::id).toList());
    }

    @Test
    void stoerrelseTellerAlt() {
        CosmeticRegistry r = new CosmeticRegistry(List.of(
                e("a", CosmeticType.AMBIENT, Rarity.VANLIG),
                e("h", CosmeticType.HIT, Rarity.VANLIG)));
        assertEquals(2, r.stoerrelse());
    }

    @Test
    void listeneErUforanderlige() {
        CosmeticRegistry r = new CosmeticRegistry(
                List.of(e("a", CosmeticType.AMBIENT, Rarity.VANLIG)));
        List<CosmeticEffect> liste = r.avType(CosmeticType.AMBIENT);
        assertThrows(UnsupportedOperationException.class, () -> liste.add(null));
    }

    @Test
    void alleIderKanListes() {
        CosmeticRegistry r = new CosmeticRegistry(List.of(
                e("a", CosmeticType.AMBIENT, Rarity.VANLIG),
                e("b", CosmeticType.HIT, Rarity.VANLIG)));
        assertEquals(List.of("a", "b"), r.alleIder().stream().sorted().toList());
    }
}
```

- [ ] **Step 7: Kjør testene og bekreft at de feiler**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: kompileringsfeil, `CosmeticRegistry` finnes ikke.

- [ ] **Step 8: Skriv `CosmeticRegistry`**

`src/main/java/no/blokk/cosmetics/effect/CosmeticRegistry.java`:

```java
package no.blokk.cosmetics.effect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;

/**
 * Uforanderlig oppslag fra id til effekt.
 *
 * <p>Listene per kategori sorteres etter sjeldenhet og deretter id, slik at
 * menyen ser lik ut hver gang uavhengig av rekkefølgen i YAML.
 */
public final class CosmeticRegistry {

    private static final Comparator<CosmeticEffect> REKKEFOELGE =
            Comparator.comparing((CosmeticEffect e) -> e.rarity().ordinal())
                    .thenComparing(CosmeticEffect::id);

    private final Map<String, CosmeticEffect> perId = new LinkedHashMap<>();
    private final Map<CosmeticType, List<CosmeticEffect>> perType =
            new EnumMap<>(CosmeticType.class);

    public CosmeticRegistry(List<CosmeticEffect> effekter) {
        Map<CosmeticType, List<CosmeticEffect>> samlet = new EnumMap<>(CosmeticType.class);
        for (CosmeticType t : CosmeticType.values()) {
            samlet.put(t, new ArrayList<>());
        }
        for (CosmeticEffect e : effekter) {
            perId.put(e.id().toLowerCase(Locale.ROOT), e);
            samlet.get(e.type()).add(e);
        }
        for (CosmeticType t : CosmeticType.values()) {
            List<CosmeticEffect> liste = samlet.get(t);
            liste.sort(REKKEFOELGE);
            perType.put(t, List.copyOf(liste));
        }
    }

    public Optional<CosmeticEffect> finn(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(perId.get(id.toLowerCase(Locale.ROOT)));
    }

    public List<CosmeticEffect> avType(CosmeticType type) {
        return perType.getOrDefault(type, List.of());
    }

    public Set<String> alleIder() {
        return Set.copyOf(perId.keySet());
    }

    public int stoerrelse() {
        return perId.size();
    }
}
```

- [ ] **Step 9: Kjør testene og bekreft at de passerer**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: alle tester i `CosmeticRegistryTest` grønne.

Merk: `alleIder()` returnerer små bokstaver, siden det er nøklene i kartet. Testen `alleIderKanListes` bruker allerede små id-er, så den passerer.

- [ ] **Step 10: Commit**

```bash
git add -A
git commit -m "Legg til effektlaget og registeret"
```

---

### Task 10: Opplåsning, seere og den sentrale tasken

Leveranse: ambient-kosmetikk tegnes faktisk på en server, med alle fire budsjettene aktive.

Spec § 6 og § 9. Dette er den eneste repeterende tasken i hele pluginen.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/player/UnlockService.java`
- Create: `src/main/java/no/blokk/cosmetics/render/VanishService.java`
- Create: `src/main/java/no/blokk/cosmetics/render/ViewerResolver.java`
- Create: `src/main/java/no/blokk/cosmetics/render/AmbientTask.java`
- Test: `src/test/java/no/blokk/cosmetics/player/UnlockServiceTest.java`

**Interfaces:**
- Consumes: `CosmeticRegistry` (Task 9), `ProfileManager` (Task 8), `PluginConfig` (Task 6), `ParticleBudget` og `CooldownTracker` (Task 3)
- Produces:
  - `static String UnlockService.permissionFor(String id)` → `"blokkcosmetics.cosmetic." + id`
  - `boolean UnlockService.harLaastOpp(Player, CosmeticEffect)`
  - `void UnlockService.registrerPermissions()` / `void avregistrerPermissions()`
  - `VanishService(Logger)` med `boolean erSkjult(Player)`, `boolean kanSe(Player seer, Player kilde)`, `boolean aktiv()`
  - `List<Player> ViewerResolver.finnSeere(Player kilde, double avstand, int maksSeere)`
  - `List<Player> ViewerResolver.finnSeere(Location origo, double avstand, Player kilde)`
  - `AmbientTask(...)` med `void start()` og `void stopp()`

- [ ] **Step 1: Skriv den feilende testen for `UnlockService`**

Kun navnebyggingen er Bukkit-fri og dermed testbar. Resten verifiseres manuelt.

`src/test/java/no/blokk/cosmetics/player/UnlockServiceTest.java`:

```java
package no.blokk.cosmetics.player;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class UnlockServiceTest {

    @Test
    void byggerPermissionMedRiktigPrefiks() {
        assertEquals("blokkcosmetics.cosmetic.smaragd_spiral",
                UnlockService.permissionFor("smaragd_spiral"));
    }

    @Test
    void tvingerSmaaBokstaver() {
        // LuckPerms behandler permissions som små bokstaver; ellers ville
        // en id med store bokstaver aldri kunne låses opp.
        assertEquals("blokkcosmetics.cosmetic.void_helix",
                UnlockService.permissionFor("VOID_HELIX"));
    }

    @Test
    void wildcardErDokumentert() {
        assertEquals("blokkcosmetics.cosmetic.*", UnlockService.WILDCARD);
    }
}
```

- [ ] **Step 2: Kjør testen og bekreft at den feiler**

```powershell
.\gradlew.bat test --no-daemon
```

Forventet: kompileringsfeil, `UnlockService` finnes ikke.

- [ ] **Step 3: Skriv `UnlockService`**

`src/main/java/no/blokk/cosmetics/player/UnlockService.java`:

```java
package no.blokk.cosmetics.player;

import java.util.Locale;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;

/**
 * Opplåsning er utelukkende permissions. Det finnes ingen unlocks-tabell —
 * Kosmetikkkista vil tildele tilgang via LuckPerms og rører aldri databasen vår.
 *
 * <p>Permissions registreres dynamisk fra katalogen, slik at LuckPerms kan
 * tab-complete dem.
 */
public final class UnlockService {

    public static final String PREFIKS = "blokkcosmetics.cosmetic.";
    public static final String WILDCARD = PREFIKS + "*";

    private final CosmeticRegistry register;

    public UnlockService(CosmeticRegistry register) {
        this.register = register;
    }

    public static String permissionFor(String id) {
        return PREFIKS + id.toLowerCase(Locale.ROOT);
    }

    public boolean harLaastOpp(Player spiller, CosmeticEffect effekt) {
        return spiller.hasPermission(WILDCARD)
                || spiller.hasPermission(permissionFor(effekt.id()));
    }

    /** Registrerer én permission per kosmetikk. Kalles ved oppstart og reload. */
    public void registrerPermissions() {
        var sjef = Bukkit.getPluginManager();
        for (String id : register.alleIder()) {
            String navn = permissionFor(id);
            if (sjef.getPermission(navn) == null) {
                sjef.addPermission(new Permission(navn,
                        "Låser opp kosmetikken " + id, PermissionDefault.FALSE));
            }
        }
        if (sjef.getPermission(WILDCARD) == null) {
            sjef.addPermission(new Permission(WILDCARD,
                    "Låser opp all kosmetikk", PermissionDefault.OP));
        }
    }

    /** Fjerner registrerte permissions. Kalles før reload så gamle id-er ikke henger igjen. */
    public void avregistrerPermissions() {
        var sjef = Bukkit.getPluginManager();
        for (String id : register.alleIder()) {
            sjef.removePermission(permissionFor(id));
        }
    }
}
```

- [ ] **Step 4: Kjør testen og bekreft at den passerer**

```powershell
.\gradlew.bat test --no-daemon
```

- [ ] **Step 5: Skriv `VanishService`**

Serveren kjører **PremiumVanish**, og det må håndteres eksplisitt. En vanish'et staff-spiller er usynlig for klienten, men `getNearbyPlayers` returnerer hen fortsatt — så uten dette ville en usynlig admin med smaragdspiral gått rundt og avslørt seg selv med en søyle av partikler. Det er en reell lekkasje, ikke bare kosmetisk støy.

To bevisste valg her:

**Refleksjon framfor byggavhengighet.** PremiumVanish-API-et distribueres via JitPack uten pålitelige tags, og dokumentasjonen er tydelig på at API-jaren aldri skal shades inn — den følger med PremiumVanish selv. En pinnet versjon ville altså vært både skjør å bygge og feil å pakke. Refleksjon med cachede `Method`-objekter gir oss samme oppførsel uten å binde bygget til et artefakt vi ikke kontrollerer.

**Rask sti når ingen er vanish'et.** Vi sjekker først om *kilden* er skjult. Er hen ikke det — altså praktisk talt alltid — gjøres ingen filtrering per seer i det hele tatt. Refleksjonskostnaden treffer bare det sjeldne tilfellet.

Vi bruker `canSee` framfor å bare skjule effekten helt, slik at staff som ser hverandre i vanish også ser hverandres kosmetikk.

`src/main/java/no/blokk/cosmetics/render/VanishService.java`:

```java
package no.blokk.cosmetics.render;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;

/**
 * Integrasjon mot PremiumVanish og SuperVanish.
 *
 * <p>En vanish'et spiller er usynlig for klienten, men ligger fortsatt i
 * {@code getNearbyPlayers}. Uten denne sjekken ville kosmetikken deres avslørt
 * dem — en usynlig admin med partikler rundt seg er ikke usynlig.
 *
 * <p>Bindes med refleksjon framfor en byggavhengighet: API-jaren skal ifølge
 * PremiumVanish aldri shades inn, og den er ikke pålitelig versjonert på
 * JitPack. {@link Method}-objektene slås opp én gang ved oppstart.
 */
public final class VanishService {

    private final Logger logg;
    private Method erUsynlig;
    private Method kanSeMetode;

    public VanishService(Logger logg) {
        this.logg = logg;
        bind();
    }

    private void bind() {
        if (Bukkit.getPluginManager().getPlugin("PremiumVanish") == null
                && Bukkit.getPluginManager().getPlugin("SuperVanish") == null) {
            logg.info("PremiumVanish ikke funnet. Bruker metadata-fallback for vanish.");
            return;
        }
        try {
            Class<?> api = Class.forName("de.myzelyam.api.vanish.VanishAPI");
            erUsynlig = api.getMethod("isInvisible", Player.class);
            kanSeMetode = api.getMethod("canSee", Player.class, Player.class);
            logg.info("Koblet mot PremiumVanish-API-et.");
        } catch (ReflectiveOperationException e) {
            // Ikke fatalt: metadata-fallbacken dekker det viktigste tilfellet.
            logg.log(Level.WARNING,
                    "Fant PremiumVanish, men ikke API-et. Bruker metadata-fallback.", e);
            erUsynlig = null;
            kanSeMetode = null;
        }
    }

    /** True hvis API-et er koblet opp. Kun til logging og manuell verifisering. */
    public boolean aktiv() {
        return erUsynlig != null;
    }

    /**
     * Er spilleren skjult? Faller tilbake på {@code vanished}-metadataen, som
     * PremiumVanish, SuperVanish og EssentialsX alle setter.
     */
    public boolean erSkjult(Player spiller) {
        if (erUsynlig != null) {
            try {
                return (boolean) erUsynlig.invoke(null, spiller);
            } catch (ReflectiveOperationException e) {
                // Ikke logg per kall: dette skjer i render-løkka.
                erUsynlig = null;
            }
        }
        for (MetadataValue verdi : spiller.getMetadata("vanished")) {
            if (verdi.asBoolean()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Får {@code seer} lov til å se {@code kilde}? Kalles kun når kilden faktisk
     * er skjult, så refleksjonen koster ingenting i normal drift.
     *
     * <p>Uten API-et er svaret nei for alle andre enn spilleren selv — det er
     * den trygge tolkningen, siden å gjette feil her lekker en vanish.
     */
    public boolean kanSe(Player seer, Player kilde) {
        if (seer.equals(kilde)) {
            return true;
        }
        if (kanSeMetode != null) {
            try {
                return (boolean) kanSeMetode.invoke(null, seer, kilde);
            } catch (ReflectiveOperationException e) {
                kanSeMetode = null;
            }
        }
        return seer.canSee(kilde);
    }
}
```

- [ ] **Step 6: Skriv `ViewerResolver`**

`src/main/java/no/blokk/cosmetics/render/ViewerResolver.java`:

```java
package no.blokk.cosmetics.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import no.blokk.cosmetics.player.ProfileManager;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Finner hvem som skal se en effekt.
 *
 * <p>Kostnaden ved kosmetikk er punkter <em>ganger</em> seere, så uten et tak
 * vokser lasten kvadratisk når spillere samler seg — altså nøyaktig under en
 * clanfight. Derfor kappes ambient til de nærmeste seerne.
 */
public final class ViewerResolver {

    private final ProfileManager profiler;
    private final VanishService vanish;

    public ViewerResolver(ProfileManager profiler, VanishService vanish) {
        this.profiler = profiler;
        this.vanish = vanish;
    }

    /**
     * Seere for en ambient-effekt. Kilden ser alltid sin egen kosmetikk og
     * teller ikke mot taket — ellers ville en spiller midt i en folkemengde
     * mistet nettopp den effekten hen har låst opp.
     */
    public List<Player> finnSeere(Player kilde, double avstand, int maksSeere) {
        Location origo = kilde.getLocation();
        // Rask sti: er kilden ikke vanish'et, spør vi aldri per seer.
        boolean skjult = vanish.erSkjult(kilde);
        List<Player> naere = new ArrayList<>();

        for (Player p : kilde.getWorld().getNearbyPlayers(origo, avstand)) {
            if (p.equals(kilde) || !oensker(p)) {
                continue;
            }
            if (skjult && !vanish.kanSe(p, kilde)) {
                continue;
            }
            naere.add(p);
        }

        if (naere.size() > maksSeere) {
            naere.sort(Comparator.comparingDouble(
                    p -> p.getLocation().distanceSquared(origo)));
            naere = new ArrayList<>(naere.subList(0, maksSeere));
        }

        naere.add(kilde);
        return naere;
    }

    /**
     * Seere for en burst-effekt på et sted. Ingen seer-tak: treff og død er
     * sjeldne nok til at de ikke trenger det, og en dødseffekt bør sees av alle
     * som står rundt.
     *
     * @param kilde spilleren effekten tilhører — inkluderes alltid, og avgjør
     *              vanish-filtreringen
     */
    public List<Player> finnSeere(Location origo, double avstand, Player kilde) {
        boolean skjult = kilde != null && vanish.erSkjult(kilde);
        List<Player> ut = new ArrayList<>();

        for (Player p : origo.getWorld().getNearbyPlayers(origo, avstand)) {
            if (!oensker(p)) {
                continue;
            }
            if (skjult && !vanish.kanSe(p, kilde)) {
                continue;
            }
            ut.add(p);
        }

        if (kilde != null && kilde.isOnline() && !ut.contains(kilde)) {
            ut.add(kilde);
        }
        return ut;
    }

    /** Vil denne spilleren i det hele tatt se andres kosmetikk? */
    private boolean oensker(Player p) {
        return p.getGameMode() != GameMode.SPECTATOR
                && !profiler.hent(p.getUniqueId()).skjulAndre();
    }
}
```

Merk at `erSkjult` kalles **én gang per effekt**, ikke per seer. I normal drift er svaret nei, og da gjøres ingen vanish-arbeid overhodet.

- [ ] **Step 7: Skriv `AmbientTask`**

`src/main/java/no/blokk/cosmetics/render/AmbientTask.java`:

```java
package no.blokk.cosmetics.render;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.combat.CooldownTracker;
import no.blokk.cosmetics.config.PluginConfig;
import no.blokk.cosmetics.effect.AmbientEffect;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.effect.Pattern;
import no.blokk.cosmetics.player.PlayerCosmeticProfile;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.player.UnlockService;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Den eneste repeterende tasken i pluginen.
 *
 * <p>Én løkke over spillere med valgt ambient-kosmetikk. Ingen task per spiller,
 * ingen {@code PlayerMoveEvent} — fotspor avgjøres ved å sammenligne posisjon
 * mot forrige render, som er gratis sammenlignet med et move-listener på en
 * PvP-server.
 */
public final class AmbientTask implements Runnable {

    /** Hvor ofte permissions revalideres, i ticks. */
    private static final long REVALIDER_INTERVALL = 100L;
    /** Hvor langt spilleren må ha flyttet seg for at fotspor skal tegnes. */
    private static final double BEVEGELSE_TERSKEL_KVADRERT = 0.0025;

    private final Plugin plugin;
    private final PluginConfig config;
    private final CosmeticRegistry register;
    private final ProfileManager profiler;
    private final UnlockService opplaasing;
    private final ViewerResolver seere;
    private final ParticleBudget budsjett;
    private final CooldownTracker combatTag;
    private final Logger logg;

    private final Map<UUID, Location> sisteSted = new HashMap<>();
    private long tick;
    private BukkitTask oppgave;
    private boolean harLoggetFeil;

    public AmbientTask(Plugin plugin, PluginConfig config, CosmeticRegistry register,
                       ProfileManager profiler, UnlockService opplaasing,
                       ViewerResolver seere, ParticleBudget budsjett,
                       CooldownTracker combatTag, Logger logg) {
        this.plugin = plugin;
        this.config = config;
        this.register = register;
        this.profiler = profiler;
        this.opplaasing = opplaasing;
        this.seere = seere;
        this.budsjett = budsjett;
        this.combatTag = combatTag;
        this.logg = logg;
    }

    public void start() {
        long intervall = config.ytelse().ambientIntervalTicks();
        oppgave = Bukkit.getScheduler().runTaskTimer(plugin, this, intervall, intervall);
    }

    public void stopp() {
        if (oppgave != null) {
            oppgave.cancel();
            oppgave = null;
        }
        sisteSted.clear();
    }

    @Override
    public void run() {
        long intervall = config.ytelse().ambientIntervalTicks();
        tick += intervall;
        boolean skalRevalidere = tick % REVALIDER_INTERVALL < intervall;

        for (Player spiller : Bukkit.getOnlinePlayers()) {
            try {
                tegnFor(spiller, skalRevalidere);
            } catch (Exception e) {
                // Et unntak for én spiller skal aldri stoppe kosmetikken for alle.
                if (!harLoggetFeil) {
                    harLoggetFeil = true;
                    logg.log(Level.WARNING, "Feil under rendering for "
                            + spiller.getName() + ". Videre feil undertrykkes.", e);
                }
            }
        }

        if (skalRevalidere) {
            combatTag.ryddUtloepte();
            sisteSted.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        }
    }

    private void tegnFor(Player spiller, boolean skalRevalidere) {
        PlayerCosmeticProfile profil = profiler.hent(spiller.getUniqueId());
        String id = profil.valg(CosmeticType.AMBIENT).orElse(null);
        if (id == null) {
            return;
        }

        CosmeticEffect effekt = register.finn(id).orElse(null);
        if (effekt == null) {
            // Kosmetikken er fjernet fra katalogen siden valget ble gjort.
            profil.fjern(CosmeticType.AMBIENT);
            profiler.lagre(spiller.getUniqueId());
            return;
        }

        if (skalRevalidere && !opplaasing.harLaastOpp(spiller, effekt)) {
            profil.fjern(CosmeticType.AMBIENT);
            profiler.lagre(spiller.getUniqueId());
            return;
        }

        if (spiller.getGameMode() == GameMode.SPECTATOR
                || !config.verdenTillatt(spiller.getWorld().getName())) {
            return;
        }

        Location naa = spiller.getLocation();
        if (effekt instanceof AmbientEffect ambient
                && ambient.moenster() == Pattern.FOTSPOR
                && !harBevegetSeg(spiller, naa)) {
            return;
        }
        sisteSted.put(spiller.getUniqueId(), naa.clone());

        double intensitet = combatTag.erAktiv(spiller.getUniqueId())
                ? config.ytelse().combatIntensitet()
                : 1.0;

        int oensket = Math.min(oenskedeAntall(effekt), config.ytelse().maksPunkterPerEffekt());
        int innvilget = budsjett.tillat(spiller.getUniqueId(), oensket);
        if (innvilget <= 0) {
            return;
        }

        List<Player> mottakere = seere.finnSeere(spiller,
                config.ytelse().synsavstand(), config.ytelse().maksSeerePerEffekt());

        effekt.spill(new EffectContext(naa, naa.getYaw(), mottakere,
                tick, intensitet, innvilget));
    }

    private int oenskedeAntall(CosmeticEffect effekt) {
        return effekt instanceof AmbientEffect a
                ? a.antall()
                : config.ytelse().maksPunkterPerEffekt();
    }

    private boolean harBevegetSeg(Player spiller, Location naa) {
        Location forrige = sisteSted.get(spiller.getUniqueId());
        if (forrige == null || !forrige.getWorld().equals(naa.getWorld())) {
            return false;
        }
        return spiller.isOnGround()
                && forrige.distanceSquared(naa) > BEVEGELSE_TERSKEL_KVADRERT;
    }
}
```

- [ ] **Step 8: Bygg og commit**

```powershell
.\gradlew.bat build --no-daemon
```

```bash
git add -A
git commit -m "Legg til opplaasing, vanish-integrasjon, seerutvalg og render-tasken"
```

---

### Task 11: Treff- og dødseffekter

Leveranse: kosmetikk vises når du treffer noen, og der du dreper noen.

Spec § 8. Begge er event-drevne og deltar ikke i den periodiske løkken. Treffeffekten er også stedet combat-taggen settes.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/listener/CombatListener.java`
- Create: `src/main/java/no/blokk/cosmetics/listener/DeathListener.java`
- Create: `src/main/java/no/blokk/cosmetics/listener/ConnectionListener.java`

**Interfaces:**
- Consumes: `CosmeticRegistry`, `ProfileManager`, `UnlockService`, `ViewerResolver`, `CooldownTracker`, `PluginConfig`, `ParticleBudget`
- Produces: tre `Listener`-implementasjoner som registreres i Task 15

- [ ] **Step 1: Skriv `CombatListener`**

`src/main/java/no/blokk/cosmetics/listener/CombatListener.java`:

```java
package no.blokk.cosmetics.listener;

import java.util.List;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.combat.CooldownTracker;
import no.blokk.cosmetics.config.PluginConfig;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.player.UnlockService;
import no.blokk.cosmetics.render.ViewerResolver;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/**
 * Treffeffekter og combat-tag.
 *
 * <p>Cooldownen er det som gjør dette forsvarlig i PvP: uten den ville høy CPS
 * produsert et partikkelbyge per klikk.
 */
public final class CombatListener implements Listener {

    private final PluginConfig config;
    private final CosmeticRegistry register;
    private final ProfileManager profiler;
    private final UnlockService opplaasing;
    private final ViewerResolver seere;
    private final CooldownTracker combatTag;
    private final CooldownTracker treffCooldown;

    public CombatListener(PluginConfig config, CosmeticRegistry register,
                          ProfileManager profiler, UnlockService opplaasing,
                          ViewerResolver seere, CooldownTracker combatTag,
                          CooldownTracker treffCooldown) {
        this.config = config;
        this.register = register;
        this.profiler = profiler;
        this.opplaasing = opplaasing;
        this.seere = seere;
        this.combatTag = combatTag;
        this.treffCooldown = treffCooldown;
    }

    /**
     * MONITOR + ignoreCancelled: vi vil se det endelige utfallet og aldri påvirke
     * det. En avbrutt skade skal ikke gi partikler.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void paaSkade(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player offer)
                || !(event.getDamager() instanceof Player angriper)) {
            return;
        }

        combatTag.forny(angriper.getUniqueId());
        combatTag.forny(offer.getUniqueId());

        if (!config.verdenTillatt(offer.getWorld().getName())) {
            return;
        }
        if (!treffCooldown.proevBruk(angriper.getUniqueId())) {
            return;
        }

        String id = profiler.hent(angriper.getUniqueId()).valg(CosmeticType.HIT).orElse(null);
        if (id == null) {
            return;
        }
        CosmeticEffect effekt = register.finn(id).orElse(null);
        if (effekt == null || !opplaasing.harLaastOpp(angriper, effekt)) {
            return;
        }

        // Brystposisjon framfor føttene: det er der treffet oppleves.
        Location origo = offer.getLocation().clone().add(0.0, 1.0, 0.0);
        List<Player> mottakere = seere.finnSeere(origo,
                config.ytelse().synsavstand(), angriper);

        effekt.spill(new EffectContext(origo, offer.getLocation().getYaw(), mottakere,
                0L, 1.0, config.ytelse().maksPunkterPerEffekt() * 2));
    }
}
```

Merk taket `maksPunkterPerEffekt * 2`: treffeffekter er kortvarige og har sin egen cooldown, så de tåler litt mer enn ambient uten å true budsjettet.

Merk også at `angriper` sendes som `kilde` til `finnSeere`. Det er ikke bare for å garantere at angriperen ser sin egen effekt — det er også parameteren `ViewerResolver` bruker til vanish-filtrering (Task 10). En vanish'et angriper får dermed treffeffekten vist kun til dem som faktisk kan se hen. Det samme gjelder `drapsmann` i `DeathListener`.

- [ ] **Step 2: Skriv `DeathListener`**

`src/main/java/no/blokk/cosmetics/listener/DeathListener.java`:

```java
package no.blokk.cosmetics.listener;

import java.util.List;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.config.PluginConfig;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.player.UnlockService;
import no.blokk.cosmetics.render.ViewerResolver;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Dødseffekter.
 *
 * <p>Effekten tilhører <em>drapsmannen</em>, men vises der offeret døde. Den
 * har ingen budsjettbøtte: død er sjelden nok i seg selv, og hadde den delt
 * bøtte med ambient, kunne en travel ambient-effekt sultet den ut akkurat i
 * sekundet den skulle vises.
 */
public final class DeathListener implements Listener {

    private final PluginConfig config;
    private final CosmeticRegistry register;
    private final ProfileManager profiler;
    private final UnlockService opplaasing;
    private final ViewerResolver seere;

    public DeathListener(PluginConfig config, CosmeticRegistry register,
                         ProfileManager profiler, UnlockService opplaasing,
                         ViewerResolver seere) {
        this.config = config;
        this.register = register;
        this.profiler = profiler;
        this.opplaasing = opplaasing;
        this.seere = seere;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void paaDoed(PlayerDeathEvent event) {
        Player offer = event.getEntity();
        Player drapsmann = offer.getKiller();
        if (drapsmann == null || drapsmann.equals(offer)) {
            return;
        }
        if (!config.verdenTillatt(offer.getWorld().getName())) {
            return;
        }

        String id = profiler.hent(drapsmann.getUniqueId()).valg(CosmeticType.DEATH).orElse(null);
        if (id == null) {
            return;
        }
        CosmeticEffect effekt = register.finn(id).orElse(null);
        if (effekt == null || !opplaasing.harLaastOpp(drapsmann, effekt)) {
            return;
        }

        Location origo = offer.getLocation().clone().add(0.0, 1.0, 0.0);
        List<Player> mottakere = seere.finnSeere(origo,
                config.ytelse().doedsavstand(), drapsmann);

        // Dødseffekter er sjeldne, så de får hele antallet fra config.
        effekt.spill(new EffectContext(origo, 0.0f, mottakere, 0L, 1.0, Integer.MAX_VALUE));
    }
}
```

- [ ] **Step 3: Skriv `ConnectionListener`**

`src/main/java/no/blokk/cosmetics/listener/ConnectionListener.java`:

```java
package no.blokk.cosmetics.listener;

import java.util.UUID;
import no.blokk.cosmetics.combat.CooldownTracker;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.render.ParticleBudget;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Laster profilen ved join og rydder alt spiller-bundet minne ved quit. */
public final class ConnectionListener implements Listener {

    private final ProfileManager profiler;
    private final ParticleBudget budsjett;
    private final CooldownTracker combatTag;
    private final CooldownTracker treffCooldown;

    public ConnectionListener(ProfileManager profiler, ParticleBudget budsjett,
                              CooldownTracker combatTag, CooldownTracker treffCooldown) {
        this.profiler = profiler;
        this.budsjett = budsjett;
        this.combatTag = combatTag;
        this.treffCooldown = treffCooldown;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void paaJoin(PlayerJoinEvent event) {
        profiler.lastInn(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void paaQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        profiler.lagreOgGlem(id);
        budsjett.glem(id);
        combatTag.glem(id);
        treffCooldown.glem(id);
    }
}
```

- [ ] **Step 4: Bygg og commit**

```powershell
.\gradlew.bat build --no-daemon
```

```bash
git add -A
git commit -m "Legg til treff-, doeds- og tilkoblingslyttere"
```

---

### Task 12: Meldingssystemet

Leveranse: all spillervendt tekst hentes fra `messages.yml`, og fila auto-oppgraderes uten å overskrive brukerens endringer.

Spec § 12.3. Flettelogikken ble testet i Task 6; her kobles den til fil og MiniMessage.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/config/Messages.java`

**Interfaces:**
- Consumes: `MessageMerge` (Task 6), `Rarity` (Task 5)
- Produces:
  - `static Messages last(Plugin plugin)` — fletter inn manglende nøkler og lagrer fila
  - `Component hent(String noekkel, TagResolver... erstatninger)`
  - `Component rarityNavn(Rarity rarity)`
  - `void send(CommandSender mottaker, String noekkel, TagResolver... erstatninger)`
  - `static TagResolver plassholder(String navn, String verdi)` og `static TagResolver plassholder(String navn, Component verdi)`

- [ ] **Step 1: Skriv `Messages`**

`src/main/java/no/blokk/cosmetics/config/Messages.java`:

```java
package no.blokk.cosmetics.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import no.blokk.cosmetics.api.Rarity;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/**
 * All spillervendt tekst.
 *
 * <p>Fila auto-oppgraderes ved oppstart: nøkler som er kommet til i en ny
 * versjon fylles inn med standardverdi, mens alt brukeren har endret står
 * urørt. Uten dette ville hver nye funksjon gitt «manglende melding»-feil for
 * alle som har tilpasset fila si.
 */
public final class Messages {

    private static final String FILNAVN = "messages.yml";
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final YamlConfiguration data;
    private final Component prefiks;

    private Messages(YamlConfiguration data) {
        this.data = data;
        this.prefiks = MM.deserialize(data.getString("prefix", ""));
    }

    public static Messages last(Plugin plugin) {
        File fil = new File(plugin.getDataFolder(), FILNAVN);
        YamlConfiguration standard = standardFraJar(plugin);

        YamlConfiguration eksisterende = fil.exists()
                ? YamlConfiguration.loadConfiguration(fil)
                : new YamlConfiguration();

        MessageMerge.Resultat resultat =
                MessageMerge.flett(tilKart(eksisterende), tilKart(standard));

        YamlConfiguration flettet = new YamlConfiguration();
        for (Map.Entry<String, Object> post : resultat.flettet().entrySet()) {
            flettet.set(post.getKey(), post.getValue());
        }

        if (!resultat.lagtTil().isEmpty() || !fil.exists()) {
            try {
                if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                    throw new IOException("kunne ikke opprette " + plugin.getDataFolder());
                }
                flettet.save(fil);
                if (!resultat.lagtTil().isEmpty()) {
                    plugin.getLogger().info("La til " + resultat.lagtTil().size()
                            + " nye meldingsnøkler i " + FILNAVN);
                }
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING,
                        "Kunne ikke lagre " + FILNAVN + ". Kjører videre fra minnet.", e);
            }
        }

        return new Messages(flettet);
    }

    private static YamlConfiguration standardFraJar(Plugin plugin) {
        InputStream stroem = plugin.getResource(FILNAVN);
        if (stroem == null) {
            throw new IllegalStateException(FILNAVN + " mangler i jar-en");
        }
        try (InputStreamReader leser = new InputStreamReader(stroem, StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(leser);
        } catch (IOException e) {
            throw new IllegalStateException("kunne ikke lese standard " + FILNAVN, e);
        }
    }

    private static Map<String, Object> tilKart(ConfigurationSection seksjon) {
        Map<String, Object> ut = new LinkedHashMap<>();
        for (String noekkel : seksjon.getKeys(false)) {
            Object verdi = seksjon.get(noekkel);
            ut.put(noekkel, verdi instanceof ConfigurationSection under
                    ? tilKart(under)
                    : verdi);
        }
        return ut;
    }

    public Component hent(String noekkel, TagResolver... erstatninger) {
        String raa = data.getString(noekkel);
        if (raa == null) {
            // Synlig framfor stille: en manglende nøkkel skal oppdages, ikke skjules.
            return Component.text("<mangler melding: " + noekkel + ">");
        }
        TagResolver[] alle = new TagResolver[erstatninger.length + 1];
        alle[0] = TagResolver.resolver("prefix", Tag.selfClosingInserting(prefiks));
        System.arraycopy(erstatninger, 0, alle, 1, erstatninger.length);
        return MM.deserialize(raa, TagResolver.resolver(alle));
    }

    public Component rarityNavn(Rarity rarity) {
        String noekkel = "rarity." + rarity.name();
        String farge = data.getString(noekkel + ".farge", "<gray>");
        String navn = data.getString(noekkel + ".navn", rarity.name().toLowerCase(Locale.ROOT));
        return MM.deserialize(farge + navn);
    }

    public void send(CommandSender mottaker, String noekkel, TagResolver... erstatninger) {
        mottaker.sendMessage(hent(noekkel, erstatninger));
    }

    public static TagResolver plassholder(String navn, String verdi) {
        return TagResolver.resolver(navn, Tag.preProcessParsed(verdi));
    }

    public static TagResolver plassholder(String navn, Component verdi) {
        return TagResolver.resolver(navn, Tag.selfClosingInserting(verdi));
    }
}
```

- [ ] **Step 2: Bygg**

```powershell
.\gradlew.bat build --no-daemon
```

Forventet: kompilerer. Ressursfila `messages.yml` skrives i Task 15; fram til da kaster `last()` ved kjøring, men det er ikke et problem siden pluginen ikke wires sammen før da.

- [ ] **Step 3: Commit**

```bash
git add -A
git commit -m "Legg til meldingssystem med auto-oppgradering av noekler"
```

---

### Task 13: Menyen

Leveranse: `/kosmetikk` kan åpne en hovedmeny med tre knapper, og hver kategori viser en paginert liste der låst kosmetikk er tydelig merket.

Spec § 11. Egen `InventoryHolder` er det som gjør klikkhåndteringen trygg — uten den må man sammenligne tittelstrenger, som går galt så snart noen endrer `messages.yml`.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/gui/CosmeticMenuHolder.java`
- Create: `src/main/java/no/blokk/cosmetics/gui/MainMenu.java`
- Create: `src/main/java/no/blokk/cosmetics/gui/CategoryMenu.java`
- Create: `src/main/java/no/blokk/cosmetics/gui/GuiListener.java`

**Interfaces:**
- Consumes: `CosmeticRegistry`, `ProfileManager`, `UnlockService`, `Messages`
- Produces:
  - `CosmeticMenuHolder(CosmeticType type, int side)` — `type` er null for hovedmenyen
  - `void MainMenu.aapne(Player)`
  - `void CategoryMenu.aapne(Player, CosmeticType, int side)`
  - `GuiListener` som `Listener`

- [ ] **Step 1: Skriv `CosmeticMenuHolder`**

`src/main/java/no/blokk/cosmetics/gui/CosmeticMenuHolder.java`:

```java
package no.blokk.cosmetics.gui;

import no.blokk.cosmetics.api.CosmeticType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/**
 * Markerer en beholdning som vår.
 *
 * <p>Alternativet — å sammenligne tittelstrenger — går i stykker så snart noen
 * redigerer messages.yml, og kan i verste fall la oss avbryte klikk i andre
 * plugins sine menyer.
 *
 * @param type null for hovedmenyen, ellers kategorien som vises
 */
public record CosmeticMenuHolder(CosmeticType type, int side) implements InventoryHolder {

    @Override
    public @NotNull Inventory getInventory() {
        // Bukkit krever metoden, men vi slår alltid opp beholdningen fra eventet.
        throw new UnsupportedOperationException();
    }
}
```

- [ ] **Step 2: Skriv `MainMenu`**

`src/main/java/no/blokk/cosmetics/gui/MainMenu.java`:

```java
package no.blokk.cosmetics.gui;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.Messages;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Hovedmenyen: tre knapper, én per kategori. */
public final class MainMenu {

    static final int SLOT_AMBIENT = 11;
    static final int SLOT_HIT = 13;
    static final int SLOT_DEATH = 15;

    private final Messages meldinger;

    public MainMenu(Messages meldinger) {
        this.meldinger = meldinger;
    }

    public void aapne(Player spiller) {
        Inventory meny = Bukkit.createInventory(
                new CosmeticMenuHolder(null, 0), 27,
                meldinger.hent("gui.hovedmeny-tittel"));

        meny.setItem(SLOT_AMBIENT, knapp(Material.BLAZE_POWDER,
                "gui.knapp-partikler", "gui.knapp-partikler-info"));
        meny.setItem(SLOT_HIT, knapp(Material.IRON_SWORD,
                "gui.knapp-treff", "gui.knapp-treff-info"));
        meny.setItem(SLOT_DEATH, knapp(Material.WITHER_SKELETON_SKULL,
                "gui.knapp-doed", "gui.knapp-doed-info"));

        spiller.openInventory(meny);
    }

    static CosmeticType typeForSlot(int slot) {
        return switch (slot) {
            case SLOT_AMBIENT -> CosmeticType.AMBIENT;
            case SLOT_HIT -> CosmeticType.HIT;
            case SLOT_DEATH -> CosmeticType.DEATH;
            default -> null;
        };
    }

    private ItemStack knapp(Material materiale, String navnNoekkel, String infoNoekkel) {
        ItemStack item = new ItemStack(materiale);
        item.editMeta(meta -> {
            meta.displayName(uKursiv(meldinger.hent(navnNoekkel)));
            meta.lore(List.of(uKursiv(meldinger.hent(infoNoekkel))));
        });
        return item;
    }

    /** Minecraft kursiverer item-navn som standard. Det ser rotete ut i en meny. */
    static Component uKursiv(Component c) {
        return c.decoration(TextDecoration.ITALIC, false);
    }
}
```

- [ ] **Step 3: Skriv `CategoryMenu`**

`src/main/java/no/blokk/cosmetics/gui/CategoryMenu.java`:

```java
package no.blokk.cosmetics.gui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.Messages;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.player.UnlockService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Paginert liste over kosmetikk i én kategori. */
public final class CategoryMenu {

    static final int PER_SIDE = 45;
    static final int SLOT_FORRIGE = 48;
    static final int SLOT_FJERN = 49;
    static final int SLOT_TILBAKE = 50;
    static final int SLOT_NESTE = 52;

    private final CosmeticRegistry register;
    private final ProfileManager profiler;
    private final UnlockService opplaasing;
    private final Messages meldinger;

    public CategoryMenu(CosmeticRegistry register, ProfileManager profiler,
                        UnlockService opplaasing, Messages meldinger) {
        this.register = register;
        this.profiler = profiler;
        this.opplaasing = opplaasing;
        this.meldinger = meldinger;
    }

    public void aapne(Player spiller, CosmeticType type, int side) {
        List<CosmeticEffect> alle = register.avType(type);
        int sider = Math.max(1, (alle.size() + PER_SIDE - 1) / PER_SIDE);
        int trygg = Math.max(0, Math.min(side, sider - 1));

        Inventory meny = Bukkit.createInventory(
                new CosmeticMenuHolder(type, trygg), 54,
                meldinger.hent("gui.kategori-tittel-" + type.name().toLowerCase()));

        String valgt = profiler.hent(spiller.getUniqueId()).valg(type).orElse(null);

        int fra = trygg * PER_SIDE;
        int til = Math.min(fra + PER_SIDE, alle.size());
        for (int i = fra; i < til; i++) {
            meny.setItem(i - fra, item(spiller, alle.get(i), valgt));
        }

        meny.setItem(SLOT_FJERN, enkelKnapp(Material.BARRIER, "gui.fjern-valg"));
        meny.setItem(SLOT_TILBAKE, enkelKnapp(Material.ARROW, "gui.tilbake"));
        if (trygg > 0) {
            meny.setItem(SLOT_FORRIGE, enkelKnapp(Material.SPECTRAL_ARROW, "gui.forrige-side"));
        }
        if (trygg < sider - 1) {
            meny.setItem(SLOT_NESTE, enkelKnapp(Material.SPECTRAL_ARROW, "gui.neste-side"));
        }

        spiller.openInventory(meny);
    }

    private ItemStack item(Player spiller, CosmeticEffect effekt, String valgt) {
        boolean laastOpp = opplaasing.harLaastOpp(spiller, effekt);
        boolean erValgt = effekt.id().equals(valgt);

        ItemStack item = new ItemStack(laastOpp ? effekt.ikon() : Material.GRAY_DYE);
        item.editMeta(meta -> {
            meta.displayName(MainMenu.uKursiv(effekt.visningsnavn()));

            List<Component> lore = new ArrayList<>();
            lore.add(MainMenu.uKursiv(meldinger.hent("gui.sjeldenhet",
                    Messages.plassholder("rarity", meldinger.rarityNavn(effekt.rarity())))));
            lore.add(Component.empty());
            if (!laastOpp) {
                lore.add(MainMenu.uKursiv(meldinger.hent("gui.ikke-laast-opp")));
                lore.add(MainMenu.uKursiv(meldinger.hent("gui.ikke-laast-opp-hint")));
            } else if (erValgt) {
                lore.add(MainMenu.uKursiv(meldinger.hent("gui.valgt")));
            } else {
                lore.add(MainMenu.uKursiv(meldinger.hent("gui.laast-opp")));
            }
            meta.lore(lore);

            if (erValgt) {
                meta.setEnchantmentGlintOverride(true);
            }
        });
        return item;
    }

    private ItemStack enkelKnapp(Material materiale, String noekkel) {
        ItemStack item = new ItemStack(materiale);
        item.editMeta(meta -> meta.displayName(MainMenu.uKursiv(meldinger.hent(noekkel))));
        return item;
    }
}
```

- [ ] **Step 4: Skriv `GuiListener`**

`src/main/java/no/blokk/cosmetics/gui/GuiListener.java`:

```java
package no.blokk.cosmetics.gui;

import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.Messages;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.player.PlayerCosmeticProfile;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.player.UnlockService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

/** Klikkhåndtering for begge menyene. */
public final class GuiListener implements Listener {

    private final CosmeticRegistry register;
    private final ProfileManager profiler;
    private final UnlockService opplaasing;
    private final Messages meldinger;
    private final MainMenu hovedmeny;
    private final CategoryMenu kategorimeny;

    public GuiListener(CosmeticRegistry register, ProfileManager profiler,
                       UnlockService opplaasing, Messages meldinger,
                       MainMenu hovedmeny, CategoryMenu kategorimeny) {
        this.register = register;
        this.profiler = profiler;
        this.opplaasing = opplaasing;
        this.meldinger = meldinger;
        this.hovedmeny = hovedmeny;
        this.kategorimeny = kategorimeny;
    }

    @EventHandler
    public void paaKlikk(InventoryClickEvent event) {
        InventoryHolder eier = event.getInventory().getHolder();
        if (!(eier instanceof CosmeticMenuHolder holder)
                || !(event.getWhoClicked() instanceof Player spiller)) {
            return;
        }

        // Avbryt uansett hva som klikkes, også utenfor menyen — ellers kan
        // spilleren shift-klikke items inn i den.
        event.setCancelled(true);
        if (!event.getInventory().equals(event.getClickedInventory())) {
            return;
        }

        if (holder.type() == null) {
            CosmeticType valgt = MainMenu.typeForSlot(event.getSlot());
            if (valgt != null) {
                kategorimeny.aapne(spiller, valgt, 0);
            }
            return;
        }

        switch (event.getSlot()) {
            case CategoryMenu.SLOT_TILBAKE -> hovedmeny.aapne(spiller);
            case CategoryMenu.SLOT_FORRIGE ->
                    kategorimeny.aapne(spiller, holder.type(), holder.side() - 1);
            case CategoryMenu.SLOT_NESTE ->
                    kategorimeny.aapne(spiller, holder.type(), holder.side() + 1);
            case CategoryMenu.SLOT_FJERN -> fjern(spiller, holder);
            default -> velg(spiller, holder, event.getSlot());
        }
    }

    private void fjern(Player spiller, CosmeticMenuHolder holder) {
        PlayerCosmeticProfile profil = profiler.hent(spiller.getUniqueId());
        profil.fjern(holder.type());
        profiler.lagre(spiller.getUniqueId());
        meldinger.send(spiller, "kommando.fjernet");
        kategorimeny.aapne(spiller, holder.type(), holder.side());
    }

    private void velg(Player spiller, CosmeticMenuHolder holder, int slot) {
        if (slot < 0 || slot >= CategoryMenu.PER_SIDE) {
            return;
        }
        int indeks = holder.side() * CategoryMenu.PER_SIDE + slot;
        var liste = register.avType(holder.type());
        if (indeks >= liste.size()) {
            return;
        }

        CosmeticEffect effekt = liste.get(indeks);
        if (!opplaasing.harLaastOpp(spiller, effekt)) {
            meldinger.send(spiller, "kommando.mangler-tilgang");
            return;
        }

        profiler.hent(spiller.getUniqueId()).velg(holder.type(), effekt.id());
        profiler.lagre(spiller.getUniqueId());
        meldinger.send(spiller, "kommando.valgt",
                Messages.plassholder("kosmetikk", effekt.visningsnavn()));
        kategorimeny.aapne(spiller, holder.type(), holder.side());
    }
}
```

- [ ] **Step 5: Bygg og commit**

```powershell
.\gradlew.bat build --no-daemon
```

```bash
git add -A
git commit -m "Legg til kosmetikkmeny med paginering og laast/opplaast-visning"
```

---

### Task 14: Kommandoer

Leveranse: `/kosmetikk` med skjul-toggle og administrative underkommandoer, registrert via Brigadier.

Spec § 13. `paper-plugin.yml` støtter ikke `commands`-feltet, så Brigadier er ikke et valg — det er den eneste veien.

**Reload-strategi:** i stedet for å dele muterbar tilstand mellom alle komponentene, bygger `reload` hele innmaten på nytt: tasken stoppes, lyttere avregistreres, katalog og config leses inn, og alt registreres på ny. Kommandoen holder kun en referanse til plugin-objektet, som aldri byttes ut. Det sparer oss for en muterbar kontekst som ellers ville sneket seg inn i hver eneste konstruktør.

**Files:**
- Create: `src/main/java/no/blokk/cosmetics/command/CosmeticsCommand.java`

**Interfaces:**
- Consumes: `BlokkCosmeticsPlugin` (utvides i Task 16 med `lastPaaNytt()`, `register()`, `profiler()`, `meldinger()`, `hovedmeny()`)
- Produces: `static void CosmeticsCommand.registrer(BlokkCosmeticsPlugin plugin)`

- [ ] **Step 1: Skriv `CosmeticsCommand`**

`src/main/java/no/blokk/cosmetics/command/CosmeticsCommand.java`:

```java
package no.blokk.cosmetics.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import no.blokk.cosmetics.BlokkCosmeticsPlugin;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.Messages;
import no.blokk.cosmetics.player.PlayerCosmeticProfile;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** Registrerer /kosmetikk via Brigadier. */
public final class CosmeticsCommand {

    private static final String PERM_BRUK = "blokkcosmetics.bruk";
    private static final String PERM_ADMIN = "blokkcosmetics.admin";

    private CosmeticsCommand() {
    }

    public static void registrer(BlokkCosmeticsPlugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(
                        bygg(plugin),
                        "Åpner kosmetikkmenyen",
                        List.of("cosmetics")));
    }

    private static com.mojang.brigadier.tree.LiteralCommandNode<CommandSourceStack> bygg(
            BlokkCosmeticsPlugin plugin) {

        return Commands.literal("kosmetikk")
                .requires(kilde -> kilde.getSender().hasPermission(PERM_BRUK))
                .executes(ctx -> aapneMeny(plugin, ctx))
                .then(Commands.literal("skjul")
                        .executes(ctx -> vekselSkjul(plugin, ctx)))
                .then(Commands.literal("reload")
                        .requires(kilde -> kilde.getSender().hasPermission(PERM_ADMIN))
                        .executes(ctx -> reload(plugin, ctx)))
                .then(Commands.literal("set")
                        .requires(kilde -> kilde.getSender().hasPermission(PERM_ADMIN))
                        .then(Commands.argument("spiller", ArgumentTypes.player())
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(forslag(plugin))
                                        .executes(ctx -> sett(plugin, ctx)))))
                .then(Commands.literal("clear")
                        .requires(kilde -> kilde.getSender().hasPermission(PERM_ADMIN))
                        .then(Commands.argument("spiller", ArgumentTypes.player())
                                .executes(ctx -> toem(plugin, ctx))))
                .build();
    }

    private static SuggestionProvider<CommandSourceStack> forslag(BlokkCosmeticsPlugin plugin) {
        return (ctx, bygger) -> {
            String skrevet = bygger.getRemainingLowerCase();
            for (String id : plugin.register().alleIder()) {
                if (id.startsWith(skrevet)) {
                    bygger.suggest(id);
                }
            }
            return bygger.buildFuture();
        };
    }

    private static int aapneMeny(BlokkCosmeticsPlugin plugin,
                                 CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player spiller)) {
            plugin.meldinger().send(ctx.getSource().getSender(), "kommando.kun-spillere");
            return 0;
        }
        plugin.hovedmeny().aapne(spiller);
        return 1;
    }

    private static int vekselSkjul(BlokkCosmeticsPlugin plugin,
                                   CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player spiller)) {
            plugin.meldinger().send(ctx.getSource().getSender(), "kommando.kun-spillere");
            return 0;
        }
        PlayerCosmeticProfile profil = plugin.profiler().hent(spiller.getUniqueId());
        boolean ny = !profil.skjulAndre();
        profil.settSkjulAndre(ny);
        plugin.profiler().lagre(spiller.getUniqueId());
        plugin.meldinger().send(spiller, ny ? "kommando.skjul-paa" : "kommando.skjul-av");
        return 1;
    }

    private static int reload(BlokkCosmeticsPlugin plugin,
                              CommandContext<CommandSourceStack> ctx) {
        CommandSender avsender = ctx.getSource().getSender();
        if (plugin.lastPaaNytt()) {
            plugin.meldinger().send(avsender, "kommando.reload-ok",
                    Messages.plassholder("antall",
                            String.valueOf(plugin.register().stoerrelse())));
            return 1;
        }
        plugin.meldinger().send(avsender, "kommando.reload-feil");
        return 0;
    }

    private static int sett(BlokkCosmeticsPlugin plugin,
                            CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {

        Player maal = foerste(ctx);
        String id = StringArgumentType.getString(ctx, "id");
        CosmeticEffect effekt = plugin.register().finn(id).orElse(null);
        if (effekt == null) {
            plugin.meldinger().send(ctx.getSource().getSender(), "kommando.ukjent-kosmetikk",
                    Messages.plassholder("id", id));
            return 0;
        }

        plugin.profiler().hent(maal.getUniqueId()).velg(effekt.type(), effekt.id());
        plugin.profiler().lagre(maal.getUniqueId());
        plugin.meldinger().send(ctx.getSource().getSender(), "kommando.satt",
                Messages.plassholder("spiller", maal.getName()),
                Messages.plassholder("kosmetikk", effekt.visningsnavn()));
        return 1;
    }

    private static int toem(BlokkCosmeticsPlugin plugin,
                            CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {

        Player maal = foerste(ctx);
        PlayerCosmeticProfile profil = plugin.profiler().hent(maal.getUniqueId());
        for (CosmeticType type : CosmeticType.values()) {
            profil.fjern(type);
        }
        plugin.profiler().lagre(maal.getUniqueId());
        plugin.meldinger().send(ctx.getSource().getSender(), "kommando.toemt",
                Messages.plassholder("spiller", maal.getName()));
        return 1;
    }

    private static Player foerste(CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return ctx.getArgument("spiller", PlayerSelectorArgumentResolver.class)
                .resolve(ctx.getSource())
                .getFirst();
    }
}
```

- [ ] **Step 2: Bygg**

```powershell
.\gradlew.bat build --no-daemon
```

Forventet: kompileringsfeil på `plugin.register()`, `plugin.meldinger()`, `plugin.hovedmeny()`, `plugin.profiler()` og `plugin.lastPaaNytt()` — de legges til i Task 16. Det er ventet; kommandoen committes sammen med wiringen.

- [ ] **Step 3: Commit uten å bygge**

```bash
git add -A
git commit -m "Legg til Brigadier-kommandoen /kosmetikk"
```

---

### Task 15: Ressursfiler og katalogen

Leveranse: `config.yml`, `messages.yml` og hele katalogen med 24 ambient, 7 treff og 12 dødseffekter.

Spec § 12 og § 14.

**Files:**
- Create: `src/main/resources/config.yml`
- Create: `src/main/resources/messages.yml`
- Create: `src/main/resources/cosmetics.yml`

- [ ] **Step 1: Skriv `config.yml`**

```yaml
# BlokkCosmetics

storage:
  # SQLITE eller MYSQL
  type: SQLITE
  mysql:
    host: localhost
    port: 3306
    database: blokkcosmetics
    username: root
    password: ""
    pool-size: 6

performance:
  # Hvor ofte ambient-effekter tegnes. Lavere = jevnere, men dyrere.
  ambient-interval-ticks: 5
  # Hvor langt unna vanlig kosmetikk er synlig.
  view-distance: 32
  # Dodseffekter er sjeldne og kan sees lenger unna.
  death-view-distance: 48
  # Hardt tak per render, uansett hva cosmetics.yml sier.
  max-particles-per-effect: 12
  # Punkter per kilde-spiller per sekund. Uavhengig av antall seere.
  max-particles-per-player-per-second: 80
  # De naermeste seerne ser ambient. Hindrer at store slag blir kvadratisk dyre.
  max-viewers-per-effect: 8
  # Andel partikler under combat. 1.0 = ingen demping.
  combat-intensity: 0.35

combat:
  tag-duration-seconds: 10

hit:
  # Minste tid mellom to treffeffekter fra samme spiller.
  cooldown-millis: 120

worlds:
  # BLACKLIST sperrer de oppforte verdenene, WHITELIST slipper kun dem gjennom.
  mode: BLACKLIST
  list: []
```

- [ ] **Step 2: Skriv `messages.yml`**

```yaml
prefix: "<gradient:#39FF14:#1a8f00><bold>BLOKK</bold></gradient> <dark_gray>»</dark_gray> "

rarity:
  VANLIG:
    navn: "Vanlig"
    farge: "<gray>"
  SJELDEN:
    navn: "Sjelden"
    farge: "<aqua>"
  EPISK:
    navn: "Episk"
    farge: "<light_purple>"
  LEGENDARISK:
    navn: "Legendarisk"
    farge: "<gold>"

gui:
  hovedmeny-tittel: "<dark_gray>Kosmetikk"
  kategori-tittel-ambient: "<dark_gray>Partikler"
  kategori-tittel-hit: "<dark_gray>Treffeffekt"
  kategori-tittel-death: "<dark_gray>Dødseffekt"

  knapp-partikler: "<green><bold>Partikler"
  knapp-partikler-info: "<gray>Effekten rundt deg til vanlig"
  knapp-treff: "<red><bold>Treffeffekt"
  knapp-treff-info: "<gray>Vises når du treffer en spiller"
  knapp-doed: "<dark_purple><bold>Dødseffekt"
  knapp-doed-info: "<gray>Vises der du dreper en spiller"

  sjeldenhet: "<gray>Sjeldenhet: <rarity>"
  laast-opp: "<green>✓ Låst opp <dark_gray>— <gray>klikk for å velge"
  valgt: "<green>✓ Valgt"
  ikke-laast-opp: "<red>✖ Ikke låst opp"
  ikke-laast-opp-hint: "<dark_gray>Fås fra Kosmetikkkista"

  fjern-valg: "<red>Fjern valg"
  tilbake: "<gray>Tilbake"
  forrige-side: "<gray>Forrige side"
  neste-side: "<gray>Neste side"

kommando:
  kun-spillere: "<prefix><red>Denne kommandoen kan bare brukes av spillere."
  valgt: "<prefix><gray>Du valgte <kosmetikk><gray>."
  fjernet: "<prefix><gray>Valget ble fjernet."
  mangler-tilgang: "<prefix><red>Du har ikke låst opp denne kosmetikken."
  skjul-paa: "<prefix><gray>Du ser ikke lenger andres kosmetikk."
  skjul-av: "<prefix><gray>Du ser andres kosmetikk igjen."
  reload-ok: "<prefix><green>Lastet inn <antall> kosmetikker."
  reload-feil: "<prefix><red>Innlasting feilet. Se konsollen for detaljer."
  ukjent-kosmetikk: "<prefix><red>Fant ingen kosmetikk med id <white><id><red>."
  satt: "<prefix><gray>Satte <kosmetikk><gray> for <white><spiller><gray>."
  toemt: "<prefix><gray>Fjernet all kosmetikk for <white><spiller><gray>."
```

- [ ] **Step 3: Skriv `cosmetics.yml`**

Katalogen fra spec § 14. Merk at ingen av disse krever ny Java-kode — de er rene kombinasjoner av partikkel, mønster og farge.

```yaml
# Kosmetikkatalogen.
#
# Alt her er data. En ny kosmetikk krever ingen kodeendring, kun en ny
# oppforing. En oppforing med feil hoppes over og logges; resten lastes.
#
# Permission for en kosmetikk er: blokkcosmetics.cosmetic.<id>

ambient:

  # --- Vanlig ---
  flamme_sirkel:
    navn: "<gold>Flammesirkel"
    rarity: VANLIG
    ikon: BLAZE_POWDER
    monster: SIRKEL
    punkter: 6
    partikkel: { particle: FLAME, speed: 0.0 }

  soul_sirkel:
    navn: "<aqua>Soulsirkel"
    rarity: VANLIG
    ikon: SOUL_SAND
    monster: SIRKEL
    punkter: 6
    partikkel: { particle: SOUL_FIRE_FLAME, speed: 0.0 }

  frost_sirkel:
    navn: "<blue>Frostsirkel"
    rarity: VANLIG
    ikon: ICE
    monster: SIRKEL
    punkter: 6
    partikkel: { particle: SNOWFLAKE, speed: 0.0 }

  hjerter_orbit:
    navn: "<red>Hjerteorbit"
    rarity: VANLIG
    ikon: POPPY
    monster: ORBIT
    punkter: 3
    partikkel: { particle: HEART }

  lava_fotspor:
    navn: "<dark_red>Lavafotspor"
    rarity: VANLIG
    ikon: LAVA_BUCKET
    monster: FOTSPOR
    punkter: 2
    partikkel: { particle: LAVA }

  roeyk_fotspor:
    navn: "<gray>Røykfotspor"
    rarity: VANLIG
    ikon: CAMPFIRE
    monster: FOTSPOR
    punkter: 2
    partikkel: { particle: CAMPFIRE_COSY_SMOKE, speed: 0.01 }

  # --- Sjelden ---
  flamme_spiral:
    navn: "<gold>Flammespiral"
    rarity: SJELDEN
    ikon: FIRE_CHARGE
    monster: SPIRAL
    punkter: 6
    partikkel: { particle: FLAME, speed: 0.0 }

  soul_spiral:
    navn: "<aqua>Soulspiral"
    rarity: SJELDEN
    ikon: SOUL_LANTERN
    monster: SPIRAL
    punkter: 6
    partikkel: { particle: SOUL_FIRE_FLAME, speed: 0.0 }

  smaragd_spiral:
    navn: "<green>Smaragdspiral"
    rarity: SJELDEN
    ikon: EMERALD
    monster: SPIRAL
    punkter: 6
    partikkel: { particle: DUST, color: "#39FF14", size: 0.8 }

  smaragd_puls:
    navn: "<green>Smaragdpuls"
    rarity: SJELDEN
    ikon: EMERALD_BLOCK
    monster: PULS
    punkter: 8
    partikkel: { particle: DUST, color: "#39FF14", size: 0.7 }

  hjerter_puls:
    navn: "<red>Hjertepuls"
    rarity: SJELDEN
    ikon: RED_DYE
    monster: PULS
    punkter: 6
    partikkel: { particle: DUST, color: "#FF3B6B", size: 0.9 }

  lava_sirkel:
    navn: "<dark_red>Lavasirkel"
    rarity: SJELDEN
    ikon: MAGMA_BLOCK
    monster: SIRKEL
    punkter: 6
    partikkel: { particle: LAVA }

  elektrisk_puls:
    navn: "<yellow>Elektrisk puls"
    rarity: SJELDEN
    ikon: LIGHTNING_ROD
    monster: PULS
    punkter: 8
    partikkel: { particle: ELECTRIC_SPARK }

  # --- Episk ---
  soul_orbit:
    navn: "<aqua>Soulorbit"
    rarity: EPISK
    ikon: SOUL_TORCH
    monster: ORBIT
    punkter: 3
    partikkel: { particle: SOUL }

  smaragd_orbit:
    navn: "<green>Smaragdorbit"
    rarity: EPISK
    ikon: EMERALD
    monster: ORBIT
    punkter: 3
    partikkel: { particle: DUST, color: "#39FF14", size: 1.0 }

  elektrisk_orbit:
    navn: "<yellow>Elektrisk orbit"
    rarity: EPISK
    ikon: COPPER_INGOT
    monster: ORBIT
    punkter: 3
    partikkel: { particle: ELECTRIC_SPARK }

  stjerner_orbit:
    navn: "<white>Stjerneorbit"
    rarity: EPISK
    ikon: NETHER_STAR
    monster: ORBIT
    punkter: 3
    partikkel: { particle: END_ROD, speed: 0.0 }

  void_spiral:
    navn: "<dark_purple>Voidspiral"
    rarity: EPISK
    ikon: ENDER_PEARL
    monster: SPIRAL
    punkter: 6
    partikkel: { particle: PORTAL, speed: 0.0 }

  kirsebaer_spiral:
    navn: "<light_purple>Kirsebærspiral"
    rarity: EPISK
    ikon: CHERRY_SAPLING
    monster: SPIRAL
    punkter: 6
    partikkel: { particle: CHERRY_LEAVES }

  frost_helix:
    navn: "<blue>Frosthelix"
    rarity: EPISK
    ikon: BLUE_ICE
    monster: HELIX
    punkter: 8
    partikkel: { particle: SNOWFLAKE, speed: 0.0 }

  # --- Legendarisk ---
  void_helix:
    navn: "<dark_purple>Voidhelix"
    rarity: LEGENDARISK
    ikon: END_CRYSTAL
    monster: HELIX
    punkter: 8
    partikkel: { particle: DUST, color: "#8B00FF", size: 0.9 }

  stjerner_helix:
    navn: "<white>Stjernehelix"
    rarity: LEGENDARISK
    ikon: NETHER_STAR
    monster: HELIX
    punkter: 8
    partikkel: { particle: END_ROD, speed: 0.0 }

  regnbue_helix:
    navn: "<rainbow>Regnbuehelix"
    rarity: LEGENDARISK
    ikon: BEACON
    monster: HELIX
    punkter: 8
    partikkel: { particle: DUST, color: "rainbow", size: 0.9 }

  regnbue_spiral:
    navn: "<rainbow>Regnbuespiral"
    rarity: LEGENDARISK
    ikon: GLOW_INK_SAC
    monster: SPIRAL
    punkter: 6
    partikkel: { particle: DUST, color: "rainbow", size: 0.8 }

hit:

  hit_blod:
    navn: "<dark_red>Blod"
    rarity: VANLIG
    ikon: REDSTONE
    form: PUNKT
    antall: 10
    radius: 0.5
    partikkel: { particle: DUST, color: "#8B0000", size: 1.0 }

  hit_kritisk:
    navn: "<yellow>Kritisk"
    rarity: VANLIG
    ikon: IRON_SWORD
    form: PUNKT
    antall: 10
    radius: 0.5
    partikkel: { particle: CRIT }

  hit_flamme:
    navn: "<gold>Flamme"
    rarity: VANLIG
    ikon: BLAZE_ROD
    form: PUNKT
    antall: 10
    radius: 0.5
    partikkel: { particle: FLAME, speed: 0.02 }

  hit_smaragd:
    navn: "<green>Smaragd"
    rarity: SJELDEN
    ikon: EMERALD
    form: PUNKT
    antall: 12
    radius: 0.5
    partikkel: { particle: DUST, color: "#39FF14", size: 1.0 }

  hit_soul:
    navn: "<aqua>Soul"
    rarity: SJELDEN
    ikon: SOUL_SAND
    form: PUNKT
    antall: 12
    radius: 0.5
    partikkel: { particle: SOUL }

  hit_void:
    navn: "<dark_purple>Void"
    rarity: EPISK
    ikon: ENDER_EYE
    form: RING
    antall: 12
    radius: 0.6
    partikkel: { particle: PORTAL, speed: 0.0 }

  hit_lyn:
    navn: "<yellow>Lyn"
    rarity: EPISK
    ikon: LIGHTNING_ROD
    form: SOEYLE
    antall: 12
    radius: 0.4
    partikkel: { particle: ELECTRIC_SPARK }

death:

  death_eksplosjon:
    navn: "<gray>Eksplosjon"
    rarity: VANLIG
    ikon: TNT
    form: KULE
    antall: 30
    radius: 1.2
    lyd: ENTITY_GENERIC_EXPLODE
    partikkel: { particle: EXPLOSION }

  death_roeyk:
    navn: "<gray>Røyk"
    rarity: VANLIG
    ikon: CAMPFIRE
    form: KULE
    antall: 30
    radius: 1.2
    partikkel: { particle: LARGE_SMOKE, speed: 0.02 }

  death_hjerter:
    navn: "<red>Hjerter"
    rarity: VANLIG
    ikon: POPPY
    form: RING
    antall: 24
    radius: 1.2
    partikkel: { particle: HEART }

  death_smaragd:
    navn: "<green>Smaragd"
    rarity: SJELDEN
    ikon: EMERALD_BLOCK
    form: KULE
    antall: 35
    radius: 1.4
    partikkel: { particle: DUST, color: "#39FF14", size: 1.2 }

  death_frost:
    navn: "<blue>Frost"
    rarity: SJELDEN
    ikon: BLUE_ICE
    form: RING
    antall: 30
    radius: 1.5
    lyd: BLOCK_GLASS_BREAK
    partikkel: { particle: SNOWFLAKE, speed: 0.0 }

  death_soul:
    navn: "<aqua>Soul"
    rarity: SJELDEN
    ikon: SOUL_LANTERN
    form: SOEYLE
    antall: 30
    radius: 0.8
    lyd: PARTICLE_SOUL_ESCAPE
    partikkel: { particle: SOUL }

  death_stjerner:
    navn: "<white>Stjerner"
    rarity: SJELDEN
    ikon: NETHER_STAR
    form: KULE
    antall: 35
    radius: 1.4
    partikkel: { particle: END_ROD, speed: 0.0 }

  death_lyn:
    navn: "<yellow>Lyn"
    rarity: EPISK
    ikon: LIGHTNING_ROD
    form: SOEYLE
    antall: 40
    radius: 0.9
    lyd: ENTITY_LIGHTNING_BOLT_THUNDER
    partikkel: { particle: ELECTRIC_SPARK }

  death_inferno:
    navn: "<gold>Inferno"
    rarity: EPISK
    ikon: FIRE_CHARGE
    form: SOEYLE
    antall: 45
    radius: 1.0
    lyd: ITEM_FIRECHARGE_USE
    partikkel: { particle: FLAME, speed: 0.03 }

  death_void:
    navn: "<dark_purple>Void"
    rarity: EPISK
    ikon: END_CRYSTAL
    form: KULE
    antall: 45
    radius: 1.6
    lyd: BLOCK_PORTAL_TRAVEL
    partikkel: { particle: PORTAL, speed: 0.0 }

  death_totem:
    navn: "<yellow>Totem"
    rarity: LEGENDARISK
    ikon: TOTEM_OF_UNDYING
    form: SOEYLE
    antall: 50
    radius: 1.0
    lyd: ITEM_TOTEM_USE
    partikkel: { particle: TOTEM_OF_UNDYING }

  death_blodmaane:
    navn: "<dark_red>Blodmåne"
    rarity: LEGENDARISK
    ikon: REDSTONE_BLOCK
    form: KULE
    antall: 50
    radius: 1.6
    lyd: ENTITY_WITHER_SPAWN
    partikkel: { particle: DUST, color: "#8B0000", size: 1.4 }
```

- [ ] **Step 4: Commit**

```bash
git add -A
git commit -m "Legg til config, meldinger og katalogen med 43 kosmetikker"
```

---

### Task 16: Wiring og manuell verifisering

Leveranse: pluginen kjører på en ekte Paper 26.2-server, og hele spec-en er verifisert.

**Files:**
- Modify: `src/main/java/no/blokk/cosmetics/BlokkCosmeticsPlugin.java` (hele filen erstattes)

**Interfaces:**
- Consumes: alt fra Task 1–15
- Produces: `boolean lastPaaNytt()`, `CosmeticRegistry register()`, `ProfileManager profiler()`, `Messages meldinger()`, `MainMenu hovedmeny()` — kalt av `CosmeticsCommand` (Task 14)

- [ ] **Step 1: Skriv hovedklassen**

Erstatt hele `BlokkCosmeticsPlugin.java`:

```java
package no.blokk.cosmetics;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.combat.CooldownTracker;
import no.blokk.cosmetics.command.CosmeticsCommand;
import no.blokk.cosmetics.config.CosmeticLoader;
import no.blokk.cosmetics.config.EffectDefinition;
import no.blokk.cosmetics.config.Messages;
import no.blokk.cosmetics.config.PluginConfig;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.effect.EffectFactory;
import no.blokk.cosmetics.gui.CategoryMenu;
import no.blokk.cosmetics.gui.GuiListener;
import no.blokk.cosmetics.gui.MainMenu;
import no.blokk.cosmetics.listener.CombatListener;
import no.blokk.cosmetics.listener.ConnectionListener;
import no.blokk.cosmetics.listener.DeathListener;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.player.UnlockService;
import no.blokk.cosmetics.render.AmbientTask;
import no.blokk.cosmetics.render.ParticleBudget;
import no.blokk.cosmetics.render.VanishService;
import no.blokk.cosmetics.render.ViewerResolver;
import no.blokk.cosmetics.storage.Storage;
import no.blokk.cosmetics.storage.StorageFactory;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public final class BlokkCosmeticsPlugin extends JavaPlugin {

    private static final int MIN_MAJOR = 26;
    private static final int MIN_MINOR = 2;

    private Storage lagring;
    private ProfileManager profiler;
    private VanishService vanish;

    // Bygges på nytt ved reload.
    private PluginConfig config;
    private Messages meldinger;
    private CosmeticRegistry register;
    private UnlockService opplaasing;
    private MainMenu hovedmeny;
    private AmbientTask ambientTask;

    @Override
    public void onEnable() {
        if (!erStoetteVersjon()) {
            getLogger().severe("BlokkCosmetics krever Paper " + MIN_MAJOR + "." + MIN_MINOR
                    + " eller nyere. Fant " + Bukkit.getMinecraftVersion() + ". Deaktiverer.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        saveDefaultConfig();
        saveResource("cosmetics.yml", false);

        try {
            lagring = StorageFactory.opprett(getConfig().getConfigurationSection("storage"),
                    getDataFolder());
            lagring.initialiser();
        } catch (Exception e) {
            // Uten lagring ville hvert valg gått tapt ved relog. Bedre å si fra.
            getLogger().log(Level.SEVERE, "Kunne ikke koble til databasen. Deaktiverer.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        profiler = new ProfileManager(this, lagring, getLogger());
        vanish = new VanishService(getLogger());

        if (!byggInnmat()) {
            getLogger().severe("Kunne ikke laste kosmetikk. Deaktiverer.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        CosmeticsCommand.registrer(this);

        // Spillere som allerede er inne ved en /reload av serveren.
        for (var spiller : Bukkit.getOnlinePlayers()) {
            profiler.lastInn(spiller.getUniqueId());
        }

        getLogger().info("BlokkCosmetics aktivert med " + register.stoerrelse() + " kosmetikker.");
    }

    @Override
    public void onDisable() {
        rivInnmat();
        if (profiler != null) {
            // Synkront: scheduleren er allerede stengt, så asynkrone jobber
            // ville aldri kjørt.
            profiler.lagreAlleSynkront();
        }
        if (lagring != null) {
            lagring.close();
        }
        getLogger().info("BlokkCosmetics deaktivert.");
    }

    /**
     * Bygger config, katalog, lyttere og task på nytt.
     *
     * <p>Vi bytter ikke ut felter i levende objekter, men kaster hele innmaten
     * og setter den opp igjen. Det sparer oss for en muterbar delt kontekst som
     * ellers ville sneket seg inn i hver eneste konstruktør.
     */
    public boolean lastPaaNytt() {
        rivInnmat();
        reloadConfig();
        return byggInnmat();
    }

    private boolean byggInnmat() {
        config = PluginConfig.fra(getConfig());
        meldinger = Messages.last(this);

        File katalogfil = new File(getDataFolder(), "cosmetics.yml");
        CosmeticLoader.Resultat lastet =
                CosmeticLoader.last(YamlConfiguration.loadConfiguration(katalogfil));

        for (String feil : lastet.feil()) {
            getLogger().warning("cosmetics.yml: " + feil);
        }

        List<CosmeticEffect> effekter = new ArrayList<>();
        for (EffectDefinition d : lastet.definisjoner()) {
            try {
                effekter.add(EffectFactory.bygg(d));
            } catch (IllegalArgumentException e) {
                // Én dårlig oppføring skal aldri velte de andre 42.
                getLogger().warning("cosmetics.yml: '" + d.id() + "': " + e.getMessage());
            }
        }

        register = new CosmeticRegistry(effekter);
        opplaasing = new UnlockService(register);
        opplaasing.registrerPermissions();

        ViewerResolver seere = new ViewerResolver(profiler, vanish);
        ParticleBudget budsjett = new ParticleBudget(
                config.ytelse().maksPunkterPerSekund(), System::currentTimeMillis);
        CooldownTracker combatTag =
                new CooldownTracker(config.combatTagMillis(), System::currentTimeMillis);
        CooldownTracker treffCooldown =
                new CooldownTracker(config.treffCooldownMillis(), System::currentTimeMillis);

        hovedmeny = new MainMenu(meldinger);
        CategoryMenu kategorimeny =
                new CategoryMenu(register, profiler, opplaasing, meldinger);

        var sjef = getServer().getPluginManager();
        sjef.registerEvents(new ConnectionListener(
                profiler, budsjett, combatTag, treffCooldown), this);
        sjef.registerEvents(new CombatListener(config, register, profiler,
                opplaasing, seere, combatTag, treffCooldown), this);
        sjef.registerEvents(new DeathListener(
                config, register, profiler, opplaasing, seere), this);
        sjef.registerEvents(new GuiListener(register, profiler, opplaasing,
                meldinger, hovedmeny, kategorimeny), this);

        ambientTask = new AmbientTask(this, config, register, profiler, opplaasing,
                seere, budsjett, combatTag, getLogger());
        ambientTask.start();

        return true;
    }

    private void rivInnmat() {
        if (ambientTask != null) {
            ambientTask.stopp();
            ambientTask = null;
        }
        HandlerList.unregisterAll(this);
        if (opplaasing != null) {
            // Uten dette henger permissions for slettede id-er igjen.
            opplaasing.avregistrerPermissions();
            opplaasing = null;
        }
    }

    public CosmeticRegistry register() {
        return register;
    }

    public ProfileManager profiler() {
        return profiler;
    }

    public Messages meldinger() {
        return meldinger;
    }

    public MainMenu hovedmeny() {
        return hovedmeny;
    }

    private boolean erStoetteVersjon() {
        String[] deler = Bukkit.getMinecraftVersion().split("\\.");
        try {
            int major = Integer.parseInt(deler[0]);
            int minor = deler.length > 1 ? Integer.parseInt(deler[1]) : 0;
            return major > MIN_MAJOR || (major == MIN_MAJOR && minor >= MIN_MINOR);
        } catch (NumberFormatException e) {
            getLogger().warning("Kunne ikke tolke serverversjon '"
                    + Bukkit.getMinecraftVersion() + "'. Fortsetter.");
            return true;
        }
    }
}
```

- [ ] **Step 2: Bygg og kjør alle tester**

```powershell
.\gradlew.bat build --no-daemon
```

Forventet: alt kompilerer, alle tester grønne, `build/libs/BlokkCosmetics-1.0.0.jar` finnes.

- [ ] **Step 3: Sett opp en lokal testserver**

Paper 26.2 krever Java 25 også for å *kjøre*. Gradle lastet ned JDK 25 til toolchain-mappa; finn den og bruk den til serveren:

```powershell
$td = "$env:USERPROFILE\.gradle\jdks"
Get-ChildItem $td -Directory | Where-Object { $_.Name -match '25' } | Select-Object -ExpandProperty FullName
```

Opprett en testserver-mappe, last ned Paper 26.2 build 112, godta EULA og start med den JDK-en. Kopier jar-en inn:

```powershell
Copy-Item "build\libs\BlokkCosmetics-1.0.0.jar" "<testserver>\plugins\"
```

- [ ] **Step 4: Verifiser oppstart**

Start serveren og sjekk konsollen.

Forventet:
- `BlokkCosmetics aktivert med 43 kosmetikker.`
- Ingen advarsler fra `cosmetics.yml`. Kommer det advarsler, er en partikkel-, materiale- eller lydnavn feil for 26.2 — rett den oppføringen i `cosmetics.yml`.
- `config.yml`, `messages.yml` og `cosmetics.yml` ligger i `plugins/BlokkCosmetics/`.
- `data.db` er opprettet.

- [ ] **Step 5: Verifiser meny og opplåsning**

```
/kosmetikk
```

- Hovedmenyen viser tre knapper.
- Alle kosmetikker vises som grå med `✖ Ikke låst opp`.
- Klikk på en låst → `Du har ikke låst opp denne kosmetikken.`
- Gi deg selv tilgang: `/lp user <deg> permission set blokkcosmetics.cosmetic.smaragd_spiral true`
- Åpne menyen igjen → den vises nå med sitt eget ikon og `✓ Låst opp`.
- Klikk → partikler starter, item-et får glow.
- Ta permissionen bort igjen → innen fem sekunder skal effekten stoppe av seg selv.

- [ ] **Step 6: Verifiser hvert mønster visuelt**

Gå gjennom de seks mønstrene med `/kosmetikk set <deg> <id>`:

| Mønster | Test-id | Forventet |
|---|---|---|
| SIRKEL | `flamme_sirkel` | Ring ved føttene som roterer |
| SPIRAL | `smaragd_spiral` | Stiger fra føtter til hode |
| FOTSPOR | `lava_fotspor` | Vises **kun** når du går, vekselvis venstre/høyre |
| ORBIT | `soul_orbit` | Kretser rundt overkroppen |
| PULS | `smaragd_puls` | Ring som utvider og trekker seg sammen |
| HELIX | `void_helix` | To tråder i motfase |

Sjekk særlig at fotspor **ikke** vises når du står stille — det er hele poenget med bevegelsessjekken.

- [ ] **Step 7: Verifiser treff, død og combat-demping**

Med en annen spiller (eller en alt-konto):

- Sett treffeffekt, slå på hen → kort burst ved brystet.
- Spam-klikk → effekten skal *ikke* vises på hvert klikk. Det er 120 ms-cooldownen.
- Sett dødseffekt og drep hen → større effekt der hen døde, med lyd.
- Under kamp skal ambient-effekten din bli tydelig tynnere, og gå tilbake til normal etter ~10 sekunder.

- [ ] **Step 8: Verifiser PremiumVanish-integrasjonen**

Dette er den viktigste sikkerhetstesten i hele planen: en vanish'et staff som lekker posisjonen sin gjennom partikler er verre enn ingen kosmetikk.

- Bekreft i konsollen ved oppstart: `Koblet mot PremiumVanish-API-et.`
- Gå i vanish med en ambient-effekt på.
- **Fra en vanlig spillers øyne:** ingen partikler i det hele tatt.
- **Fra dine egne øyne:** du ser fortsatt din egen effekt.
- **Fra en annen staff som kan se deg i vanish:** effekten er synlig.
- Slå av vanish → alle ser den igjen.
- Gjenta med treff- og dødseffekt.
- Test også uten PremiumVanish installert: loggen skal si `Bruker metadata-fallback for vanish`, og pluginen skal fungere normalt.

- [ ] **Step 9: Verifiser skjul-toggle og persistens**

- `/kosmetikk skjul` → du slutter å se andres kosmetikk, men beholder din egen.
- Kjør den igjen → andres kosmetikk er tilbake.
- Logg ut og inn → valgene dine og skjul-innstillingen er beholdt.

- [ ] **Step 10: Verifiser reload**

- Endre `navn` på en kosmetikk i `cosmetics.yml`.
- `/kosmetikk reload` → `Lastet inn 43 kosmetikker.`
- Åpne menyen → det nye navnet vises.
- Sjekk at ambient-effekten fortsatt kjører, og at det ikke har oppstått en ekstra render-task (partiklene skal ikke bli dobbelt så tette).
- Legg inn en bevisst feil (`monster: TULL`) og kjør reload → én advarsel i konsollen, de 42 andre laster.

- [ ] **Step 11: Verifiser ytelse under last**

- Sett `max-viewers-per-effect: 8` og la flere spillere med ambient stå samlet.
- Sjekk `/timings` eller Sparks profiler: `AmbientTask` skal være neglisjerbar.
- Sett taket til 1 og bekreft at partikkelmengden synker merkbart — det beviser at taket faktisk virker.

- [ ] **Step 12: Commit**

```bash
git add -A
git commit -m "Koble sammen pluginen og verifiser mot Paper 26.2"
```

---

## Egenkontroll av planen

Gjennomgang mot spec-en etter at planen var skrevet.

**Dekning.** Hver seksjon i spec-en har en oppgave:

| Spec | Oppgave |
|---|---|
| § 3 Teknisk grunnlag | 1 |
| § 5.2 Mønstre | 2 |
| § 5.1 Farger, § 5.3 BurstShape | 4 |
| § 6.3 Budsjett, § 7 Combat-tag | 3 |
| § 5 Datamodell, § 12.2 | 5 |
| § 12.1 config, § 12.3 fletting | 6 |
| § 10 Lagring | 7, 8 |
| § 5 Effekter, registeret | 9 |
| § 6 Rendering, § 9 Opplåsning | 10 |
| § 8 Treff og død | 11 |
| § 12.3 Messages | 12 |
| § 11 GUI | 13 |
| § 13 Kommandoer | 14 |
| § 12, § 14 Katalog | 15 |
| § 15 Feilhåndtering, § 16 Testing | 16 |

**Avvik fra spec-en, bevisst og notert i planen:**

1. `CombatTagService` er realisert som `CooldownTracker` og brukes med to instanser. Combat-tag og treff-cooldown har identisk form; to klasser ville vært samme kode to ganger.
2. `EffectRenderer` er droppet. `ParticleSpec.send(...)` er det eneste stedet som rører Bukkits partikkel-API, så mellomleddet hadde ingen jobb.
3. `VanishService` er lagt til. Ikke i spec-en, men nødvendig: serveren kjører PremiumVanish, og uten dette lekker en vanish'et staff posisjonen sin gjennom partikler.
4. `Storage` er blokkerende, ikke `CompletableFuture`-basert. Asynkroniteten ligger i `ProfileManager`, som eier schedulereren.

**Testdekning, ærlig oppsummert.** Automatisk testet: mønster-matematikk, burst-geometri, farger, token bucket, cooldowns, config-grenser, meldingsfletting, katalog-parsing med feiltoleranse, registeret, SQLite-lagring, profil og skittent-flagg. Ikke automatisk testet, verifisert manuelt i Task 16: alt visuelt, GUI-navigasjon, event-lyttere, vanish-integrasjonen og reload. Det er en reell begrensning, ikke en forglemmelse — Bukkit-berørende kode er derfor holdt så tynn som mulig.








