package com.yoyolegrand.partyxpshare.compat;

import com.yoyolegrand.partyxpshare.PartyXpShare;
import com.yoyolegrand.partyxpshare.team.TeamRules;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

/**
 * Soft dependency on FTB Teams: no compile-time link, the API is reached by reflection
 * (FTBTeamsAPI.api().getManager()...), so Party XP Share runs fine without it.
 * Only party teams count as a group: the personal team FTB gives every player is ignored.
 */
public final class FtbTeamsCompat implements TeamRules.Source {

    public static final FtbTeamsCompat INSTANCE = new FtbTeamsCompat();

    private static boolean loaded;
    private static Method api, isManagerLoaded, getManager, sameTeam, teamFor, isParty, teamName;

    private FtbTeamsCompat() {}

    public static void init() {
        loaded = false;
        if (!ModList.get().isLoaded("ftbteams")) return;
        try {
            Class<?> apiClass = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
            Class<?> apiInterface = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API");
            Class<?> manager = Class.forName("dev.ftb.mods.ftbteams.api.TeamManager");
            Class<?> team = Class.forName("dev.ftb.mods.ftbteams.api.Team");
            api = apiClass.getMethod("api");
            isManagerLoaded = apiInterface.getMethod("isManagerLoaded");
            getManager = apiInterface.getMethod("getManager");
            sameTeam = manager.getMethod("arePlayersInSameTeam", UUID.class, UUID.class);
            teamFor = manager.getMethod("getTeamForPlayerID", UUID.class);
            isParty = team.getMethod("isPartyTeam");
            teamName = team.getMethod("getName");
            loaded = true;
            PartyXpShare.LOGGER.info("FTB Teams detected: team sharing available");
        } catch (Throwable t) {
            PartyXpShare.LOGGER.warn("FTB Teams detected but its API could not be found, FTB teams ignored: {}", t.toString());
        }
    }

    public static boolean isLoaded() {
        return loaded;
    }

    private static Object manager() throws Exception {
        Object instance = api.invoke(null);
        if (!(boolean) isManagerLoaded.invoke(instance)) return null;   // server not ready yet
        return getManager.invoke(instance);
    }

    /** The player's FTB party team, or null (no party, personal team, API problem). */
    private static Object party(UUID player) {
        if (!loaded || player == null) return null;
        try {
            Object m = manager();
            if (m == null) return null;
            Optional<?> t = (Optional<?>) teamFor.invoke(m, player);
            return t.isPresent() && (boolean) isParty.invoke(t.get()) ? t.get() : null;
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }

    /** Name of the player's FTB party, or null. */
    public static String partyName(UUID player) {
        Object t = party(player);
        if (t == null) return null;
        try {
            return ((Component) teamName.invoke(t)).getString();
        } catch (Throwable e) {
            return "?";
        }
    }

    @Override
    public boolean hasGroup(UUID player) {
        return party(player) != null;
    }

    @Override
    public boolean together(UUID a, UUID b) {
        if (!loaded || party(a) == null) return false;
        try {
            Object m = manager();
            return m != null && (boolean) sameTeam.invoke(m, a, b);
        } catch (Throwable t) {
            fail(t);
            return false;
        }
    }

    private static void fail(Throwable t) {
        loaded = false;   // API changed: FTB teams ignored from now on
        PartyXpShare.LOGGER.warn("FTB Teams API call failed, FTB teams ignored from now on: {}", t.toString());
    }
}
