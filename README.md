# BlokkCosmetics

Kosmetiske partikkeleffekter for Paper 26.2, laget for PvP-servere.

Tre kategorier, og bevisst ikke flere:

| | Når den vises | Kostnad |
|---|---|---|
| **Ambient** | Kontinuerlig rundt spilleren | Periodisk — den eneste som koster noe |
| **Treff** | Når du treffer en annen spiller | Event-drevet, 0,2–0,5 sekunder |
| **Død** | Der du dreper en spiller | Event-drevet, sjelden |

43 kosmetikker følger med: 24 ambient, 7 treff, 12 død.

## Krav

- **Paper 26.2 eller nyere**
- **Java 25** — Paper 26.1+ starter ikke på eldre
- PremiumVanish eller SuperVanish (valgfritt, men anbefalt — se under)

## Installasjon

Legg jar-fila i `plugins/` og start serveren. Alt annet genereres.

```
plugins/BlokkCosmetics/
  config.yml       innstillinger og ytelsestak
  cosmetics.yml    katalogen
  messages.yml     all spillervendt tekst
  data.db          SQLite (standard)
```

## Kosmetikk er data, ikke kode

Det er nøyaktig **to** effekt-klasser i hele pluginen. Alle 43 kosmetikker er
kombinasjoner av en partikkel, et mønster eller en burst-form, en farge og noen
tall — definert i YAML.

```yaml
smaragd_spiral:
  navn: "<green>Smaragdspiral"
  rarity: SJELDEN
  ikon: EMERALD
  monster: SPIRAL
  punkter: 6
  partikkel: { particle: DUST, color: "#39FF14", size: 0.8 }
```

Seks mønstre (`SIRKEL`, `SPIRAL`, `FOTSPOR`, `ORBIT`, `PULS`, `HELIX`) og fire
burst-former (`PUNKT`, `RING`, `KULE`, `SOEYLE`) kombineres fritt med partikler
og farger. Kosmetikk nummer 44 krever ingen Java.

En ødelagt oppføring logges med sin id og hoppes over — resten av katalogen
lastes som normalt.

## Opplåsning

Utelukkende permissions. Det finnes ingen unlocks-tabell.

```
blokkcosmetics.cosmetic.<id>    låser opp én kosmetikk
blokkcosmetics.cosmetic.*       låser opp alt
blokkcosmetics.bruk             tilgang til /kosmetikk (standard: alle)
blokkcosmetics.admin            administrative underkommandoer (standard: op)
```

Permissions registreres dynamisk fra katalogen, så LuckPerms tab-completer dem.
Mister en spiller tilgang, ryddes valget bort innen fem sekunder og spilleren får
beskjed.

## Kommandoer

| Kommando | Effekt |
|---|---|
| `/kosmetikk` | Åpner menyen (alias `/cosmetics`) |
| `/kosmetikk skjul` | Slår av/på visning av andres kosmetikk |
| `/kosmetikk reload` | Laster config og katalog på nytt |
| `/kosmetikk set <spiller> <id>` | Setter kosmetikk for en spiller |
| `/kosmetikk clear <spiller>` | Fjerner alle valg |

## Ytelse

Pluginen er skrevet for en server der 30 mot 30 skjer regelmessig.

- **Én sentral task** for hele pluginen. Aldri én per spiller.
- **Seer-tak.** Kostnaden ved partikler er punkter *ganger* antall som ser dem,
  så uten et tak vokser lasten kvadratisk når spillere samler seg — altså
  nøyaktig under en kamp. Ambient vises til de nærmeste 8, treff og død til 16.
- **Partikkelbudsjett** per spiller per sekund, som token bucket.
- **Combat-demping:** ambient faller til 35 % mens du er i kamp, framfor å slås av.
- **Fotspor uten `PlayerMoveEvent`.** Den sentrale tasken sammenligner posisjon
  mot forrige render.
- **Rendering rører aldri databasen.** Valg lastes ved innlogging og ligger i minnet.

Alle tak er konfigurerbare i `config.yml`.

## PremiumVanish

En vanish'et spiller er usynlig for klienten, men ligger fortsatt i serverens
lister. Uten en eksplisitt sjekk ville kosmetikken deres avslørt dem — en usynlig
moderator med en partikkelsøyle rundt seg er ikke usynlig.

Er kilden vanish'et, filtreres seerne gjennom `VanishAPI.canSee`. Staff som kan se
hverandre i vanish ser også hverandres kosmetikk; alle andre ser ingenting.

Sjekken koster ingenting i normal drift: er kilden ikke vanish'et — altså nesten
alltid — gjøres ingen filtrering i det hele tatt.

Uten PremiumVanish brukes `vanished`-metadataen, som også SuperVanish og
EssentialsX setter.

## Lagring

SQLite som standard, ingen oppsett nødvendig. MySQL/MariaDB ved å fylle inn i
`config.yml` — nyttig hvis kosmetikken skal deles på tvers av flere servere.

Kun *valg* lagres. Databasen berøres aldri under rendering.

## Bygging

```bash
./gradlew build
```

Jar-fila havner i `build/libs/`. Gradle laster ned JDK 25 selv via toolchain, så
du trenger ikke installere det for å bygge.

## Testing

```bash
./gradlew test
```

167 tester. Mønster-matematikk, burst-geometri, farger, partikkelbudsjett,
cooldowns, config-grenser, meldingsfletting, katalog-parsing, registeret,
SQLite-lagring og profilhåndtering kjøres uten server.

Det visuelle må verifiseres manuelt — se [`docs/MANUELL-TESTING.md`](docs/MANUELL-TESTING.md).

## Dokumentasjon

- [Design](docs/superpowers/specs/2026-08-17-blokkcosmetics-design.md) — arkitektur og begrunnelser
- [Implementasjonsplan](docs/superpowers/plans/2026-08-17-blokkcosmetics.md)
- [Manuell testing](docs/MANUELL-TESTING.md) — det testene ikke kan dekke
