# Gute Nacht

Befristetes oder unbefristetes Stummschalten ("Alles still" oder "Nur Vibration") und ein davon
unabhängiger Wecker. minSdk 26, targetSdk 36, compileSdk 37, Kotlin, Compose, MVVM ohne DI-Framework.

**Stand 1.0.0:** Build, Unit-Tests und Lint laufen; Installation auf Redmi Note 17 (HyperOS).
Die Gerätetests unten sind noch offen.

## Bedienung
- Reiter **Stummschalten:** wie still, befristet oder unbefristet, starten. Darunter "Jede Nacht automatisch".
- Reiter **Wecker:** Zeit, Wochentage, Ton und/oder Vibration.
- **Alles wieder normal:** hebt Stummschaltungen auf, auch wenn das Gerät vorher schon stumm war.
  Von Hand im System eingeschaltetes "Nicht stören" kann die App nicht beenden.
- "Alles still" lässt Wecker, Medien und (ab Android 15, abschaltbar) Prioritäts-Chats durch.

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
Startet an den gewählten Tagen automatisch. Unbefristetes Stummschalten bleibt unangetastet. Ein laufender, längerer Timer wird nicht verkürzt.
Liegt der Beginn in einer Zeit, in der das Gerät aus war, wird er nicht nachgeholt.

## Automatisch bauen
`watch.cmd` starten und offen lassen: baut bei jedem neuen Commit im Ordner. Achtung: Dabei läuft
der jeweils eingecheckte Build-Code ohne Rückfrage auf dem Rechner. Ende mit Strg+C.

## Eigener Wecker
Eine Weckzeit mit Wochentagen (ohne Tage: einmalig), Schlummern, Ton und/oder Vibration, ansteigende
Lautstärke, Abbruch nach 10 Minuten. Ein Wecker mit Ton beendet ein laufendes Stummschalten.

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
- [ ] "Alles still" und "Nur Vibration": befristet, unbefristet, Zurücksetzen
- [ ] Ablauf bei gesperrtem Bildschirm (Doze) und nach Neustart
- [ ] Prioritäts-Chat kommt durch, andere nicht
- [ ] Wecker bei gesperrtem Gerät, alle drei Weckarten
- [ ] "Jede Nacht automatisch" über Nacht
- [ ] Kachel, Widget und App-Shortcuts bei beendeter App

## Nicht enthalten
Kalender-Sync, Geofencing, VIP-Anrufer, eigene Personenliste in der App.
