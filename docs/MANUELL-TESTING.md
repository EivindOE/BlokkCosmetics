# Manuell testing av BlokkCosmetics

Alt som kan verifiseres uten en spiller er allerede bekreftet på en ekte Paper
26.2-server: pluginen laster, alle 43 kosmetikker bygges, `/kosmetikk reload`
svarer, databasen opprettes og nedstengingen er ren.

Denne lista er det som **ikke** kan automatiseres. Hvert punkt finnes fordi noe
konkret kan gå galt der, ikke for ordens skyld.

## Før du starter

- Serveren må kjøre **Java 25**. Paper 26.2 nekter å starte på 21.
- Legg `BlokkCosmetics-1.0.0.jar` i `plugins/`.
- Ha **PremiumVanish installert** for vanish-testene. Uten den faller pluginen
  tilbake på metadata-modus, og da tester du noe annet enn det som kjører i drift.
- Du trenger to konti for treff-, døds- og vanish-testene.

Gi deg selv alt: `/lp user <deg> permission set blokkcosmetics.cosmetic.* true`

---

## 1. Oppstart

- [ ] Konsollen sier `BlokkCosmetics aktivert med 43 kosmetikker`
- [ ] **Ingen** advarsler som nevner `cosmetics.yml`
- [ ] Konsollen sier `Koblet mot PremiumVanish-API-et` (ikke metadata-fallback)

Sier den fallback, er vanish-integrasjonen ikke aktiv og punkt 6 tester ingenting.

## 2. Meny og opplåsning

- [ ] `/kosmetikk` åpner hovedmenyen med tre knapper
- [ ] Hver knapp åpner sin kategori
- [ ] Ingen tekst viser `<mangler melding: ...>` noe sted

Det siste er viktigere enn det ser ut. En manglende meldingsnøkkel gir ikke feil
i loggen — den vises som rå plassholdertekst til spillerne.

- [ ] Ta bort tilgangen din igjen (`permission unset blokkcosmetics.cosmetic.*`)
- [ ] Alt vises nå grått med «Ikke låst opp»
- [ ] Klikk på en låst → beskjed om manglende tilgang, ingenting velges
- [ ] Gi tilgang til én enkelt: `permission set blokkcosmetics.cosmetic.smaragd_spiral true`
- [ ] Kun den viser eget ikon og «Låst opp»
- [ ] Velg den → partikler starter, ikonet får glød
- [ ] Fjern tilgangen mens den er valgt → effekten stopper **av seg selv innen ~5
      sekunder**, og du får meldingen om at valget ble fjernet
- [ ] Samme for treff- og dødseffekt: velg en, fjern tilgangen, sjekk at valget
      også forsvinner fra menyen (ikke bare slutter å vises)

Det siste er revalideringen. Skjer det ikke, beholder en spiller kosmetikk etter
at rangen er fjernet.

- [ ] Paginering: bla fram og tilbake i partikkel-kategorien, sjekk at ingen
      oppføring hoppes over eller gjentas mellom sidene

## 3. De seks mønstrene

Bruk `/kosmetikk set <deg> <id>` for å bytte raskt. Kommandoen krever at målet
har permissionen — den omgår ikke opplåsningen, for revalideringen ville uansett
strippet valget av igjen etter fem sekunder.

| Mønster | id | Forventet |
|---|---|---|
| Sirkel | `flamme_sirkel` | Ring ved føttene som roterer |
| Spiral | `smaragd_spiral` | Stiger fra føtter til hode |
| Orbit | `soul_orbit` | Kretser rundt overkroppen |
| Puls | `smaragd_puls` | Ring som utvider og trekker seg sammen |
| Helix | `void_helix` | To tråder i motfase |
| **Fotspor** | `lava_fotspor` | **Vises når du går, borte når du står stille** |

- [ ] Fotspor vises faktisk ved gange

Dette punktet er ikke rutine. Fotspor kunne opprinnelig **aldri** rendre — en
høne-og-egg-feil der posisjonen ble lagret etter en `return` som alltid ble tatt.
Fikset, men aldri sett i praksis.

- [ ] Fotspor er borte når du står stille
- [ ] Regnbue-effektene (`regnbue_helix`) skifter farge jevnt, ikke hakkete

## 4. Treffeffekter

- [ ] Sett en treffeffekt, slå den andre spilleren → kort utbrudd ved brystet
- [ ] **Spam-klikk** → effekten kommer ikke på hvert klikk

Uten cooldownen produserer høy klikkerate et partikkelbyge per klikk. Det er
selve grunnen til at treffeffekter er trygge i PvP.

- [ ] Slå en spiller uten å ha treffeffekt valgt, velg så en, og slå igjen →
      effekten kommer med en gang

Det siste sjekker at cooldownen ikke armeres av slag som ikke viser noe.

## 5. Dødseffekter — særlig lyd

- [ ] Sett `death_soul`, drep den andre → effekt der de døde, **og lyd**
- [ ] Sett `death_lyn`, gjenta → effekt **og lyd**

Disse to er ikke tilfeldig valgt. Lydnøklene deres har understrek inne i leddet
(`particle.soul_escape`, `entity.lightning_bolt.thunder`) og ville blitt avvist
med den opprinnelige koden. Serverstart bekreftet at de *lastes*; bare øret ditt
kan bekrefte at de faktisk **spilles**.

- [ ] Prøv `death_totem` og `death_blodmaane` — større effekt, tydelig lyd
- [ ] Effekten vises der offeret døde, ikke der du står

## 6. PremiumVanish

Dette er sikkerhetstesten. En vanish'et moderator som lekker posisjon gjennom
partikler er verre enn ingen kosmetikk i det hele tatt.

- [ ] Sett en ambient-effekt, gå i vanish
- [ ] **Fra en vanlig spillers øyne: ingen partikler i det hele tatt**
- [ ] Fra dine egne øyne: du ser fortsatt din egen effekt
- [ ] Fra en annen staff som kan se deg i vanish: effekten er synlig
- [ ] Gå ut av vanish → alle ser den igjen
- [ ] Gjenta med treffeffekt: slå noen mens du er i vanish, sjekk at offeret
      ikke ser en partikkelsky avsløre deg

## 7. Meny-sikkerhet

- [ ] Åpne menyen, **dra** en gjenstand fra beholdningen din over menyfeltene
- [ ] Sjekk at gjenstanden fortsatt er i beholdningen din etterpå

Uten dra-håndtering forsvant gjenstander stille — flyttet inn i en midlertidig
beholdning som forkastes ved lukking. Ingen feilmelding, bare borte.

- [ ] Dra innenfor din egen beholdning mens menyen er åpen → skal fortsatt virke
- [ ] Shift-klikk gjenstander mot menyen → ingenting flyttes
- [ ] Lukk menyen med Esc midt i alt → ingenting mistet

## 8. Skjul-toggle og lagring

- [ ] `/kosmetikk skjul` → du slutter å se andres kosmetikk, beholder din egen
- [ ] Kjør igjen → andres er tilbake
- [ ] Logg ut og inn → valg og skjul-innstilling er beholdt
- [ ] Velg noe **umiddelbart** etter innlogging, logg ut og inn igjen →
      valget er beholdt

Det siste sjekker en race: lastingen fra databasen skjer asynkront, og et valg
gjort før den er ferdig skal ikke overskrives.

## 9. Reload

- [ ] Endre `navn` på en kosmetikk i `cosmetics.yml`
- [ ] `/kosmetikk reload` → `Lastet inn 43 kosmetikker`
- [ ] Menyen viser nytt navn
- [ ] Ambient-effekten kjører fortsatt, og partiklene er **ikke dobbelt så tette**

Tettere partikler etter reload betyr at den gamle render-tasken ikke ble stoppet.

- [ ] Kjør reload fem ganger på rad, sjekk igjen
- [ ] Legg inn en bevisst feil (`monster: TULL`) → **én** advarsel, de 42 andre laster
- [ ] Ha den ødelagte kosmetikken **valgt** på en spiller mens du reloader, vent et
      halvminutt, rett feilen og reload igjen → valget skal fortsatt være der
- [ ] Ødelegg hele `cosmetics.yml` (f.eks. slett en kolon), reload, vent, rett den
      opp igjen og reload → alle spilleres valg skal fortsatt være intakte

De to siste er funn 1: en delvis eller uleselig katalog skal aldri kunne slette
noens valg fra databasen.

## 10. Ytelse

- [ ] Få flere spillere med ambient-effekter til å stå samlet
- [ ] Sjekk `/spark profiler` eller `/timings` → `AmbientTask` skal være neglisjerbar
- [ ] Sett `max-viewers-per-effect: 1`, reload, se at partikkelmengden synker merkbart
- [ ] Sett `max-viewers-per-burst: 1`, reload, la en tredje spiller se på et treff →
      kun angriperen og den nærmeste ser treffeffekten

Det siste beviser at taket faktisk virker, ikke bare at det står i fila.

- [ ] Under kamp: ambient-effekten blir tydelig tynnere, og normal igjen etter ~10 sek

---

## Hvis noe feiler

Ta med denne informasjonen — den peker rett på riktig lag:

- **Manglende tekst / `<mangler melding: ...>`** → meldingsnøkkel mangler i `messages.yml`
- **Kosmetikk mangler i menyen** → se konsollen ved oppstart for advarsel om den oppføringen
- **Ingen lyd på dødseffekt** → lydnøkkelen må være på punktum-form, f.eks.
  `particle.soul_escape`. ENUM-stil virker ikke for navn med understrek inne i et ledd.
- **Partikler etter reload er doble** → render-tasken ble ikke stoppet
- **Vanish lekker** → sjekk at konsollen sa `Koblet mot PremiumVanish-API-et` ved oppstart
