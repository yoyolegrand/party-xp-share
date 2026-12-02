package com.yoyolegrand.partyxpshare;

import com.yoyolegrand.partyxpshare.ShareMath.Mode;
import com.yoyolegrand.partyxpshare.ShareMath.Rules;
import com.yoyolegrand.partyxpshare.compat.WaveSurvivorCompat;
import com.yoyolegrand.partyxpshare.data.PlayerShareData;
import com.yoyolegrand.partyxpshare.team.TeamRules;
import com.yoyolegrand.partyxpshare.team.Teams;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** When a mob drops its XP, split it between the players who hurt it. */
public final class KillShareHandler {

    private static final Random RNG = new Random();

    // LOWEST: we split the final amount, after every XP bonus from other mods (e.g. Wave Survivor's Shrine gear).
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onXpDrop(LivingExperienceDropEvent event) {
        LivingEntity mob = event.getEntity();
        if (mob.level().isClientSide || mob instanceof Player) return;
        Map<UUID, DamageTracker.Contribution> record = DamageTracker.take(mob);
        if (record == null || record.isEmpty()) return;
        if (!Config.ENABLED.get() || !Config.KILL_ENABLED.get()) return;

        int xp = event.getDroppedExperience();
        if (xp <= 0 || !XpUtil.isShareable(mob.getType())) return;

        MinecraftServer server = mob.getServer();
        if (server == null) return;

        UUID killer = event.getAttackingPlayer() instanceof ServerPlayer kp ? kp.getUUID() : null;
        if (PlayerShareData.optedOut(server, killer)) return;   // an opted-out killer keeps the vanilla drop

        boolean horde = WaveSurvivorCompat.isHordeMob(mob);
        Rules rules = ShareMath.pickRules(horde, isBoss(mob.getType()), Config.BOSS_OVERRIDE_WS.get());
        ShareMath.Settings settings = settings(rules);
        int radius = switch (rules) {
            case HORDE -> Config.WS_RADIUS.get();
            case BOSS -> Config.BOSS_RADIUS.get();
            case GLOBAL -> Config.SHARE_RADIUS.get();
        };
        double r2 = (double) radius * radius;
        long timeout = Config.CONTRIBUTION_TIMEOUT.get() * 20L;
        long now = DamageTracker.now();

        List<ShareMath.Participant> participants = new ArrayList<>();
        Set<UUID> hitters = new HashSet<>(record.keySet());
        for (var e : record.entrySet()) {
            DamageTracker.Contribution c = e.getValue();
            if (now - c.lastHitTick > timeout) continue;
            ServerPlayer p = player(server, e.getKey());
            if (!XpUtil.canReceive(p) || p.level() != mob.level()) continue;
            if (radius > 0 && p.distanceToSqr(mob) > r2) continue;
            participants.add(new ShareMath.Participant(p.getUUID(), c.damage, p.getUUID().equals(killer)));
        }
        // Opted-out players: no share, and their damage does not count.
        participants = ShareMath.withoutOptedOut(participants, id -> PlayerShareData.optedOut(server, id));

        // Team reference: the killer, or the top damage dealer.
        UUID ref = ShareMath.teamReference(participants, killer);
        List<TeamRules.Source> sources = Teams.sources();
        boolean teamOnly = Teams.teamOnly(sources, ref);   // TEAM_ONLY, or AUTO with a group
        if (teamOnly) participants = ShareMath.sameTeamOnly(participants, ref, (a, b) -> Teams.together(sources, a, b));

        List<ServerPlayer> near = null;
        // Party share: the reference's teammates in range get a share even without hitting.
        List<UUID> teammates = List.of();
        if (ref != null && Teams.enabled() && Config.TEAMS_NEARBY.get() && TeamRules.hasGroup(sources, ref)) {
            near = XpUtil.playersNear(mob, radius);
            List<UUID> ids = new ArrayList<>();
            for (ServerPlayer p : near) if (!PlayerShareData.optedOut(server, p.getUUID())) ids.add(p.getUUID());
            teammates = ShareMath.nearbyTeammates(ids, ref, (a, b) -> Teams.together(sources, a, b));
        }

        List<UUID> supporters = new ArrayList<>();
        if (rules == Rules.HORDE && settings.supportSharePercent() > 0) {
            if (near == null) near = XpUtil.playersNear(mob, radius);
            for (ServerPlayer p : near) {
                UUID id = p.getUUID();
                if (hitters.contains(id) || teammates.contains(id) || PlayerShareData.optedOut(server, id)) continue;
                if (teamOnly && !Teams.together(sources, ref, id)) continue;
                supporters.add(id);
            }
        }

        List<ShareMath.Share> shares = ShareMath.compute(xp, participants, supporters, teammates, settings, RNG);
        if (shares == null) return;   // single recipient: vanilla drop untouched

        event.setDroppedExperience(0);
        Config.Delivery delivery = Config.DELIVERY.get();
        boolean messages = Config.SHOW_MESSAGES.get() && !(rules == Rules.HORDE && Config.WS_HIDE_MESSAGES.get());
        for (ShareMath.Share s : shares) {
            ServerPlayer p = player(server, s.id());
            if (p == null || s.xp() <= 0) continue;
            XpUtil.deliver(p, s.xp(), delivery);
            if (messages) p.displayClientMessage(message(s, settings.mode(), rules == Rules.BOSS), true);
        }
        PlayerShareData.get(server).recordKill(killer, shares);
    }

    private static ServerPlayer player(MinecraftServer server, UUID id) {
        return server.getPlayerList().getPlayer(id);
    }

    static boolean isBoss(EntityType<?> type) {
        return Config.BOSS_ENABLED.get() && XpUtil.matchesAny(type, Config.BOSS_ENTITIES.get());
    }

    static ShareMath.Settings settings(Rules rules) {
        Mode mode = Config.MODE.get();
        double minContribution = Config.MIN_CONTRIBUTION.get();
        double groupPer = Config.GROUP_BONUS_PER_PLAYER.get();
        double support = 0;
        if (rules == Rules.HORDE) {
            if (Config.WS_MODE.get() != Config.ModeOverride.GLOBAL) mode = Mode.valueOf(Config.WS_MODE.get().name());
            if (Config.WS_MIN_CONTRIBUTION.get() >= 0) minContribution = Config.WS_MIN_CONTRIBUTION.get();
            if (Config.WS_GROUP_BONUS_PER_PLAYER.get() >= 0) groupPer = Config.WS_GROUP_BONUS_PER_PLAYER.get();
            support = Config.WS_SUPPORT_SHARE.get();
        } else if (rules == Rules.BOSS) {
            if (Config.BOSS_MODE.get() != Config.ModeOverride.GLOBAL) mode = Mode.valueOf(Config.BOSS_MODE.get().name());
            if (Config.BOSS_MIN_CONTRIBUTION.get() >= 0) minContribution = Config.BOSS_MIN_CONTRIBUTION.get();
            if (Config.BOSS_GROUP_BONUS_PER_PLAYER.get() >= 0) groupPer = Config.BOSS_GROUP_BONUS_PER_PLAYER.get();
        }
        return new ShareMath.Settings(mode, Config.KILLER_BONUS.get(), minContribution, groupPer,
                Config.GROUP_BONUS_MAX.get(), support, Config.TEAMS_NEARBY_SHARE.get());
    }

    private static Component message(ShareMath.Share s, Mode mode, boolean boss) {
        boolean fr = Config.fr();
        String detail = switch (s.kind()) {
            case SUPPORT -> fr ? "soutien" : "support";
            case TEAMMATE -> mode == Mode.EQUAL ? (fr ? "part égale, équipe" : "equal share, team") : (fr ? "équipe" : "team");
            case KILLER_BONUS_ONLY -> fr ? "coup fatal" : "killing blow";
            case ATTACKER -> mode == Mode.EQUAL
                    ? (fr ? "part égale" : "equal share")
                    : Math.round(s.damagePercent()) + (fr ? "% des dégâts" : "% damage");
        };
        if (boss) detail = "boss · " + detail;
        return Component.literal("§a+" + s.xp() + " XP §7(" + detail + ")");
    }
}
