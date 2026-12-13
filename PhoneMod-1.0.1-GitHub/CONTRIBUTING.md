# Mitentwickeln

Erstelle einen Fork und einen eigenen Branch. Beschreibe im Pull Request die Änderung und die durchgeführten Tests. Bitte verwende nur Code und Ressourcen, die unter MIT veröffentlicht werden dürfen.

## Lokal prüfen

1. Öffne das Projekt mit JDK 21 und führe den [Build](README.md#aus-dem-quellcode-bauen) aus.
2. Die Aufgabe `checkConsent` prüft die Anruflogik ohne Spielstart. Für einen Einzeltest verwende unter Windows `.\gradlew.bat checkConsent`, auf Linux und macOS `bash ./gradlew checkConsent`.
3. Prüfe Modell und Oberfläche mit `runClient` und dem Gegenstand aus der README. Für Netzwerktests werden zwei Clients und ein kompatibles Server-Plugin benötigt.

## Manuelle Prüfliste

- Der normale Recovery Compass bleibt erkennbar. Das markierte Handy öffnet sich per Rechtsklick.
- Kamera öffnen und abbrechen. Es darf kein Bild gesendet werden.
- Kontakt wählen, Empfänger prüfen und Aufnahme bestätigen. Nur der gewählte Kontakt soll das Foto erhalten.
- Anruf annehmen. Auf beiden Seiten bleibt die eigene Übertragung aus.
- Auf einer Seite das Spielbild teilen und stoppen. Handy schließen und wieder öffnen. Die Übertragung muss aus bleiben.
- Während der Freigabe die Verbindung trennen und neu verbinden. Prüfe, dass weder alte Chats noch eine aktive Freigabe übernommen wurden.

Halte [Protokolldokumentation](docs/PROTOCOL.md) und [Änderungsliste](CHANGELOG.md) aktuell. Füge keine Spiel-JARs, eigenen Spielstände, privaten Chats, Zugangsdaten oder lokalen Konfigurationsdateien hinzu.
