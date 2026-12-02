package com.yoyolegrand.partyxpshare.team;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;

import java.util.UUID;
import java.util.function.Supplier;

/** Vanilla scoreboard teams (/team). Only online players are resolved, which is all the sharing needs. */
public final class VanillaTeams implements TeamRules.Source {

    private final Supplier<MinecraftServer> server;

    public VanillaTeams(Supplier<MinecraftServer> server) {
        this.server = server;
    }

    private PlayerTeam team(UUID id) {
        MinecraftServer s = server.get();
        if (s == null) return null;
        ServerPlayer p = s.getPlayerList().getPlayer(id);
        return p == null ? null : s.getScoreboard().getPlayersTeam(p.getScoreboardName());
    }

    /** Name of the player's team, or null. */
    public String teamName(UUID id) {
        PlayerTeam t = team(id);
        return t == null ? null : t.getName();
    }

    @Override
    public boolean hasGroup(UUID player) {
        return team(player) != null;
    }

    @Override
    public boolean together(UUID a, UUID b) {
        PlayerTeam ta = team(a);
        return ta != null && ta == team(b);
    }
}
