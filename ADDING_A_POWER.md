# Neue Power hinzufügen (Beispiel: Kamehameha; ein echtes Vorbild ist `RasenganPower`)

1. **Klasse anlegen** `src/main/java/com/animepowers/power/KamehamehaPower.java`:
   ```java
   public final class KamehamehaPower extends Power {
       public KamehamehaPower() {
           super("kamehameha", 100 /* Cooldown in Ticks */, false /* false = Einmal-Aktion, true = Toggle */, 0x3AA8FF);
       }
       @Override
       public void onActivate(ServerPlayer player) {
           // Server-Logik: Schaden, Partikel, Sound ... (nur Server-/Common-Klassen importieren!)
       }
   }
   ```
   Bei Toggle-Powers zusätzlich `onDeactivate`, `onServerTick`, `preventsFallDamage` überschreiben.
   Weitere Hooks (alle nur Server, nur während die Toggle-Power aktiv ist):
   - `onAttackEntity(player, target)`: Spieler schlägt ein Lebewesen im Nahkampf. Rückgabe `true` = die Power übernimmt den Angriff
     (Vanilla-Angriff entfällt, kein doppelter Schaden), `false` = Vanilla läuft weiter. Beispiel: `RasenganPower`.
   - `PowerManager.endActive(player, reason)`: die Power beendet sich selbst (Cooldown und Sync laufen wie bei der Taste).
     Gründe: `DeactivationReason.COMPLETED` (Zweck erfüllt) oder `EXPIRED` (abgelaufen).
   - `PowerManager.getActiveTicks(player)`: wie lange die Power schon läuft (für Zeitlimits oder Aufladen).
2. **Registrieren** in `ModPowers.register()`: `PowerRegistry.register(new KamehamehaPower());`
   (vor den Platzhaltern; `PLACEHOLDER_COUNT` ggf. verkleinern oder auf 0 setzen; bei Rasengan 3 → 2, bei Telekinesis 2 → 1).
3. **Texte** in `de_de.json` und `en_us.json`: `"power.animepowers.kamehameha": "Kamehameha"`.
4. **Symbol** `src/main/resources/assets/animepowers/textures/gui/power/kamehameha.png` (32x32 PNG).
5. **Optik (nur nötig, wenn die Power etwas an Spielern zeigt):** Client-Klasse mit Animation schreiben und in
   `ClientSetup.onClientSetup` eine Zeile ergänzen: `ClientPowerVisuals.register(id, handler)`.
   Vorbild: `ClientRasenganState` (Zustand/Animation/Partikel), `RasenganLayer` (Render-Layer an der Hand, in `ClientSetup.onAddLayers`
   anmelden), `RasenganRenderer` (selbst gezeichnete Kugel) und `RasenganFirstPerson` (Ego-Ansicht).

Cooldown, Wheel-Segment, HUD, Speichern, Netzwerk-Sync und Wechsel-Logik sind automatisch dabei.

## Zusatztaste und eigene Pakete (Beispiel: Telekinesis)

Braucht eine Power eine zweite Taste: `KeyMapping` in `ClientSetup` anlegen und registrieren, in `ClientForgeEvents` mit `consumeClick()` auswerten
und ein leeres Client→Server-Paket senden (`TelekinesisGrabPacket`). Der Server prüft alles selbst (`PowerManager.getActivePower(player)`,
Raycast, Reichweite). Zusätzliche Zustände, die andere Spieler sehen müssen, als kleines Server→Client-Paket nur bei Änderung senden
(`TelekinesisHoldPacket`, an `TRACKING_ENTITY_AND_SELF`) und für neue Zuschauer bei `PlayerEvent.StartTracking` erneut schicken (`TelekinesisEvents`).
Neue Pakete in `ModNetwork.register()` eintragen und `PROTOCOL_VERSION` erhöhen.
