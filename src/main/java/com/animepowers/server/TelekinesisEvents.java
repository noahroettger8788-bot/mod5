package com.animepowers.server;

import com.animepowers.AnimePowers;
import com.animepowers.power.TelekinesisPower;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-Events fuer Telekinesis: neue Zuschauer bekommen den Halte-Zustand, beim Serverstopp wird alles vergessen. */
@Mod.EventBusSubscriber(modid = AnimePowers.MOD_ID)
public final class TelekinesisEvents {
    private TelekinesisEvents() {
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer holder && event.getEntity() instanceof ServerPlayer viewer) {
            TelekinesisPower.sendHoldTo(viewer, holder);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        TelekinesisPower.clearAll();
    }
}
