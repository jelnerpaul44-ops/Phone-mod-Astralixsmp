# PhoneMod 1.0.1 · Schnittstelle für Paper

Der Fabric-Client verwendet den Plugin-Messaging-Kanal `phonemod:main`. Das Server-Plugin muss den Kanal für beide Richtungen registrieren, die Kontakte liefern und Nachrichten an die richtige Verbindung weiterleiten. Ein Server-Plugin ist in diesem Repository nicht enthalten.

## Gegenstand

Der Client öffnet das Handy bei Rechtsklick auf ein Item mit dem Byte-Wert `1` unter `minecraft:custom_data → PublicBukkitValues → phonemod:is_phone`. Das Modell verwendet einen Recovery Compass mit dem ersten Float-Wert `1001.0` in `minecraft:custom_model_data`. Die Modelldatei verwendet einen Schwellenwert. Andere Resourcepacks, die dasselbe Item überschreiben, können die Darstellung ändern.

## Format

Die Bytes folgen Java `DataOutputStream` und `DataInputStream`. Mehrbyte-Zahlen verwenden Big Endian. `UTF` steht für `writeUTF` mit Modified UTF-8 und dessen 2-Byte-Längenfeld. UUIDs sind Zeichenketten mit Bindestrichen. Der Payload selbst hat kein zusätzliches Längenpräfix.

| Richtung | Kopf der Typen 0x01 bis 0x04 |
| --- | --- |
| Client → Server | Typ (Byte), Ziel-UUID (UTF) |
| Server → Client | Typ (Byte), Absender-UUID (UTF), Absendername (UTF) |

| Typ | Nutzdaten nach dem Kopf |
| --- | --- |
| 0x01 | Nachricht (UTF) |
| 0x02 | Foto-ID (UTF), Index (int), Anzahl (int), Länge (int), JPEG-Teil (Bytes) |
| 0x03 | Signal (Byte) mit 0 für Anrufen, 1 für Annehmen oder 2 für Beenden bzw. Ablehnen |
| 0x04 | Länge (int), vollständiges JPEG (Bytes) |

**Kontaktliste 0x05** läuft ausschließlich vom Server zum Client. Auf den Typ (Byte) folgen die Anzahl (int, 0 bis 4096) und je Eintrag UUID (UTF) und Name (UTF). Der Client blendet die eigene UUID aus. Bei Änderungen schickt das Plugin die vollständige Liste neu.

## Grenzen und Verhalten

- Fotos haben 320 × 180 Pixel. Pro Foto sind höchstens 32 Teile zu je 16.384 Bytes vorgesehen. Die Foto-ID besteht aus acht kleingeschriebenen Hex-Zeichen. Die Indizes beginnen bei 0.
- Video überträgt einzelne JPEGs mit 160 × 90 Pixeln, jeweils unter 28.000 Bytes und bei 20 Client-Ticks pro Sekunde höchstens zehnmal pro Sekunde. Es gibt keinen Audiokanal.
- Der Server soll Absender und Namen aus der aktiven Verbindung ermitteln, Ziele und Berechtigungen prüfen und Datenmengen begrenzen. Videobilder gehören nur zu einer bestehenden Verbindung zwischen den zwei beteiligten Spielern.
- Signal 1 bestätigt ausschließlich den Anruf. Die lokale Bildfreigabe erfolgt separat. Beim Stoppen der Freigabe sendet der Client keine weiteren Frames. Das letzte Bild kann auf der Gegenseite bis zum Auflegen sichtbar bleiben.
- Das Protokoll enthält keine Zustellbestätigung und keine Anruf-ID. Bei einem Verbindungsabbruch sollte das Plugin den Partner mit Signal 2 informieren und die Kontakte aktualisieren.
