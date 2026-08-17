# BlokkCosmetics — Design

Dato: 2026-08-17
Status: Godkjent design, klar for implementasjonsplan
Målplattform: Paper 26.2

---

## 1. Formål

En kosmetikkplugin for en PvP-server. Den gir spillere visuelle effekter som
er synlige nok til å være verdt å låse opp, men diskré nok til at PvP forblir
lesbart.

Pluginen dekker tre kategorier og ingenting mer:

| Kategori | Når den vises | Kostnad |
|---|---|---|
| **Ambient** | Kontinuerlig rundt spilleren | Periodisk, den eneste som koster noe |
| **Hit** | Når spilleren treffer en annen spiller | Event-drevet, 0,2–0,5 sek |
| **Death** | Der en spiller ble drept | Event-drevet, sjelden |

## 2. Ikke-mål

Følgende er bevisst utenfor v1 og skal ikke bygges:

- Pets, tags, emotes, chatfarger, hatter, gadgets, morphs
- Kosmetikkkista (crate/lootbox) — den kommer som eget prosjekt
- Opplåsningslagring — opplåsning er utelukkende permissions (§ 9)
- Nettverkssynk mellom flere servere (SQL-laget gjør det mulig senere)
- NMS/ProtocolLib-avhengigheter

Eneste eksterne integrasjon er PremiumVanish (§ 6.5), og den er valgfri.

## 3. Teknisk grunnlag

| Valg | Verdi | Begrunnelse |
|---|---|---|
| Server-API | `io.papermc.paper:paper-api:26.2.build.112-stable` (`compileOnly`) | Målversjon |
| Java | Toolchain 25 | Paper 26.1+ krever Java 25 |
| Byggverktøy | Gradle (Kotlin DSL) med wrapper | Ingen global installasjon nødvendig |
| Plugin-manifest | `paper-plugin.yml`, `api-version: '26.2'` | Paper-plugin, ikke Bukkit-plugin |
| Kommandoer | Brigadier via `LifecycleEvents.COMMANDS` | `paper-plugin.yml` støtter ikke `commands` |
| Tekstformat | MiniMessage (Adventure 5) | 26.2 leverer Adventure 5 |
| Pakkenavn | `no.blokk.cosmetics` | |

Utviklingsmaskinen har Java 21. Gradle kjører på 21 og henter JDK 25 via
foojay-resolver-konvensjonen. Ingen manuell JDK-installasjon kreves.

`HikariCP` og JDBC-driverne shades inn og relokeres under
`no.blokk.cosmetics.lib`, slik at vi ikke kolliderer med andre plugins.

### Sjekk ved oppstart

Pluginen logger en advarsel og deaktiverer seg selv hvis serverversjonen er
eldre enn 26.2, framfor å feile med `NoSuchMethodError` under drift.

## 4. Pakkestruktur

```
no.blokk.cosmetics
├── BlokkCosmeticsPlugin        oppstart, nedkobling, wiring
├── api/
│   ├── CosmeticEffect          interface
│   ├── CosmeticType            AMBIENT | HIT | DEATH
│   ├── EffectContext           input til play()
│   └── Rarity                  VANLIG | SJELDEN | EPISK | LEGENDARISK
├── effect/
│   ├── ParticleSpec            hvilken partikkel, farge, størrelse
│   ├── Pattern                 SIRKEL | SPIRAL | FOTSPOR | ORBIT | PULS | HELIX
│   ├── PatternMath             ren matematikk, ingen Bukkit
│   ├── BurstShape              PUNKT | RING | KULE | SØYLE
│   ├── AmbientEffect           ParticleSpec × Pattern
│   ├── BurstEffect             ParticleSpec × BurstShape (hit og death)
│   └── CosmeticRegistry        id → CosmeticEffect
├── player/
│   ├── PlayerCosmeticProfile   valg + skjul-flagg, i minnet
│   └── ProfileManager          cache, last ved join, lagre ved endring/quit
├── storage/
│   ├── Storage                 interface
│   ├── SqlStorage              SQLite og MySQL
│   └── StorageFactory
├── render/
│   ├── AmbientTask             ÉN sentral task
│   ├── ViewerResolver          hvem skal se dette
│   ├── ParticleBudget          token bucket per spiller
│   └── EffectRenderer          sender partikler til seere
├── combat/
│   └── CombatTagService        UUID → utløpstid
├── listener/
│   ├── ConnectionListener
│   ├── CombatListener          skade → hit-effekt + combat-tag
│   └── DeathListener
├── gui/
│   ├── CosmeticMenuHolder      InventoryHolder-markør
│   ├── MainMenu
│   ├── CategoryMenu            paginert
│   └── GuiListener
├── command/
│   └── CosmeticsCommand
└── config/
    ├── PluginConfig
    ├── CosmeticLoader          YAML → registry
    └── Messages                MiniMessage-oppslag
```

Retningslinje: klasser som rører Bukkit holdes tynne. Logikk som kan gå galt
(mønster-matematikk, budsjett, combat-tag, config-parsing) er fri for
Bukkit-typer og dermed enhetstestbar.

## 5. Kosmetikk-modellen

Kosmetikk beskrives som **data**, ikke som klasser. Det finnes nøyaktig to
implementasjoner av `CosmeticEffect`.

```java
public interface CosmeticEffect {
    String id();
    CosmeticType type();
    Rarity rarity();
    Component displayName();
    void play(EffectContext ctx);
}

public enum CosmeticType { AMBIENT, HIT, DEATH }
```

```java
public record EffectContext(
    Player source,          // eieren av kosmetikken
    Location origin,        // der effekten tegnes
    List<Player> viewers,   // ferdig filtrert og kappet
    long tick,              // global tick, driver mønster-fasen
    double intensity        // 1.0 normalt, 0.35 i combat
) {}
```

En kosmetikk er summen av:

```
ParticleSpec  ×  Pattern (ambient) eller BurstShape (hit/death)  ×  timing
```

`smaragd_spiral` og `flamme_spiral` er derfor to oppføringer i YAML som deler
all kode. Å legge til kosmetikk nummer 61 krever null kodeendring.

### 5.1 ParticleSpec

| Felt | Type | Standard | Merknad |
|---|---|---|---|
| `particle` | Bukkit `Particle` | påkrevd | f.eks. `DUST`, `FLAME`, `SOUL` |
| `color` | hex, `rainbow`, eller tom | tom | kun `DUST` / `DUST_COLOR_TRANSITION` |
| `to-color` | hex | tom | kun `DUST_COLOR_TRANSITION` |
| `size` | double | `1.0` | kun `DUST` |
| `material` | Bukkit `Material` | tom | kun `ITEM` / `BLOCK` |
| `count` | int | `1` | partikler per punkt |
| `offset` | `[x, y, z]` | `[0,0,0]` | spredning |
| `speed` | double | `0.0` | Bukkits `extra` |

`color: rainbow` beregnes fra HSV der fargetonen følger mønsterets fase, slik
at regnbuen roterer i stedet for å flimre tilfeldig.

### 5.2 Mønstre

Alle mønstre er rene funksjoner `points(phase, count, intensity) → List<Vector>`
uttrykt som forskyvning relativt til spillerens føtter. De kjenner verken
Bukkit, spillere eller partikler.

| Mønster | Form |
|---|---|
| `SIRKEL` | Horisontal ring, radius 0,6, y ≈ 0,1, roterer med fasen |
| `SPIRAL` | Radius 0,5, y stiger 0 → 2,0 gjennom en syklus |
| `FOTSPOR` | 1–2 punkter ved føttene, vekselvis venstre/høyre på tvers av bevegelsesretningen |
| `ORBIT` | 1–3 punkter i bane rundt overkroppen, y ≈ 1,0, radius 0,8 |
| `PULS` | Ring der radius svinger 0,2 → 1,2 med `sin(phase)` |
| `HELIX` | To motfase-spiraler forskjøvet π |

`FOTSPOR` er den eneste med tilleggsbetingelse: den tegner kun når spilleren
faktisk har flyttet seg siden forrige render **og** står på bakken. Dette
avgjøres ved å sammenligne posisjon i den sentrale tasken. Vi bruker
**ikke** `PlayerMoveEvent` — det er en av de dyreste hendelsene på en
PvP-server, og vi trenger ikke tick-presisjon for fotspor.

`intensity` reduserer antall punkter, ikke formen. En dempet spiral er samme
spiral med færre partikler.

### 5.3 BurstShape (hit og death)

| Form | Beskrivelse |
|---|---|
| `PUNKT` | Tilfeldig fordelt i en liten kule |
| `RING` | Flat ring i gitt radius |
| `KULE` | Jevnt fordelt på kuleoverflaten |
| `SØYLE` | Vertikal søyle, brukes av lyn- og totemeffekter |

Hit og death deler `BurstEffect`. Forskjellen ligger utelukkende i config:
antall, radius, seer-avstand og eventuell lyd.

## 6. Rendering og ytelsesbudsjett

### 6.1 Én sentral task

```
AmbientTask, hvert 5. tick:
  for hver online spiller med valgt ambient-kosmetikk:
      hopp over hvis spectator, vanish eller ikke i en aktivert verden
      intensity  = combat-tagget ? 0.35 : 1.0
      punkter    = mønster.points(tick, antall, intensity)
      punkter    = budsjett.tillat(spiller, punkter)
      seere      = ViewerResolver.finn(spiller, 32 blokker, maks 8)
      for hvert punkt: send til hver seer
```

Ingen `BukkitRunnable` per spiller. Hit og death er rent event-drevne og
deltar ikke i denne løkken.

### 6.2 Hvorfor et seer-tak

Kostnaden er ikke partikler per spiller, den er partikler **ganger antall
som ser dem**. Presise mønstre krever én pakke per punkt, fordi Bukkits
`count`-parameter sprer partikler tilfeldig innenfor offset-boksen og dermed
ødelegger en spiral.

```
100 spillere × 4 renders/sek × 6 punkter × 10 seere = 24 000 pakker/sek
```

Uten et tak vokser dette kvadratisk når spillere samler seg — altså nøyaktig
under en clanfight, når serveren har minst å gå på. `max-viewers-per-effect`
gjør at kun de 8 nærmeste ser en gitt ambient-effekt. Visuelt tapes ingenting:
i en klynge på 30 kan du uansett ikke se hvilke partikler som tilhører hvem.

### 6.3 Budsjettene

```yaml
performance:
  ambient-interval-ticks: 5
  view-distance: 32
  death-view-distance: 48
  max-particles-per-effect: 12
  max-particles-per-player-per-second: 80
  max-viewers-per-effect: 8
  combat-intensity: 0.35
```

- `max-particles-per-effect` kapper punkter per render, uansett hva config sier.
- `max-particles-per-player-per-second` teller **genererte punkter per
  kilde-spiller**, uavhengig av hvor mange som ser dem. Seer-multiplikasjonen
  begrenses separat av `max-viewers-per-effect`. Implementert som token bucket
  med kontinuerlig påfyll.
- Budsjettet gjelder **kun ambient**. Hit begrenses av sin egen cooldown og
  death er sjelden nok i seg selv. Dette er et bevisst valg: hadde de delt
  bøtte, kunne en travel ambient-effekt sultet ut dødseffekten din — akkurat
  i det øyeblikket den skal vises.

### 6.4 Avstandssjekker

Seere hentes med Papers `getNearbyPlayers` (chunk-basert oppslag), ikke ved å
løkke over hele serveren. Egne avstandssjekker bruker `distanceSquared`.

Seere filtreres bort hvis de har `/kosmetikk skjul` på, er i vanish, eller er
i spectator.

Kilden ser alltid sin egen kosmetikk. Hen holdes utenfor `max-viewers-per-effect`
og teller ikke mot taket — et tak på 8 betyr altså eieren pluss inntil 8 andre.
Uten dette unntaket ville en spiller midt i en folkemengde miste sin egen
kosmetikk, som er den ene personen som garantert har betalt for å se den.

### 6.5 PremiumVanish

Serveren kjører PremiumVanish, og det må håndteres eksplisitt. En vanish'et
spiller er usynlig for klienten, men returneres fortsatt av `getNearbyPlayers`.
Uten en egen sjekk ville kosmetikken deres avslørt dem — en usynlig admin med
partikler rundt seg er ikke usynlig.

Regelen er: er kilden vanish'et, filtreres seerne gjennom `VanishAPI.canSee`.
Staff som kan se hverandre i vanish ser også hverandres kosmetikk; alle andre
ser ingenting. Spilleren ser alltid sin egen effekt.

To valg verdt å notere:

- **Refleksjon framfor byggavhengighet.** PremiumVanish-API-et distribueres via
  JitPack uten pålitelige tags, og skal ifølge dokumentasjonen aldri shades inn
  i andre plugins. Vi slår opp metodene én gang ved oppstart i stedet.
- **Rask sti.** `erSkjult` sjekkes én gang per effekt, ikke per seer. Er kilden
  ikke vanish'et — altså nesten alltid — gjøres ingen filtrering i det hele tatt,
  og integrasjonen koster ingenting i normal drift.

Uten PremiumVanish installert brukes `vanished`-metadataen, som også SuperVanish
og EssentialsX setter. Pluginen fungerer normalt uansett.

## 7. Combat-tag

Intern og minimal: `Map<UUID, Long>` fra spiller til utløpstidspunkt.

- Settes ved `EntityDamageByEntityEvent` der både angriper og offer er spillere.
- Varighet konfigurerbar, standard 10 sekunder.
- Eneste effekt er å sette `intensity` til `combat-intensity` (0,35).
- Ingen avhengighet til CombatLogX eller lignende.

Spilleren beholder kosmetikken sin under kamp — den blir bare mindre påtrengende.

## 8. Hit- og death-effekter

**Hit** (`EntityDamageByEntityEvent`, spiller mot spiller):
- Cooldown per angriper, standard 120 ms. Uten dette kan høy CPS produsere
  enorme mengder partikler.
- Tegnes ved offerets brystposisjon.
- Ingen effekt hvis skaden avbrytes (`isCancelled`).
- Typisk 8–15 partikler, radius ~0,5 blokker.

**Death** (`PlayerDeathEvent` med spiller-drapsmann):
- Effekten tilhører **drapsmannen**, vises der offeret døde.
- Seer-avstand 48 blokker.
- 20–50 partikler, levetid under 1 sekund, radius 1–2 blokker.
- Kan ha valgfri lyd.

## 9. Opplåsning — kun permissions

En kosmetikk er låst opp hvis spilleren har `blokkcosmetics.cosmetic.<id>`.
Wildcard `blokkcosmetics.cosmetic.*` gir alt.

Permissions registreres dynamisk ved oppstart fra katalogen, slik at LuckPerms
tab-completer dem.

**Konsekvens:** databasen har ingen unlocks-tabell. Kosmetikkkista vil senere
gi tilgang ved å tildele en permission, og skriver aldri til vår database.

Validering skjer på tre steder:
1. Når spilleren klikker i GUI-et.
2. Når profilen lastes ved join.
3. Hvert 100. tick i den sentrale tasken — ett `hasPermission`-kall per
   spiller per 5 sekunder. Dette gjør at en fjernet rank slutter å vise
   kosmetikk uten at spilleren må logge inn på nytt.

Mister spilleren tilgang, ryddes valget bort og hen får en melding.

## 10. Lagring

SQLite som standard, MySQL/MariaDB ved å fylle inn i config. Én felles
`SqlStorage`; dialektforskjellene er isolert i DDL-en.

```sql
CREATE TABLE IF NOT EXISTS cosmetic_profiles (
    uuid        CHAR(36)    NOT NULL PRIMARY KEY,
    ambient     VARCHAR(64)     NULL,
    hit         VARCHAR(64)     NULL,
    death       VARCHAR(64)     NULL,
    hide_others TINYINT     NOT NULL DEFAULT 0,
    updated_at  BIGINT      NOT NULL
);
```

Livssyklus:

```
join  → asynkron lasting → PlayerCosmeticProfile i minnet
bruk  → kun minne, aldri database
valg  → oppdater minne, asynkron skriving
quit  → asynkron skriving hvis endret, fjern fra cache
```

Rendering rører aldri databasen. Alle spørringer går utenfor hovedtråden.
Ved nedkobling flushes ventende skrivinger synkront før pluginen deaktiveres.

Feiler databasen ved oppstart, deaktiveres pluginen med en tydelig logglinje
framfor å kjøre videre uten lagring.

## 11. GUI

Chest-menyer med egen `InventoryHolder`, slik at klikkhåndtering aldri kan
forveksle vår meny med en annen plugins.

**Hovedmeny** — tre knapper:

```
[ Partikler ]   [ Treffeffekt ]   [ Dødseffekt ]
```

**Kategorimeny** — paginert liste. Hvert item viser navn i rarity-farge, og lore:

```
SMARAGDSPIRAL              |  VOID
Sjeldenhet: Sjelden        |  Sjeldenhet: Legendarisk
                           |
✓ Låst opp                 |  ✖ Ikke låst opp
Klikk for å velge          |  Fås fra Kosmetikkkista
```

Låst kosmetikk vises med grått materiale. Valgt kosmetikk får enchant-glow.
Hver kategori har en «Fjern valg»-knapp.

All tekst hentes fra `messages.yml` (§ 12.3), bortsett fra kosmetikk-navnene
som ligger i `cosmetics.yml` ved siden av effektdefinisjonen.

## 12. Konfigurasjon

### 12.1 `config.yml`

```yaml
storage:
  type: SQLITE           # SQLITE eller MYSQL
  mysql:
    host: localhost
    port: 3306
    database: blokkcosmetics
    username: root
    password: ""
    pool-size: 6

performance:
  ambient-interval-ticks: 5
  view-distance: 32
  death-view-distance: 48
  max-particles-per-effect: 12
  max-particles-per-player-per-second: 80
  max-viewers-per-effect: 8
  combat-intensity: 0.35

combat:
  tag-duration-seconds: 10

hit:
  cooldown-millis: 120

worlds:
  mode: BLACKLIST        # BLACKLIST eller WHITELIST
  list: []
```

### 12.2 `cosmetics.yml`

```yaml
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
```

Ugyldige oppføringer (ukjent partikkel, ugyldig hex, negativt antall) logges
med id og hoppes over. Én dårlig oppføring skal aldri hindre resten i å laste.

### 12.3 `messages.yml`

All spillervendt tekst, i MiniMessage-format. Ingen strenger hardkodes utenfor
denne fila, med unntak av kosmetikk-navn (som hører sammen med sin definisjon
i `cosmetics.yml`).

Fire grupper: chat/kommandoer, GUI-tekst, rarity-navn og -farger, og feilmeldinger.

```yaml
prefix: "<gradient:#39FF14:#1a8f00><bold>BLOKK</bold></gradient> <dark_gray>»</dark_gray> "

rarity:
  VANLIG:      { navn: "Vanlig",      farge: "<gray>" }
  SJELDEN:     { navn: "Sjelden",     farge: "<aqua>" }
  EPISK:       { navn: "Episk",       farge: "<light_purple>" }
  LEGENDARISK: { navn: "Legendarisk", farge: "<gold>" }

gui:
  hovedmeny-tittel: "<dark_gray>Kosmetikk"
  laast-opp: "<green>✓ Låst opp <gray>— klikk for å velge"
  ikke-laast-opp: "<red>✖ Ikke låst opp"
  ikke-laast-opp-hint: "<dark_gray>Fås fra Kosmetikkkista"

kommando:
  valgt: "<prefix><gray>Du valgte <white><kosmetikk><gray>."
  mangler-tilgang: "<prefix><red>Du har ikke låst opp denne kosmetikken."
  skjul-paa: "<prefix><gray>Du ser ikke lenger andres kosmetikk."
```

Fila auto-oppgraderes ved oppstart: nøkler som mangler etter en
plugin-oppdatering fylles inn med standardverdi uten å røre eksisterende
endringer.

## 13. Kommandoer

Registreres via Brigadier.

| Kommando | Permission | Effekt |
|---|---|---|
| `/kosmetikk` | `blokkcosmetics.bruk` | Åpner hovedmenyen |
| `/kosmetikk skjul` | `blokkcosmetics.bruk` | Slår av/på visning av andres kosmetikk |
| `/kosmetikk reload` | `blokkcosmetics.admin` | Laster config og katalog på nytt |
| `/kosmetikk set <spiller> <id>` | `blokkcosmetics.admin` | Setter kosmetikk for testing |
| `/kosmetikk clear <spiller>` | `blokkcosmetics.admin` | Fjerner alle valg |

Alias: `/cosmetics`.

`reload` bygger registry og meldinger på nytt og reviderer spillernes valg mot
den nye katalogen. Valg som ikke lenger finnes, fjernes.

## 14. Katalog v1

Et kuratert utvalg, ikke alle 72 mulige kombinasjoner. Ikke alle kombinasjoner
ser bra ut — røyk som fotspor fungerer, røyk som helix blir grøtete.

### 14.1 Ambient — 24

| id | Navn | Mønster | Rarity |
|---|---|---|---|
| `flamme_sirkel` | Flammesirkel | SIRKEL | Vanlig |
| `soul_sirkel` | Soulsirkel | SIRKEL | Vanlig |
| `frost_sirkel` | Frostsirkel | SIRKEL | Vanlig |
| `hjerter_orbit` | Hjerteorbit | ORBIT | Vanlig |
| `lava_fotspor` | Lavafotspor | FOTSPOR | Vanlig |
| `roeyk_fotspor` | Røykfotspor | FOTSPOR | Vanlig |
| `flamme_spiral` | Flammespiral | SPIRAL | Sjelden |
| `soul_spiral` | Soulspiral | SPIRAL | Sjelden |
| `smaragd_spiral` | Smaragdspiral | SPIRAL | Sjelden |
| `smaragd_puls` | Smaragdpuls | PULS | Sjelden |
| `hjerter_puls` | Hjertepuls | PULS | Sjelden |
| `lava_sirkel` | Lavasirkel | SIRKEL | Sjelden |
| `elektrisk_puls` | Elektrisk puls | PULS | Sjelden |
| `soul_orbit` | Soulorbit | ORBIT | Episk |
| `smaragd_orbit` | Smaragdorbit | ORBIT | Episk |
| `elektrisk_orbit` | Elektrisk orbit | ORBIT | Episk |
| `stjerner_orbit` | Stjerneorbit | ORBIT | Episk |
| `void_spiral` | Voidspiral | SPIRAL | Episk |
| `kirsebaer_spiral` | Kirsebærspiral | SPIRAL | Episk |
| `frost_helix` | Frosthelix | HELIX | Episk |
| `void_helix` | Voidhelix | HELIX | Legendarisk |
| `stjerner_helix` | Stjernehelix | HELIX | Legendarisk |
| `regnbue_helix` | Regnbuehelix | HELIX | Legendarisk |
| `regnbue_spiral` | Regnbuespiral | SPIRAL | Legendarisk |

Fordeling: 6 vanlige, 7 sjeldne, 7 episke, 4 legendariske.

### 14.2 Hit — 7

| id | Navn | Form | Rarity |
|---|---|---|---|
| `hit_blod` | Blod | PUNKT | Vanlig |
| `hit_kritisk` | Kritisk | PUNKT | Vanlig |
| `hit_flamme` | Flamme | PUNKT | Vanlig |
| `hit_smaragd` | Smaragd | PUNKT | Sjelden |
| `hit_soul` | Soul | PUNKT | Sjelden |
| `hit_void` | Void | RING | Episk |
| `hit_lyn` | Lyn | SØYLE | Episk |

`hit_lyn` er elektriske partikler i en kort vertikal søyle — ikke et faktisk
lynnedslag.

### 14.3 Death — 12

| id | Navn | Form | Rarity |
|---|---|---|---|
| `death_eksplosjon` | Eksplosjon | KULE | Vanlig |
| `death_roeyk` | Røyk | KULE | Vanlig |
| `death_hjerter` | Hjerter | RING | Vanlig |
| `death_smaragd` | Smaragd | KULE | Sjelden |
| `death_frost` | Frost | RING | Sjelden |
| `death_soul` | Soul | SØYLE | Sjelden |
| `death_stjerner` | Stjerner | KULE | Sjelden |
| `death_lyn` | Lyn | SØYLE | Episk |
| `death_inferno` | Inferno | SØYLE | Episk |
| `death_void` | Void | KULE | Episk |
| `death_totem` | Totem | SØYLE | Legendarisk |
| `death_blodmaane` | Blodmåne | KULE | Legendarisk |

Alle er utvidbare i YAML uten kodeendring.

## 15. Feilhåndtering

| Situasjon | Håndtering |
|---|---|
| Ugyldig kosmetikk i YAML | Logg med id, hopp over, last resten |
| Database utilgjengelig ved oppstart | Logg, deaktiver pluginen |
| Databasefeil under drift | Logg, behold minnet, prøv igjen ved neste skriving |
| Valgt kosmetikk finnes ikke lenger | Fjern valget stille ved lasting |
| Permission fjernet | Rydd valget, gi spilleren beskjed |
| Ukjent partikkel/material | Behandles som ugyldig oppføring |
| Feil under rendering | Fang per spiller, logg én gang, ikke drep tasken |

Siste rad er viktig: et unntak inne i den sentrale tasken skal aldri kunne
stoppe kosmetikken for alle på serveren.

## 16. Testing

Ærlig avgrensning: Bukkit-kode er tungt å enhetsteste, og jeg later ikke som
at tester dekker det visuelle.

**Enhetstestet med JUnit 5, uten server:**
- `PatternMath` — punkttall, radius innenfor grenser, faserotasjon,
  helix-motfase, intensitetsskalering
- `ParticleBudget` — token bucket fyller på riktig, kapper korrekt, isolerer
  spillere fra hverandre
- `CombatTagService` — setting, utløp, oppdatering
- `CosmeticLoader` — gyldig YAML lastes, ugyldige oppføringer hoppes over uten
  å ta med seg resten
- `Messages` — MiniMessage-parsing, placeholder-erstatning, manglende nøkler
- `SqlStorage` — mot SQLite i midlertidig fil: lagre, hente, oppdatere,
  ikke-eksisterende spiller

**Manuelt på lokal Paper 26.2-server:**
- Visuell kvalitet på hvert mønster
- GUI-navigasjon og paginering
- Combat-demping i faktisk PvP
- Ytelse under last

## 17. Framtidige utvidelser

Utenfor v1, men designet skal ikke stenge for dem:

- Kosmetikkkista som egen plugin, som tildeler permissions
- MySQL-basert deling mellom flere servere (SQL-laget er allerede der)
- Item i hotbaren som åpner menyen
- Flere mønstre — krever kun én ny funksjon i `PatternMath`
