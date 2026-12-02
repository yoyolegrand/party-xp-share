package com.yoyolegrand.partyxpshare;

import com.yoyolegrand.partyxpshare.ShareMath.*;
import com.yoyolegrand.partyxpshare.team.TeamRules;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/** 1.3 : sources d'équipe, modes AUTO / TEAM_ONLY / OFF, préréglages, opt-out, priorité horde > boss > global. */
public class TeamsAndRulesTest {

    static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3), D = new UUID(0, 4);

    /** Fausse source : une liste de groupes (un joueur seul dans son groupe n'a pas de groupe). */
    static TeamRules.Source source(Set<UUID>... groups) {
        return new TeamRules.Source() {
            Set<UUID> groupOf(UUID p) {
                for (Set<UUID> g : groups) if (g.contains(p)) return g;
                return null;
            }
            @Override public boolean hasGroup(UUID p) {
                Set<UUID> g = groupOf(p);
                return g != null && g.size() > 1;
            }
            @Override public boolean together(UUID a, UUID b) {
                Set<UUID> g = groupOf(a);
                return g != null && g.contains(b);
            }
        };
    }

    static final TeamRules.Source BUILT_IN = source(Set.of(A, B));   // groupe intégré A + B
    static final TeamRules.Source VANILLA = source(Set.of(C, D));    // /team C + D
    static final TeamRules.Source FTB = source(Set.of(A, C));        // équipe FTB A + C

    @Test public void eachSource_alone() {
        assertTrue(TeamRules.together(List.of(BUILT_IN), A, B));
        assertFalse(TeamRules.together(List.of(BUILT_IN), A, C));
        assertTrue(TeamRules.together(List.of(VANILLA), C, D));
        assertTrue(TeamRules.together(List.of(FTB), A, C));
        assertFalse(TeamRules.hasGroup(List.of(VANILLA), A));
    }

    @Test public void mixedSources_anySourceIsEnough() {
        var all = List.of(BUILT_IN, VANILLA, FTB);
        assertTrue(TeamRules.together(all, A, B));    // groupe intégré
        assertTrue(TeamRules.together(all, A, C));    // FTB
        assertTrue(TeamRules.together(all, C, D));    // vanilla
        assertFalse(TeamRules.together(all, B, D));   // aucune source commune
        assertTrue(TeamRules.together(all, B, B));    // soi-même
        assertTrue(TeamRules.hasGroup(all, D));
    }

    @Test public void disabledSource_isIgnored() {
        // vanilla désactivée : C et D ne sont plus coéquipiers
        assertFalse(TeamRules.together(List.of(BUILT_IN, FTB), C, D));
    }

    @Test public void soloGroup_isNotAGroup() {
        TeamRules.Source solo = source(Set.of(A));
        assertFalse(TeamRules.hasGroup(List.of(solo), A));
    }

    @Test public void modes() {
        var src = List.of(BUILT_IN);
        assertFalse(TeamRules.teamOnly(TeamRules.Mode.OFF, src, A));
        assertTrue(TeamRules.teamOnly(TeamRules.Mode.TEAM_ONLY, src, A));
        assertTrue(TeamRules.teamOnly(TeamRules.Mode.TEAM_ONLY, src, C));   // strict : même sans groupe
        assertTrue(TeamRules.teamOnly(TeamRules.Mode.AUTO, src, A));        // A a un groupe
        assertFalse(TeamRules.teamOnly(TeamRules.Mode.AUTO, src, C));       // C n'en a pas : tout le monde
        assertFalse(TeamRules.teamOnly(TeamRules.Mode.AUTO, src, null));
    }

    @Test public void auto_withGroup_strangerIgnored_withoutGroup_everyoneShares() {
        var src = List.of(BUILT_IN);
        Settings st = new Settings(Mode.DAMAGE, 30, 5, 0, 50, 0);
        // A (groupe A+B) tue, C (sans groupe) a aussi frappé : seuls A et B partagent
        var p = List.of(new Participant(A, 50, true), new Participant(B, 25, false), new Participant(C, 25, false));
        UUID ref = ShareMath.teamReference(p, A);
        var kept = TeamRules.teamOnly(TeamRules.Mode.AUTO, src, ref)
                ? ShareMath.sameTeamOnly(p, ref, (x, y) -> TeamRules.together(src, x, y)) : p;
        assertEquals(2, kept.size());
        // C tue sans groupe : tout le monde partage
        var p2 = List.of(new Participant(C, 50, true), new Participant(A, 50, false));
        assertFalse(TeamRules.teamOnly(TeamRules.Mode.AUTO, src, ShareMath.teamReference(p2, C)));
        assertNotNull(ShareMath.compute(100, p2, List.of(), st, new Random(1)));
    }

    @Test public void optedOut_excludedFromShareAndDamage() {
        Settings st = new Settings(Mode.DAMAGE, 30, 5, 0, 50, 0);
        var p = List.of(new Participant(A, 25, true), new Participant(B, 25, false), new Participant(C, 50, false));
        var kept = ShareMath.withoutOptedOut(p, id -> id.equals(C));
        var r = ShareMath.compute(100, kept, List.of(), st, new Random(1));
        Map<UUID, Integer> m = new HashMap<>();
        for (Share s : r) m.put(s.id(), s.xp());
        assertEquals(50, (int) m.get(A));   // les dégâts de C ne comptent plus
        assertEquals(50, (int) m.get(B));
        assertNull(m.get(C));
    }

    @Test public void rulesPriority() {
        assertEquals(Rules.GLOBAL, ShareMath.pickRules(false, false, false));
        assertEquals(Rules.BOSS, ShareMath.pickRules(false, true, false));
        assertEquals(Rules.HORDE, ShareMath.pickRules(true, false, false));
        assertEquals(Rules.HORDE, ShareMath.pickRules(true, true, false));   // horde > boss
        assertEquals(Rules.BOSS, ShareMath.pickRules(true, true, true));     // overrideWaveSurvivor
    }

    @Test public void presets_values() {
        var casual = Presets.values("casual");
        assertEquals("equal", casual.get("mode"));
        assertEquals("0", casual.get("minContribution"));
        assertEquals("10", casual.get("groupBonus"));
        assertEquals("50", casual.get("groupBonusMax"));
        assertEquals("true", casual.get("orbSharing"));
        assertEquals("split", casual.get("orbMode"));
        assertEquals("true", casual.get("teammates"));
        assertEquals("48", casual.get("radius"));
        var comp = Presets.values("competitive");
        assertEquals("damage", comp.get("mode"));
        assertEquals("10", comp.get("minContribution"));
        assertEquals("24", comp.get("radius"));
        assertEquals("false", comp.get("teammates"));
        assertEquals("false", comp.get("orbSharing"));
        assertEquals("0", comp.get("groupBonus"));
        assertNull(Presets.values("fair"));   // fair = valeurs par défaut de la config
    }

    @Test public void presets_onlyTouchAllowedKeys() {
        for (String n : List.of("casual", "competitive")) {
            for (String key : Presets.values(n).keySet()) assertTrue(n + " " + key, Presets.KEYS.contains(key));
        }
        assertFalse(Presets.KEYS.contains("language"));
        assertFalse(Presets.KEYS.contains("ws"));
        assertFalse(Presets.KEYS.contains("bossMode"));
    }
}
