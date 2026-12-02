package com.yoyolegrand.partyxpshare.team;

import com.yoyolegrand.partyxpshare.Config;
import com.yoyolegrand.partyxpshare.compat.FtbTeamsCompat;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Entry point for every team question: gathers the team sources enabled in the config. */
public final class Teams {

    private static final Supplier<MinecraftServer> SERVER = ServerLifecycleHooks::getCurrentServer;
    public static final VanillaTeams VANILLA = new VanillaTeams(SERVER);
    public static final TeamRules.Source BUILT_IN = Parties.source(SERVER);

    private Teams() {}

    /** Team features on at all ([teams] enabled). */
    public static boolean enabled() {
        return Config.TEAMS_ENABLED.get();
    }

    /** Active sources, in a fresh list (empty when team features are off). */
    public static List<TeamRules.Source> sources() {
        List<TeamRules.Source> out = new ArrayList<>(3);
        if (!enabled()) return out;
        if (Config.USE_BUILT_IN.get()) out.add(BUILT_IN);
        if (Config.USE_FTB.get() && FtbTeamsCompat.isLoaded()) out.add(FtbTeamsCompat.INSTANCE);
        if (Config.USE_VANILLA.get()) out.add(VANILLA);
        return out;
    }

    public static boolean together(List<TeamRules.Source> sources, UUID a, UUID b) {
        return TeamRules.together(sources, a, b);
    }

    /** True when this kill / orb must stay inside the reference player's group. */
    public static boolean teamOnly(List<TeamRules.Source> sources, UUID reference) {
        return enabled() && TeamRules.teamOnly(Config.TEAM_MODE.get(), sources, reference);
    }
}
