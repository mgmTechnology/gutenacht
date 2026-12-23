# Gute Nacht

Zeitgesteuertes Stummschalten (Lautlos, Vibration, Nicht stören) mit automatischem Zurücksetzen.
minSdk 26, targetSdk 36, compileSdk 37, Kotlin, Compose, MVVM ohne DI-Framework.

**Stand:** Die reine Kotlin-Logik (`domain/TimerLogic.kt`) ist getestet. Der Android-Build und die
Gerätetests stehen aus.

## Bauen
Per Doppelklick auf `build.cmd` (Log: `logs/build.log`) oder von Hand:

1. Projekt in einer aktuellen Android Studio Version öffnen, SDK Platform 37 installieren.
2. `./gradlew testDebugUnitTest lintDebug assembleDebug`
3. APK: `app/build/outputs/apk/debug/app-debug.apk`

Die Versionsnummern (AGP 9.4.0, Gradle 9.6.0, Compose BOM 2026.08.00) entsprechen denen, mit denen
auf dem Entwicklungsrechner bereits gebaut wird. Meldet der erste Sync eine Inkompatibilität, den AGP Upgrade Assistant nutzen.

## Ablauf

```mermaid
sequenceDiagram
    participant U as UI / Kachel / Widget
    participant C as TimerController
    participant A as AlarmManager
    participant S as TimerService (FGS)
    U->>C: start(Endzeit) aus sichtbarer Activity
    C->>C: Zustand sichern, Ton ändern, speichern
    C->>A: exakter Alarm
    U->>S: Service starten (Benachrichtigung)
    A->>S: UnmuteReceiver: expire
    S->>C: expire()
    C->>C: nur von der App geänderte Werte zurücksetzen
    S->>S: stopSelf()
```

## Entscheidungen
| Thema | Entscheidung | Grund |
|---|---|---|
| Foreground Service während des Timers | Pflicht | Android 17 verwirft `setRingerMode()` im Hintergrund ohne Exception |
| targetSdk 36 | bewusst | ab 37 zusätzlich While-in-Use-Recht nötig; nach Neustart nicht gegeben |
| `QuickActionActivity` | Abweichung von Single-Activity | Kachel und Widget brauchen eine sichtbare Activity |
| Manuelle Änderung während Timer | bleibt erhalten | Vorgabe |
| `USE_EXACT_ALARM` | ja | Verteilung nur auf eigene Geräte |
| DI | manueller Container | Projektgröße |

## Nachtplan
Startet an den gewählten Tagen automatisch. Ein laufender, längerer Timer wird nicht verkürzt.
Liegt der Beginn in einer Zeit, in der das Gerät aus war, wird er nicht nachgeholt.

## Automatisch bauen
`watch.cmd` starten und offen lassen: baut bei jedem neuen Commit im Ordner. Achtung: Dabei läuft
der jeweils eingecheckte Build-Code ohne Rückfrage auf dem Rechner. Ende mit Strg+C.

## Eigener Wecker
Eine Weckzeit mit Wochentagen (ohne Tage: einmalig), Schlummern, Vibration, ansteigende Lautstärke,
Abbruch nach 10 Minuten. Beim Klingeln wird ein laufender Stumm-Timer beendet.

**Vor produktiver Nutzung am Gerät prüfen.** Grenzen:
- Nach einem Neustart klingelt er erst wieder, wenn das Gerät einmal entsperrt wurde (kein Direct Boot).
- Ein während des Schlummerns neu gestartetes Gerät verliert die Schlummerzeit.
- HyperOS: "Autostart", "Auf dem Sperrbildschirm anzeigen" und "Pop-ups im Hintergrund" erlauben.

## Bekannte Grenzen
- HyperOS: Der Kalender belegt bis Mitternacht den "nächsten Wecker" (00:00). Vorher sind
  "Bis zum Wecker" deshalb ohne Wirkung. Der Nachtplan prüft um 00:05 erneut und passt sein Ende
  an. Ein erst danach gestellter Wecker wird nicht berücksichtigt.
- "App beenden erzwingen" löscht Alarme; der Ton bleibt stumm, bis die App wieder geöffnet wird.
- Hersteller-Akkusparfunktionen (z. B. Xiaomi) können den Service beenden.
- Die Lautlos-Umsetzung unterscheidet sich je nach Gerät (teils inklusive "Nicht stören").

- Android 12 mit entzogenem Recht für exakte Alarme: ungenauer Alarm ohne Hinweisdialog
  (abweichend von der Spezifikation).

## Gerätetests (offen)
- [ ] Alle drei Modi: Start, Ablauf, Zurücksetzen
- [ ] 5-Minuten-Timer bei gesperrtem Bildschirm (Doze)
- [ ] App aus der Übersicht wischen
- [ ] Neustart während des Timers, auch mit Endzeit in der Ausschaltphase
- [ ] Manuelle Änderung während des Timers bleibt
- [ ] DND-Zugriff während des Timers entziehen
- [ ] Android 17: `adb shell cmd audio set-enable-hardening throw`, dann `adb logcat | grep AudioHardening`.
      Der Schalter verlangt auch bei targetSdk 36 das While-in-Use-Recht; Meldungen beim Ablauf
      nach Neustart sind dann erwartbar. Danach wieder auf `disable` bzw. Gerät neu starten.
- [ ] Kachel, Widget und App-Shortcuts bei beendeter App
- [ ] Nachtplan bei gesperrtem Bildschirm, auch nach Neustart
- [ ] "Bis zum Wecker"

## Nicht enthalten
Kalender-Sync, Geofencing, VIP-Ausnahmen.
