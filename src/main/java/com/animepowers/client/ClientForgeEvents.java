package com.animepowers.client;

import com.animepowers.AnimePowers;
import com.animepowers.network.ActivatePowerPacket;
import com.animepowers.network.ModNetwork;
import com.animepowers.network.TelekinesisGrabPacket;
import com.animepowers.power.ModPowers;
import com.animepowers.power.Power;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-Events auf dem Forge-Event-Bus: Tastendruck, Animations-Tick, Aufraeumen. */
@Mod.EventBusSubscriber(modid = AnimePowers.MOD_ID, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private ClientForgeEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();

        // Aktivierungstaste: der Server entscheidet anhand der bei ihm gespeicherten Auswahl
        while (ClientSetup.ACTIVATE_POWER_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                ModNetwork.CHANNEL.sendToServer(new ActivatePowerPacket());
            }
        }

        // Telekinesis: Block aufnehmen / loslassen (der Server prueft alles, auch ob Telekinesis wirklich aktiv ist)
        while (ClientSetup.TELEKINESIS_GRAB_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                Power active = ClientPowerState.getActivePower(mc.player.getUUID());
                if (active != null && active.getId().equals(ModPowers.TELEKINESIS_ID)) {
                    ModNetwork.CHANNEL.sendToServer(new TelekinesisGrabPacket());
                } else {
                    mc.player.displayClientMessage(Component.translatable("message.animepowers.telekinesis.not_active"), true);
                }
            }
        }

        // Power Wheel oeffnen
        while (ClientSetup.POWER_WHEEL_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new PowerWheelScreen());
            }
        }

        if (!mc.isPaused()) {
            ClientPowerState.tick();
            ClientWingsState.tick(mc);
            ClientRasenganState.tick(mc);
            ClientTelekinesisState.tick(mc);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientWingsState.clear();
        ClientRasenganState.clear();
        ClientTelekinesisState.clear();
        ClientPowerState.clear();
    }
}
