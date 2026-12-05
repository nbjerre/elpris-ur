# ⚡ Elpris-ur

**Elprisen lige nu, direkte på urskiven.** En lille Wear OS-app, der lægger en boks på urskiven med
hvad strømmen koster i denne time i Vestdanmark (DK1), **med alt inkl.** (spotpris, nettarif, Energinets
tariffer, elafgift og moms). En farvet prik viser med det samme, om timen er billig 🟢, middel 🟡 eller dyr 🔴.

*English: A Wear OS complication that shows the current all-inclusive Danish electricity price (DK1)
on your watch face, colour-coded cheap/medium/expensive, with a 24-hour price list one tap away.*

<p align="center">
  <img src="docs/urskive.png" width="300" alt="Illustration af urskiven med elpris-bokse">
  &nbsp;&nbsp;&nbsp;
  <img src="docs/prisliste.png" width="300" alt="Prislisten for de næste timer, skærmbillede fra uret">
</p>
<p align="center"><sub>Til venstre: illustration af boksene på en urskive. Til højre: rigtigt skærmbillede fra uret, når man trykker på boksen.</sub></p>

## Hvad kan den?
- **Boks på urskiven** i tre størrelser: lille (pris + pil mod næste time), rund bue og lang (de næste timer).
- **Farvet prik** 🟢🟡🔴: billigste, mellemste eller dyreste tredjedel af det næste døgn.
- **Tryk på boksen:** liste over de næste 24 timer med farver, og valg af netselskab (de store danske netselskaber).
- **Næsten intet strømforbrug:** uret henter priser 4 gange i døgnet og får en *tidsplan*, så prisen skifter
  af sig selv hver time uden at gå på nettet.

## Sådan virker den (teknik)
| Del | Hvad |
|---|---|
| Sprog | Kotlin, ingen ekstra UI-biblioteker |
| Urskive-boks | `SuspendingTimelineComplicationDataSourceService` med en tidslinje for de kommende timer |
| Baggrundshentning | WorkManager hver 6. time (kun med net) |
| Data | [Energi Data Service](https://www.energidataservice.dk/): `DayAheadPrices` (spotpris, DK1) og `DatahubPricelist` (nettarif + Energinets tariffer og elafgift) |
| Pris | (spot + nettarif + Energinet + elafgift) × 1,25 moms, kvarterpriser lagt sammen til timer |

Ting, der var værd at lære undervejs:
- **Net på uret:** Wear OS sender som standard appens internet via telefonen (Bluetooth). Appen beder derfor selv
  om urets WiFi, mens den henter, og slipper det bagefter.
- **Rate limit:** Energi Data Service svarer `429`, hvis man spørger for tit, så appen venter den tid, serveren beder om.
- **Farver:** mange urskiver viser al boks-tekst i én farve. Emoji-prikker beholder deres farve, så det er dem, der viser niveauet.

## Installér på dit ur
1. Slå udviklerindstillinger og **Fejlfinding via WiFi** til på uret.
2. Byg appen (se nedenfor), eller hent APK'en under *Releases*.
3. Forbind og installer med [Android platform-tools](https://developer.android.com/tools/releases/platform-tools):
   ```
   adb pair <ip:port> <kode>
   adb connect <ip:port>
   adb install -r elpris-ur.apk
   ```
4. Hold fingeren på urskiven → **Tilpas** → vælg en boks → **Elpris nu**.
5. Tryk på boksen og vælg dit netselskab (står på elregningen).

## Byg selv
Kræver Android SDK (platform 35) og Gradle 8.9+:
```
echo sdk.dir=C:/sti/til/Android/Sdk > local.properties
gradle assembleRelease
```
APK'en havner i `app/build/outputs/apk/release/`.

## Begrænsninger
- Kun Vestdanmark (DK1). Elselskabets eget lille tillæg (typisk 0–20 øre/kWh) er ikke med.
- Lavet og afprøvet på OnePlus Watch 2 (Wear OS 4).

## Licens
MIT. Prisdata fra Energi Data Service (Energinet).
