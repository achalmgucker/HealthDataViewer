# HealthDataViewer

Android-App, die die Gesundheitsdaten eines gewählten Tages aus **Health Connect** anzeigt – ausschließlich lesend.

- Pro Datentyp eine Karte. Bei genau einem Messwert wird dieser mit Uhrzeit angezeigt. Bei mehreren Messwerten erscheinen Min/Ø/Max und ein y/t-Diagramm (x-Achse 0–24 Uhr).
- Tagesauswahl über einen Material-3-Datumsdialog sowie Pfeile für vorherigen/nächsten Tag. Zukünftige Tage sind gesperrt.
- Unterstützte Datentypen: Schritte, Herzfrequenz, Ruhepuls, Gewicht, Blutdruck, Sauerstoffsättigung, Atemfrequenz, Distanz, aktive Kalorien, Schlaf, Training.
- Schritte, Distanz und Kalorien zeigen die Tagessumme und den Verlauf pro Stunde.
- Schlaf wird dem Tag zugeordnet, an dem die Schlafsitzung endet. Liefert die Quell-App Schlafphasen, zeigt die Karte ein Hypnogramm (Wach, REM, Leicht, Tief) mit Dauer und Anteil jeder Phase. Darunter steht die Atemfrequenz während des Schlafs (Ø, Bereich und Verlauf auf derselben Zeitachse).
- Trainingseinheiten werden dem Tag zugeordnet, an dem sie beginnen. Pro Training werden Sportart, Uhrzeit, Dauer und der Name der Quell-App (z. B. „OHealth“) angezeigt.
- Ein Tipp auf ein Training öffnet die Detailansicht: Dauer, Distanz, Tempo (Laufen, Gehen, Wandern) bzw. Geschwindigkeit, aktive Kalorien, Schritte, Puls (Ø/Max), Pulsverlauf und Zeit in den Pulszonen 1–5. Für die Pulszonen gibt man einmal den Maximalpuls ein; er wird nur auf dem Gerät gespeichert.
- Liefert die Quell-App Abschnitte, zeigt die Detailansicht eine Zeitleiste (Bewegung farbig, Pausen grau), Anzahl und Dauer je Abschnittsart sowie auf Wunsch jeden Abschnitt mit Zeitraum und Ø-Puls. Wiederholungen erscheinen nur bei Kraftübungen; OHealth setzt sie bei Gehen, Radfahren und Pausen pauschal auf 1.
- Liefert die Quell-App Runden, stehen sie mit Länge, Tempo bzw. Geschwindigkeit und Ø-Puls in der Detailansicht.
- Der Kalender (Tipp auf das Datum) markiert alle Tage mit mindestens einem Training. Ein Training zählt zu dem Tag, an dem es beginnt.
- Unter den Trainings des Tages stehen Trainingszeit und Anzahl der Trainings für die Woche und den Monat des gewählten Tages. Die Woche beginnt am Wochentag der Spracheinstellung (wie im Kalender).
- GPS-Strecke in der Detailansicht: Linie ohne Kartenhintergrund mit Start, Ziel, Maßstab und Nordpfeil, dazu GPS-Distanz, Anstieg, Höhenbereich und Höhenprofil. Health Connect gibt Strecken erst nach Zustimmung frei (pro Training oder dauerhaft). Über „In Karten-App öffnen“ und „Als GPX teilen“ lässt sich die Strecke als GPX-Datei an andere Apps übergeben; die App selbst bleibt ohne Internetzugriff.

## Voraussetzungen

- Android 13 (API 33) oder höher.
- Android 14+: Health Connect ist Teil des Systems.
- Android 13: Die App **Health Connect** aus dem Play Store muss installiert sein. Fehlt sie, bietet die App einen Link zum Play Store an.
- Für Tage, die mehr als 30 Tage vor der ersten Freigabe liegen, wird die Berechtigung „Vergangene Daten lesen“ (`READ_HEALTH_DATA_HISTORY`) benötigt, sofern die Health-Connect-Version sie unterstützt.

## Projekt

| | |
|---|---|
| Package | `de.achalmgucker.healthdataviewer` |
| Sprache / UI | Kotlin, Jetpack Compose, Material 3 (Dynamic Color, Dark Mode) |
| Architektur | MVVM (`HealthViewModel` + `StateFlow`), `HealthConnectRepository` |
| Build | Gradle 9.9.1 (Kotlin DSL, Version Catalog), AGP 9.5.1, Kotlin 2.4.21 |
| SDK | minSdk 33, target/compileSdk 37 |
| Health Connect | `androidx.health.connect:connect-client` 1.1.0 |

Paketstruktur unter `app/src/main/java/de/achalmgucker/healthdataviewer/`:

- `data/` – `HealthMetric` (zentrale Liste der Datentypen), Lesefunktionen (`MetricReaders`), Repository, Datenmodelle, `DayRange` (Tagesgrenzen in lokaler Zeitzone, sommerzeitfest)
- `ui/` – Activities, ViewModel, Hauptbildschirm
- `ui/components/` – Karten, selbst gezeichnetes Liniendiagramm (Compose `Canvas`), Datumsleiste und Datumsdialog
- `ui/theme/` – Theme
- `util/` – Achsenskalierung, Formatierung, App-Namen der Datenquellen

### Weiteren Datentyp ergänzen

1. In `data/HealthMetric.kt` einen Eintrag mit Anzeigename, Einheit, Record-Klasse, Nachkommastellen und Lesefunktion anlegen (meist reicht `MetricReaders.instantSamples(...)` oder `MetricReaders.cumulative(...)`).
2. Die passende Berechtigung `android.permission.health.READ_…` im `AndroidManifest.xml` deklarieren.
3. Anzeigename und Einheit in `res/values/strings.xml` ergänzen.

## Bauen und testen

```bash
./gradlew assembleDebug          # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # JVM-Unit-Tests (Tagesgrenzen, Statistik, Achsenskalierung …)
./gradlew installDebug           # auf verbundenes Gerät/Emulator installieren
```

Alternativ das Projekt in Android Studio öffnen und *Run* ausführen. Gradle benötigt ein JDK 17 oder neuer; das in Android Studio enthaltene JBR genügt.

## Testdaten im Emulator

Ein frischer Emulator hat keine Gesundheitsdaten. Möglichkeiten:

- **Health Connect Toolbox** (Google-Testwerkzeug für Entwickler): Damit lassen sich Datensätze aller Typen manuell anlegen.
- Eine beliebige App, die nach Health Connect schreibt (z. B. eine Fitness-App), installieren und Daten eintragen.
- In den Health-Connect-Einstellungen unter *App-Berechtigungen* lässt sich prüfen, welche Berechtigungen HealthDataViewer hat.

Für Herzfrequenz mehrere Samples bzw. mehrere Gewichts- oder Blutdruckmessungen am selben Tag anlegen, damit das Diagramm erscheint.

## Versionen

### 1.2

- Schlafphasen als Hypnogramm (Wach, REM, Leicht, Tief) mit Dauer und Anteil je Phase; die Anteile ergeben zusammen genau 100 %
- Atemfrequenz als eigener Datentyp und als Verlauf während des Schlafs (neue Berechtigung „Atemfrequenz lesen“)
- Trainingsdetails: Abschnitte als Zeitleiste mit Zusammenfassung je Art und aufklappbarer Einzelliste; Runden mit Länge, Tempo bzw. Geschwindigkeit und Ø-Puls
- Nur Debug-Version: Startsymbol „HDV Datentypen“ prüft, welche Health-Connect-Datentypen auf dem Gerät Daten haben

### 1.1

- Trainingseinheiten aus Health Connect: Karte mit Sportart, Uhrzeit, Dauer und Quell-App
- Detailansicht pro Training: Distanz, Tempo bzw. Geschwindigkeit, Kalorien, Schritte, Pulsverlauf und Pulszonen (mit selbst eingegebenem Maximalpuls)
- Wochen- und Monatssummen der Trainingszeit
- GPS-Strecke ohne Kartenhintergrund mit Höhenprofil; Export als GPX an andere Apps
- Hinweis, wenn bei einem Outdoor-Training die Quell-App keine Strecke übergeben hat
- Kalender markiert Tage mit Training

### 1.0

- Tagesansicht für Schritte, Herzfrequenz, Ruhepuls, Gewicht, Blutdruck, Sauerstoffsättigung, Distanz, aktive Kalorien und Schlaf
- Kalender zur Datumsauswahl

## Datenschutz

Die App liest nur, schreibt nichts, speichert keine Gesundheitsdaten und hat keine Internetberechtigung. Die von Health Connect geforderte Datenschutzerklärung (`PermissionsRationaleActivity`) ist über den Berechtigungsdialog sowie über das Info-Symbol in der App erreichbar.
