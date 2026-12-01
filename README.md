# GitLab Merge Request Counter (IntelliJ Platform Plugin)

Ein schlankes und sicheres IntelliJ Platform Plugin (für IntelliJ IDEA, WebStorm, PyCharm, PhpStorm, GoLand etc.), das die Anzahl deiner offenen GitLab Merge Requests direkt in der Statusleiste anzeigt.

---

## Funktionen

- **Statusleisten-Ampel & Zähler:**
  - 🟢 **Grün:** 0 offene Merge Requests
  - 🟡 **Gelb:** 1 bis 3 offene Merge Requests
  - 🔴 **Rot:** Mehr als 3 offene Merge Requests
- **Sichere Token-Speicherung:** Der GitLab Personal Access Token wird über IntelliJ `PasswordSafe` verschlüsselt im Betriebssystem-Schlüsselbund (macOS Keychain, Windows Credential Manager, KeePass) gespeichert.
- **Interaktives Popup:** Klick auf den Zähler in der Statusleiste öffnet ein Dropdown mit den offenen Merge Requests (Projekt, Titel, Draft-Kennzeichnung, Autor, Zeit und Direktlink zu GitLab).
- **GitLab-Filter konfigurierbar:**
  - Zugewiesene MRs (*Assigned*)
  - Als Reviewer eingetragene MRs (*Reviewer*)
  - Optional: Eigene erstellte MRs (*Author*)
  - Optional: Bereits selbst genehmigte MRs ausblenden (*Approved*)
  - Optional: Drafts / WIP ausblenden (*Drafts*)
- **Automatisches Polling & Test-Button:** Konfigurierbares Intervall (z.B. alle 2 Minuten) sowie ein "Verbindung testen"-Button in den Einstellungen.

---

## Projektstruktur

```
intellij-plugin/
├── build.gradle.kts                      # Gradle Build-Konfiguration (IntelliJ Platform Gradle Plugin)
├── settings.gradle.kts                   # Gradle Projektname
├── gradle.properties                     # Versionen & Build-Bereiche
├── src/
│   └── main/
│       ├── resources/
│       │   └── META-INF/
│       │       └── plugin.xml            # Plugin-Deklaration, Extensions & Services
│       └── kotlin/com/gitlab/mr/counter/
│           ├── model/
│           │   └── GitlabModels.kt       # Datentypen für GitLab User, MRs, Filter
│           ├── service/
│           │   ├── GitlabApiService.kt   # HTTP REST-Client für GitLab v4 API
│           │   └── GitlabPollingService.kt # Hintergrund-Scheduler für periodische Abfragen
│           ├── settings/
│           │   ├── GitlabSettingsState.kt # Persistente Einstellungen & PasswordSafe
│           │   └── GitlabSettingsConfigurable.kt # Settings UI (Tools -> GitLab MR Counter)
│           └── ui/
│               ├── GitlabStatusBarWidgetFactory.kt # Factory für Statusleiste
│               ├── GitlabStatusBarWidget.kt        # Custom Statusleisten-Widget mit Ampel
│               └── GitlabMrPopup.kt                # JBPopup für die MR-Listenansicht
└── README.md                             # Dokumentation
```

---

## Bauen & Ausführen

### Voraussetzungen
- JDK 21 oder neuer
- Gradle (wird bei Verwendung des Gradle Wrappers automatisch bezogen)

### In einer Test-IDE starten
```bash
./gradlew runIde
```
(Unter Windows in PowerShell: `.\gradlew.bat runIde`)

### Plugin-Zip für die Installation bauen
```bash
./gradlew buildPlugin
```
Die fertige ZIP-Datei liegt danach unter `build/distributions/gitlab-mr-counter-intellij-1.1.0.zip` und kann in IntelliJ über **Settings -> Plugins -> ⚙️ -> Install Plugin from Disk...** installiert werden.

---

## Konfiguration in IntelliJ IDEA

1. Öffne **Settings / Preferences** (`Ctrl+Alt+S` bzw. `Cmd+,`).
2. Navigiere zu **Tools &rarr; GitLab MR Counter**.
3. Gib deine **GitLab Instanz URL** ein (z.B. `https://gitlab.com` oder Firmen-GitLab).
4. Erstelle in GitLab einen Token unter **Preferences &rarr; Access Tokens** mit Scope `read_api` (oder `api`) und füge ihn ein.
5. Klicke auf **Verbindung testen** und anschliessend auf **Apply / OK**.
