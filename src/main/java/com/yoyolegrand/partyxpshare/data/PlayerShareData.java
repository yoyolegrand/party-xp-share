package com.yoyolegrand.partyxpshare.data;

import com.yoyolegrand.partyxpshare.Config;
import com.yoyolegrand.partyxpshare.ShareMath;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player data saved with the world (data/partyxpshare_players.dat): sharing statistics and opt-out.
 * Only updated when XP is handed out, never every tick.
 */
public final class PlayerShareData extends SavedData {

    private static final String NAME = "partyxpshare_players";
    /** Partners kept per player (the smallest is dropped beyond that). */
    public static final int MAX_PARTNERS = 20;

    public static final class Entry {
        public long received;
        public long given;
        public long sharedKills;
        public boolean optedOut;
        public final Map<UUID, Long> partners = new HashMap<>();

        boolean isEmpty() {
            return received == 0 && given == 0 && sharedKills == 0 && !optedOut && partners.isEmpty();
        }
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public static PlayerShareData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(PlayerShareData::load, PlayerShareData::new, NAME);
    }

    /** True when the player opted out and opting out is allowed. */
    public static boolean optedOut(MinecraftServer server, UUID player) {
        if (server == null || player == null || !Config.ALLOW_OPT_OUT.get()) return false;
        Entry e = get(server).entries.get(player);
        return e != null && e.optedOut;
    }

    public Entry entry(UUID player) {
        return entries.get(player);
    }

    private Entry edit(UUID player) {
        setDirty();
        return entries.computeIfAbsent(player, k -> new Entry());
    }

    public void setOptOut(UUID player, boolean out) {
        edit(player).optedOut = out;
    }

    /** One shared kill: who received what, and who the killer was (may be null). */
    public void recordKill(UUID killer, List<ShareMath.Share> shares) {
        List<ShareMath.Share> got = new ArrayList<>();
        for (ShareMath.Share s : shares) if (s.xp() > 0) got.add(s);
        if (got.isEmpty()) return;
        long givenAway = 0;
        for (ShareMath.Share s : got) {
            Entry e = edit(s.id());
            e.received += s.xp();
            e.sharedKills++;
            if (!s.id().equals(killer)) givenAway += s.xp();
            for (ShareMath.Share other : got) {
                if (!other.id().equals(s.id())) addPartner(e, other.id(), other.xp());
            }
        }
        if (killer != null && givenAway > 0) edit(killer).given += givenAway;
    }

    /** XP received from orb sharing. */
    public void recordOrb(UUID receiver, int xp) {
        if (xp > 0) edit(receiver).received += xp;
    }

    static void addPartner(Entry e, UUID partner, long xp) {
        e.partners.merge(partner, xp, Long::sum);
        if (e.partners.size() > MAX_PARTNERS) {
            UUID smallest = null;
            for (var p : e.partners.entrySet()) {
                if (p.getKey().equals(partner)) continue;
                if (smallest == null || p.getValue() < e.partners.get(smallest)) smallest = p.getKey();
            }
            if (smallest != null) e.partners.remove(smallest);
        }
    }

    /** The 3 partners with the most XP exchanged. */
    public static List<Map.Entry<UUID, Long>> top3(Entry e) {
        List<Map.Entry<UUID, Long>> list = new ArrayList<>(e.partners.entrySet());
        list.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        return list.subList(0, Math.min(3, list.size()));
    }

    /** Clears the statistics (opt-out is kept). Null = everybody. */
    public void reset(UUID player) {
        for (var it = entries.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            if (player != null && !en.getKey().equals(player)) continue;
            Entry e = en.getValue();
            e.received = e.given = e.sharedKills = 0;
            e.partners.clear();
            if (e.isEmpty()) it.remove();
        }
        setDirty();
    }

    private static PlayerShareData load(CompoundTag tag) {
        PlayerShareData data = new PlayerShareData();
        CompoundTag players = tag.getCompound("players");
        for (String key : players.getAllKeys()) {
            try {
                CompoundTag c = players.getCompound(key);
                Entry e = new Entry();
                e.received = c.getLong("received");
                e.given = c.getLong("given");
                e.sharedKills = c.getLong("kills");
                e.optedOut = c.getBoolean("optOut");
                CompoundTag partners = c.getCompound("partners");
                for (String p : partners.getAllKeys()) e.partners.put(UUID.fromString(p), partners.getLong(p));
                data.entries.put(UUID.fromString(key), e);
            } catch (IllegalArgumentException ignored) {
                // bad UUID: skipped
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag players = new CompoundTag();
        for (var en : entries.entrySet()) {
            Entry e = en.getValue();
            CompoundTag c = new CompoundTag();
            c.putLong("received", e.received);
            c.putLong("given", e.given);
            c.putLong("kills", e.sharedKills);
            c.putBoolean("optOut", e.optedOut);
            CompoundTag partners = new CompoundTag();
            for (var p : e.partners.entrySet()) partners.putLong(p.getKey().toString(), p.getValue());
            c.put("partners", partners);
            players.put(en.getKey().toString(), c);
        }
        tag.put("players", players);
        return tag;
    }

}
