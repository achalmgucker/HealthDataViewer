# Auftrag: Android-App „HealthDataViewer“ erstellen

Erstelle im aktuellen Verzeichnis ein vollständiges, baubares Android-Studio-Projekt für die App **HealthDataViewer**. Lies zuerst diese Anforderungen vollständig, lege dann das Projekt an und prüfe am Ende, dass es fehlerfrei baut.

## 1. Projekt-Grundlagen

- **App-Name:** `HealthDataViewer`
- **Package-Name / applicationId / namespace:** `de.achalmgucker.healthdataviewer`
- **Sprache:** ausschließlich Kotlin (kein Java).
- **minSdk:** 33 (Android 13). **targetSdk/compileSdk:** die aktuell neueste stabile API-Stufe.
- **Projektformat:** aktuelles Android-Studio-Format:
  - Gradle mit Kotlin DSL (`settings.gradle.kts`, `build.gradle.kts`)
  - Version Catalog (`gradle/libs.versions.toml`) für alle Abhängigkeiten und Plugins
  - aktuelle stabile Versionen von Android Gradle Plugin, Kotlin und Gradle Wrapper (inkl. `gradlew`, `gradlew.bat`, `gradle/wrapper/`)
  - ein Modul `app`
- **UI:** Jetpack Compose mit Material 3 (Compose BOM), Single-Activity-Architektur.
- **Architektur:** MVVM — `ViewModel` mit `StateFlow` für den UI-Zustand, ein Repository-/Datenquellen-Layer für den Zugriff auf die Gesundheitsdaten, Kotlin Coroutines für asynchrone Aufrufe. Keine unnötigen Bibliotheken (kein DI-Framework nötig).
- `.gitignore` für Android-Projekte anlegen.

## 2. Zugriff auf Gesundheitsdaten (Health Connect)

- Verwende **Health Connect** über die Jetpack-Bibliothek `androidx.health.connect:connect-client` (aktuelle stabile Version).
- Die App greift **nur lesend** zu. Deklariere im Manifest ausschließlich `android.permission.health.READ_*`-Berechtigungen für die unterstützten Datentypen, keine Schreibrechte.
- Fordere zusätzlich `android.permission.health.READ_HEALTH_DATA_HISTORY` an, damit auch Tage abgefragt werden können, die mehr als 30 Tage vor der ersten Berechtigungserteilung liegen. Falls diese Berechtigung fehlt, soll die App für ältere Tage einen verständlichen Hinweis anzeigen.
- Berücksichtige die Verfügbarkeit von Health Connect (`HealthConnectClient.getSdkStatus`):
  - Android 14+: Health Connect ist Teil des Systems.
  - Android 13: Health Connect ist eine separate App. Ist sie nicht installiert oder muss aktualisiert werden, zeige einen Hinweis mit Button, der zum Play Store führt.
  - Im Manifest das nötige `<queries>`-Element für das Health-Connect-Paket ergänzen.
- Berechtigungen per `PermissionController.createRequestPermissionResultContract()` anfragen. Die App muss sinnvoll reagieren, wenn der Nutzer Berechtigungen ganz oder teilweise verweigert: Nur die erlaubten Datentypen werden angezeigt, für die anderen gibt es einen Hinweis und die Möglichkeit, erneut anzufragen.
- Pflicht für Health Connect: eine Activity bzw. ein Screen mit der **Datenschutzerklärung/Berechtigungsbegründung**, erreichbar über
  - den Intent-Filter `androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE` (Android 13) und
  - den `activity-alias` mit `android.intent.action.VIEW_PERMISSION_USAGE` und Kategorie `android.intent.category.HEALTH_PERMISSIONS` (Android 14+).
  Ein einfacher, erklärender Text („Die App liest Gesundheitsdaten nur zur Anzeige auf diesem Gerät; es werden keine Daten gespeichert oder übertragen.“) genügt.

### Unterstützte Datentypen

Unterstütze mindestens diese Health-Connect-Datentypen (jeweils mit eigener Lese-Berechtigung):

| Datentyp | Record | Darstellung |
|---|---|---|
| Schritte | `StepsRecord` | Tagessumme + Verlauf |
| Herzfrequenz | `HeartRateRecord` (Samples!) | Min/Ø/Max + Diagramm |
| Ruhepuls | `RestingHeartRateRecord` | Wert(e) |
| Gewicht | `WeightRecord` | Wert(e) |
| Blutdruck | `BloodPressureRecord` | systolisch/diastolisch |
| Sauerstoffsättigung | `OxygenSaturationRecord` | Wert(e) |
| Distanz | `DistanceRecord` | Tagessumme |
| Aktive Kalorien | `ActiveCaloriesBurnedRecord` | Tagessumme |
| Schlaf | `SleepSessionRecord` | Dauer + Zeitraum |

Strukturiere den Code so, dass weitere Datentypen leicht ergänzt werden können (z. B. eine zentrale Liste/Sealed-Class mit Datentyp, Berechtigung, Einheit, Anzeigename und Lesefunktion).

## 3. Funktionale Anforderungen

1. **Tagesansicht:** Der Hauptbildschirm zeigt die Gesundheitsdaten **eines ausgewählten Tages** (Standard: heute). Der Tag reicht von 00:00 bis 24:00 Uhr in der **lokalen Zeitzone** des Geräts (`ZoneId.systemDefault()`); berücksichtige Sommer-/Winterzeitwechsel korrekt.
2. **Darstellung pro Datentyp:** Jeder Datentyp mit Daten erscheint als eigene Karte (Material-3-Card) mit Titel, Einheit und Werten.
   - **Genau ein Messwert** am Tag: Wert mit Uhrzeit als Text anzeigen.
   - **Mehrere Messwerte** am Tag: zusätzlich ein **y/t-Diagramm** (Liniendiagramm, x-Achse = Uhrzeit des Tages 0–24 h, y-Achse = Messwert mit Einheit) sowie eine Zusammenfassung (Min, Max, Durchschnitt bzw. Summe, je nach Datentyp).
   - Bei Herzfrequenz die einzelnen Samples der `HeartRateRecord`s als Messpunkte verwenden.
   - Bei Blutdruck zwei Linien (systolisch, diastolisch) in einem Diagramm.
   - Bei Summenwerten über Zeiträume (Schritte, Distanz, Kalorien) die Tagessumme per `aggregate` ermitteln und für das Diagramm z. B. stündlich gruppierte Werte (`aggregateGroupByDuration`) verwenden.
   - Datentypen ohne Daten am gewählten Tag werden in einer kompakten Liste „Keine Daten“ zusammengefasst oder ausgeblendet.
3. **Diagramm:** Implementiere das Diagramm selbst mit Compose `Canvas` (keine externe Chart-Bibliothek), mit Achsenbeschriftung (Stunden auf der x-Achse, sinnvolle Skalierung und 3–5 Beschriftungen auf der y-Achse), Messpunkten und Verbindungslinien. Es muss im hellen und dunklen Theme gut lesbar sein.
4. **Tagesauswahl:** Oben in der App (z. B. in der TopAppBar) wird das gewählte Datum angezeigt. Ein Tippen darauf öffnet einen Material-3-`DatePickerDialog`. Zukünftige Tage sind nicht auswählbar. Zusätzlich Pfeil-Buttons „vorheriger Tag“ / „nächster Tag“ für schnelles Blättern.
5. **Zustände:** Lade-Anzeige während der Abfrage, Fehlermeldung mit „Erneut versuchen“, Hinweis wenn Health Connect nicht verfügbar ist oder keine Berechtigungen erteilt wurden. Pull-to-Refresh oder ein Aktualisieren-Button.
6. Das gewählte Datum bleibt bei Konfigurationsänderungen (Bildschirmdrehung) erhalten.

## 4. Sprache, Formatierung, Gestaltung

- Alle Texte der Oberfläche auf **Deutsch** und in `strings.xml` (keine fest codierten Strings in Composables).
- Datums-, Uhrzeit- und Zahlenformatierung gemäß Gerätelocale.
- Material-3-Theme mit Dynamic Color (Android 12+ vorhanden, also immer verfügbar) und Dark-Mode-Unterstützung.
- Ein einfaches App-Icon (Adaptive Icon als Vector Drawable).

## 5. Qualität und Abschluss

- Sauberer, kommentierter Kotlin-Code; sinnvolle Paketstruktur (z. B. `data`, `ui`, `ui.components`, `ui.theme`).
- Unit-Tests für die reine Logik (z. B. Berechnung der Tagesgrenzen in der lokalen Zeitzone, Min/Max/Durchschnitt, Achsenskalierung des Diagramms).
- Optional: Compose-`@Preview`s für die Karten und das Diagramm mit Beispieldaten.
- Führe am Ende `./gradlew assembleDebug` und `./gradlew testDebugUnitTest` aus und behebe alle Fehler, bis beides erfolgreich ist.
- Lege eine kurze `README.md` an mit: Zweck der App, Voraussetzungen (Android 13+, Health Connect), Hinweis, wie man im Emulator Testdaten erzeugt (z. B. über die Health-Connect-Toolbox oder eine App, die Daten nach Health Connect schreibt), und Build-Anleitung.
- Fasse mir zum Schluss zusammen, was erstellt wurde, welche Versionen verwendet wurden und welche Punkte ich ggf. manuell prüfen sollte.
