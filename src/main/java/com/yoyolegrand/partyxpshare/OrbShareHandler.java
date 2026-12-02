package com.yoyolegrand.partyxpshare;

import com.yoyolegrand.partyxpshare.data.PlayerShareData;
import com.yoyolegrand.partyxpshare.team.TeamRules;
import com.yoyolegrand.partyxpshare.team.Teams;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Orb sharing: a picked-up orb is shared with nearby players.
 * SPLIT lowers the orb's value for this pickup only (restored at the end of the tick, so stacked orbs stay correct).
 */
public final class OrbShareHandler {

    private static final Random RNG = new Random();
    /** Orbs whose value was lowered this tick -> original value. */
    private static final Map<ExperienceOrb, Integer> PENDING = new IdentityHashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPickup(PlayerXpEvent.PickupXp event) {
        if (!Config.ENABLED.get() || !Config.ORB_ENABLED.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer picker) || !XpUtil.canReceive(picker)) return;
        ExperienceOrb orb = event.getOrb();
        if (orb.getPersistentData().getBoolean(XpUtil.SHARED_TAG)) return;
        var server = picker.getServer();
        if (PlayerShareData.optedOut(server, picker.getUUID())) return;

        int value = PENDING.getOrDefault(orb, orb.value);
        if (value <= 0) return;

        List<ServerPlayer> others = XpUtil.playersNear(picker, Config.ORB_RADIUS.get());
        others.remove(picker);
        others.removeIf(p -> PlayerShareData.optedOut(server, p.getUUID()));
        List<TeamRules.Source> sources = Teams.sources();
        if (Teams.teamOnly(sources, picker.getUUID())) others.removeIf(p -> !Teams.together(sources, picker.getUUID(), p.getUUID()));
        if (others.isEmpty()) return;

        if (Config.ORB_MODE.get() == Config.OrbMode.SPLIT) {
            double each = (double) value / (others.size() + 1);
            for (ServerPlayer p : others) give(p, ShareMath.randomRound(each, RNG));
            PENDING.putIfAbsent(orb, value);
            orb.value = ShareMath.randomRound(each, RNG);   // the picker's part goes through the vanilla pickup (Mending included)
        } else {
            double each = value * Config.ORB_BONUS.get() / 100.0;
            for (ServerPlayer p : others) give(p, ShareMath.randomRound(each, RNG));
        }
    }

    private static void give(ServerPlayer p, int xp) {
        if (xp <= 0) return;
        XpUtil.giveWithMending(p, xp);
        if (p.getServer() != null) PlayerShareData.get(p.getServer()).recordOrb(p.getUUID(), xp);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        PENDING.forEach((orb, original) -> {
            if (!orb.isRemoved()) orb.value = original;
        });
        PENDING.clear();
    }
}
