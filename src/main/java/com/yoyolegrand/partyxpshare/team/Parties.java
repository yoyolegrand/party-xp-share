package com.yoyolegrand.partyxpshare.team;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Built-in Party XP Share parties, saved with the world (overworld data: data/partyxpshare_parties.dat).
 * Invitations are kept in memory only (they expire after a few seconds anyway).
 */
public final class Parties extends SavedData implements TeamRules.Source {

    private static final String NAME = "partyxpshare_parties";

    public static final class Party {
        public final UUID id;
        public String name;
        /** First member = leader. */
        public final List<UUID> members = new ArrayList<>();

        Party(UUID id, String name) {
            this.id = id;
            this.name = name;
        }

        public UUID leader() {
            return members.isEmpty() ? null : members.get(0);
        }
    }

    public record Invite(UUID partyId, UUID inviter, long expiresAt) {}

    private final Map<UUID, Party> parties = new LinkedHashMap<>();
    private final Map<UUID, UUID> byPlayer = new HashMap<>();
    private static final Map<UUID, Invite> INVITES = new HashMap<>();

    // ─── access ───

    public static Parties get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Parties::load, Parties::new, NAME);
    }

    /** Source view that looks the data up lazily (null server = no parties). */
    public static TeamRules.Source source(Supplier<MinecraftServer> server) {
        return new TeamRules.Source() {
            @Override public boolean hasGroup(UUID p) {
                MinecraftServer s = server.get();
                return s != null && get(s).hasGroup(p);
            }
            @Override public boolean together(UUID a, UUID b) {
                MinecraftServer s = server.get();
                return s != null && get(s).together(a, b);
            }
        };
    }

    public Party partyOf(UUID player) {
        UUID id = byPlayer.get(player);
        return id == null ? null : parties.get(id);
    }

    @Override
    public boolean hasGroup(UUID player) {
        Party p = partyOf(player);
        return p != null && p.members.size() > 1;   // alone in a party = no one to share with
    }

    @Override
    public boolean together(UUID a, UUID b) {
        UUID pa = byPlayer.get(a);
        return pa != null && pa.equals(byPlayer.get(b));
    }

    // ─── changes ───

    public Party create(UUID leader, String name) {
        Party p = new Party(UUID.randomUUID(), name);
        p.members.add(leader);
        parties.put(p.id, p);
        byPlayer.put(leader, p.id);
        setDirty();
        return p;
    }

    public void join(Party p, UUID player) {
        if (!p.members.contains(player)) p.members.add(player);
        byPlayer.put(player, p.id);
        setDirty();
    }

    /** Removes the player from their party; the next member becomes leader; an empty party is deleted. */
    public Party leave(UUID player) {
        UUID id = byPlayer.remove(player);
        if (id == null) return null;
        Party p = parties.get(id);
        if (p != null) {
            p.members.remove(player);
            if (p.members.isEmpty()) parties.remove(id);
        }
        setDirty();
        return p;
    }

    public boolean exists(Party p) {
        return parties.containsKey(p.id);
    }

    // ─── invitations ───

    public static void invite(UUID target, UUID partyId, UUID inviter, long expiresAt) {
        INVITES.put(target, new Invite(partyId, inviter, expiresAt));
    }

    /** The pending invitation of this player (expired ones are dropped), or null. */
    public static Invite invitation(UUID target, long now) {
        Invite i = INVITES.get(target);
        if (i != null && i.expiresAt() < now) {
            INVITES.remove(target);
            return null;
        }
        return i;
    }

    public static void clearInvite(UUID target) {
        INVITES.remove(target);
    }

    public static void clearInvites() {
        INVITES.clear();
    }

    public Party byId(UUID id) {
        return parties.get(id);
    }

    // ─── saving ───

    private static Parties load(CompoundTag tag) {
        Parties data = new Parties();
        for (Tag t : tag.getList("parties", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Party p = new Party(c.getUUID("id"), c.getString("name"));
            for (Tag m : c.getList("members", Tag.TAG_INT_ARRAY)) {
                UUID member = NbtUtils.loadUUID(m);
                if (data.byPlayer.containsKey(member)) continue;
                p.members.add(member);
                data.byPlayer.put(member, p.id);
            }
            if (!p.members.isEmpty()) data.parties.put(p.id, p);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Party p : parties.values()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", p.id);
            c.putString("name", p.name);
            ListTag members = new ListTag();
            for (UUID m : p.members) members.add(NbtUtils.createUUID(m));
            c.put("members", members);
            list.add(c);
        }
        tag.put("parties", list);
        return tag;
    }
}
