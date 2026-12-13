# PhoneMod · Pixel 7 Pro

Ein Handy für Minecraft Java 1.21.11 mit Textnachrichten, Selfies aus dem Spiel, HUD-Benachrichtigungen und optionaler Liveübertragung des Spielbilds.

**Dieses Projekt enthält den Fabric-Client.** Für Kontakte, Zustellung und Anrufe brauchst du ein separates, kompatibles Server-Plugin. Das [Netzwerkprotokoll](docs/PROTOCOL.md) beschreibt die Schnittstelle für Paper.

## Installation

1. Starte Minecraft Java 1.21.11 mit [Fabric Loader](https://fabricmc.net/use/installer/) und Java 21.
2. Lege [Fabric API für 1.21.11](https://modrinth.com/mod/fabric-api) und `phonemod-1.0.1.jar` in den Ordner `mods` deiner Minecraft-Instanz. Entferne vorher ältere PhoneMod-Versionen.
3. Verbinde dich mit dem Server und klicke mit dem vom Plugin vergebenen Handy in der Hand rechts in die Luft.

Zum Testen von Modell und Oberfläche in einer Welt mit Befehlen kannst du dir das Handy selbst geben.

```mcfunction
/give @s minecraft:recovery_compass[minecraft:custom_data={PublicBukkitValues:{"phonemod:is_phone":1b}},minecraft:custom_model_data={floats:[1001.0f]}] 1
```

Der Befehl erzeugt nur das Item. Ohne Kontakte erscheint der Test-Chat mit dir selbst. Eine lokal angezeigte Nachricht ist keine Zustellbestätigung.

## Bedienung

| Aktion | Schritte |
| --- | --- |
| Nachricht senden | **Messages** → Kontakt auswählen → Nachricht schreiben → **->** |
| Foto versenden | **Kamera** → Kontakt auswählen → Namen prüfen → **Aufnehmen und senden** |
| Selfie aus dem Chat | **Selfie** → Empfänger prüfen → **Aufnehmen und senden** |
| Anrufen | Kontakt öffnen und **Meet** auswählen |
| Spielbild freigeben | Im verbundenen Anruf **Spielbild teilen** auswählen. Jede Seite entscheidet separat. |
| Übertragung stoppen | **Übertragung stoppen**, Handy schließen oder **Auflegen**. Beim Schließen bleibt der Anruf bestehen, das Teilen endet. |

Wenn die Tasten unten abgeschnitten sind, reduziere die GUI-Größe in den Minecraft-Grafikeinstellungen. Die Oberfläche benötigt 352 Pixel Höhe nach GUI-Skalierung.

## Was wird übertragen?

Die Kamera verwendet das Minecraft-Spielbild. Chat, HUD und eingeblendete Menüs können sichtbar sein. Die Mod greift weder auf eine Webcam noch auf ein Mikrofon zu. Sie verbindet sich mit keinem externen Video- oder Nachrichtendienst.

Fotos und Nachrichten gehen über den Spielserver. Die Mod bietet keine Ende-zu-Ende-Verschlüsselung. Der Server kann Inhalte lesen, speichern und weiterleiten. Verwende die Funktionen nur auf Servern, denen du vertraust. Beim Trennen leert der Client die Kontakt- und Chatlisten und widerruft die Videofreigabe. Bereits versandte Inhalte bleiben beim Empfänger möglicherweise erhalten.

## Aus dem Quellcode bauen

Benötigt werden ein **JDK 21** und beim ersten Build eine Internetverbindung. Der Gradle-Wrapper ist enthalten. Öffne das Projektverzeichnis mit `build.gradle` im Terminal.

**Windows PowerShell**

```powershell
.\gradlew.bat clean build
```

**Linux und macOS**

```sh
bash ./gradlew clean build
```

Die installierbare JAR liegt in `build/libs/`. Die Datei mit der Endung `-sources.jar` enthält den Quellcode. In IntelliJ IDEA kannst du das Verzeichnis als Gradle-Projekt öffnen, JDK 21 für Gradle auswählen und `runClient` starten.

| Komponente | Build-Version |
| --- | --- |
| Minecraft Java | 1.21.11 |
| Fabric Loader | 0.18.4 |
| Fabric API | 0.141.3+1.21.11 |
| Yarn | 1.21.11+build.4 |
| Fabric Loom | 1.14.10 |
| Gradle | 9.2.0 |

Der Build prüft die Anrufzustände und Freigaben automatisch. GitHub Actions baut das Projekt bei Pushes und Pull Requests und speichert die Mod als Build-Artefakt. Es erfolgt keine automatische Veröffentlichung.

## Mitmachen

- [Beiträge und manuelle Tests](CONTRIBUTING.md)
- [Sicherheitsprobleme vertraulich melden](SECURITY.md)
- [Änderungen](CHANGELOG.md)
- [Schnittstelle zum Server](docs/PROTOCOL.md)

## Lizenz

Der projektspezifische Code und die eigenen Ressourcen stehen unter der [MIT-Lizenz](LICENSE). Für den Gradle-Wrapper gelten die [Apache-Lizenz 2.0](gradle/licenses/Apache-2.0.txt) und die [Gradle-Hinweise](gradle/licenses/NOTICE.txt). Minecraft und die beim Build bezogenen Abhängigkeiten unterliegen ihren eigenen Lizenzen.

Inoffizielles Community-Projekt. Es besteht keine Verbindung zu Mojang, Microsoft oder Google. Produktnamen dienen der Beschreibung.
