# Anime Powers (Minecraft 1.20.1, Forge 47.4.10) – Version 1.4.0

Fähigkeiten über ein **Power Wheel** wählen und mit einer Taste aktivieren. Aktuell spielbar: **Fire Wings**, **Rasengan** und **Telekinesis**
(Kamehameha folgt in einem späteren Update).

## Bedienung

| Taste (Standard) | Funktion |
|---|---|
| **R** (halten) | Power Wheel öffnen, Maus zu einem Segment bewegen, **loslassen = Power gewählt**. Kurzes Antippen: Rad bleibt offen, Segment **anklicken**. Esc schließt. |
| **G** | Gewählte Power an/aus (Fire Wings: Flügel an, nochmal drücken = aus, danach 3 s Cooldown. Rasengan: Kugel in der rechten Hand, nochmal drücken = abbrechen) |

| **V** | Nur mit aktiver **Telekinesis**: angepeilten Block greifen, erneut drücken = loslassen |

Alle Tasten sind in den Minecraft-Steuerungseinstellungen unter „Anime Powers“ änderbar.
Unten links zeigt ein HUD die gewählte Power, ihren Status (Bereit / Aktiv) und den Cooldown.
Ohne gewählte Power erscheint beim Drücken von G eine kurze Meldung. Die Auswahl wird mit dem Spieler gespeichert
(bleibt nach Neustart und Respawn erhalten). Fire Wings: Leertaste hoch, Shift runter, Strg = schneller.

### Rasengan

Power Wheel: Rasengan wählen, **G** drücken: der rechte Arm hebt sich nach vorn und in der Hand bildet sich eine kleine, leuchtende
Wirbelkugel (weißer Kern, blaue durchscheinende Hülle, viele feine Wirbellinien; für alle Spieler sichtbar, auch in der Ego-Ansicht). Die Kugel kommt ohne Partikel aus.
Der **nächste Nahkampf-Treffer** auf ein Lebewesen entlädt sie: 12 Schaden (6 Herzen), starker Rückstoß in Blickrichtung,
weiße Spiral- und Ring-Partikel, Sound. Es werden keine Blöcke zerstört und kein Feuer gelegt. Danach 8 s Cooldown.
Trifft man nicht, verschwindet die Kugel nach 10 s (Cooldown beginnt trotzdem). Erneutes **G**, Powerwechsel, Tod,
Server verlassen oder Zuschauermodus beenden sie sauber. Werte: Konstanten oben in `power/RasenganPower.java` (Schaden, Cooldown, Rückstoß). Optik anpassbar:
`client/RasenganRenderer.java` (Kugelgröße `RADIUS_WORLD`/`RADIUS_FIRST_PERSON`, Schichten, Pulsieren, Wackeln),
`client/RasenganLayer.java` (Position in der Hand), `client/RasenganFirstPerson.java` (Position in der Ego-Ansicht),
`client/RasenganPoseHandler.java` (Arm-Pose), `client/ClientRasenganState.java` (Drehgeschwindigkeit `SPIN_PER_TICK`, Summen-Lautstärke).
Die Textur `textures/entity/rasengan.png` wird von `tools/gen_rasengan_texture.py` erzeugt (Python, numpy, Pillow; optional).

### Fire Wings: Flug-Haltung

Solange die Flügel aktiv sind und der Spieler in der Luft fliegt, gibt es keine Lauf-Animation mehr: Beine gestreckt und zusammen, Arme locker
am (geneigten) Körper, dazu sanftes Schweben und die Körperneigung. Am Boden, im Wasser, mit Elytra, beim Schwimmen, Schleichen und Schlafen gilt Vanilla.
Code: `client/FlightPoseHandler.java` (Konstanten `HOVER_AMPLITUDE`, `HOVER_SPEED`, `PIVOT_Y`).

### Telekinesis

Power Wheel: Telekinesis wählen (lila), **G** drücken: Mehrere Blöcke in unterschiedlichen Abständen und Höhen schweben langsam rotierend um den Spieler
(leuchtende lila Hülle, wenige violette Partikel und kleine Steinbrocken; Aktivierungs- und Deaktivierungsanimation; für alle Spieler sichtbar).
Mit **V** wird der angepeilte Block (bis 24 Blöcke weit) aufgenommen: Er schwebt als leuchtende Kopie vor dem Spieler, folgt weich der Blickrichtung,
und **V** erneut lässt ihn los (er fliegt zurück zu seinem Ort und löst sich auf). **Die Welt wird nie verändert**: der echte Block bleibt stehen,
es gibt keine Entities. Nicht greifbar: Luft, Flüssigkeiten und Blöcke mit Block-Entity (Truhen, Schilder ...). Beim Wechsel der Power, Ausschalten, Tod und Logout verschwindet alles sauber.
Cooldown nach dem Ausschalten: 5 s (`TelekinesisPower.COOLDOWN_TICKS`, Reichweite `REACH`). Optik: `client/TelekinesisOrbit.java` (Anzahl, Abstände, Tempo),
`client/TelekinesisRenderer.java` (Größe, Hülle), `client/ClientTelekinesisState.java` (Halteabstand, Weichheit, Partikel).
Texturen: `tools/gen_telekinesis_textures.py`.

## Struktur

- `power/` Power-Basisklasse, Registry, `ModPowers` (hier werden Powers registriert), Fire Wings, Rasengan
- `capability/` dauerhaft gespeicherte Auswahl (Forge-Capability)
- `server/PowerManager` Auswahl, Aktivierung, Cooldowns, Sync (serverseitig)
- `network/` Pakete (`ActivatePowerPacket`, `SelectPowerPacket`, `PowerStatePacket`, `PowerSyncPacket`)
- `client/` Power Wheel, HUD, Tasten, Optik der Fire Wings, des Rasengan und der Telekinesis

Neue Power hinzufügen: siehe `ADDING_A_POWER.md`.

## JAR über GitHub bauen

1. Neues Repository auf GitHub erstellen.
2. Den **Inhalt** dieses Ordners hochladen (inkl. des versteckten Ordners `.github`).
3. Tab **Actions** öffnen: der Workflow "Build Anime Powers" startet automatisch (sonst: "Run workflow").
4. Wenn er grün ist: Workflow-Lauf anklicken, unten bei **Artifacts** `animepowers-jar` herunterladen.
5. ZIP entpacken: `animepowers-1.4.0.jar` in den `mods`-Ordner von Minecraft 1.20.1 mit Forge 47.4.10 legen.

## Lokal bauen

Java 17 und Gradle 8.1.1 installieren, dann: `gradle build`. Die JAR liegt in `build/libs/`.
