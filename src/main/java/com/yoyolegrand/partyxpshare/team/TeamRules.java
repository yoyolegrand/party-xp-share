package com.yoyolegrand.partyxpshare.team;

import java.util.List;
import java.util.UUID;

/**
 * Pure team logic (no Minecraft classes), so it can be unit-tested.
 * Several sources can be active at once (FTB Teams, vanilla /team, built-in parties):
 * two players are teammates as soon as one source says so.
 */
public final class TeamRules {

    private TeamRules() {}

    /** How kills are filtered by team. */
    public enum Mode {
        /** Everybody who helped shares, no team check. */
        OFF,
        /** Only the reference player's teammates share; a player without a group shares with nobody. */
        TEAM_ONLY,
        /** The reference player has a group: like TEAM_ONLY. No group: like OFF. */
        AUTO
    }

    /** One source of teams. */
    public interface Source {
        /** True when the player is in a real group (FTB personal teams do not count). */
        boolean hasGroup(UUID player);

        /** True when both players are in the same group of this source. */
        boolean together(UUID a, UUID b);
    }

    public static boolean hasGroup(List<? extends Source> sources, UUID player) {
        if (player == null) return false;
        for (Source s : sources) if (s.hasGroup(player)) return true;
        return false;
    }

    public static boolean together(List<? extends Source> sources, UUID a, UUID b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;
        for (Source s : sources) if (s.together(a, b)) return true;
        return false;
    }

    /** True when only the reference player's teammates may share for this kill (or this orb). */
    public static boolean teamOnly(Mode mode, List<? extends Source> sources, UUID reference) {
        if (reference == null) return false;
        return switch (mode) {
            case OFF -> false;
            case TEAM_ONLY -> true;
            case AUTO -> hasGroup(sources, reference);
        };
    }
}
