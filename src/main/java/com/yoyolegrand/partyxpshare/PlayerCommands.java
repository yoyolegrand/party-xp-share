package com.yoyolegrand.partyxpshare;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.yoyolegrand.partyxpshare.compat.FtbTeamsCompat;
import com.yoyolegrand.partyxpshare.data.PlayerShareData;
import com.yoyolegrand.partyxpshare.team.Parties;
import com.yoyolegrand.partyxpshare.team.Teams;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Commands open to every player: /partyxp party ..., /partyxp stats, /partyxp optout | optin.
 * Operator-only parts: /partyxp stats <player>, /partyxp stats reset <player|all>.
 */
public final class PlayerCommands {

    private PlayerCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("partyxp")
                .then(Commands.literal("party")
                        .executes(PlayerCommands::info)
                        .then(Commands.literal("create")
                                .executes(c -> create(c, null))
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(c -> create(c, StringArgumentType.getString(c, "name")))))
                        .then(Commands.literal("invite")
                                .then(Commands.argument("player", EntityArgument.player()).executes(PlayerCommands::invite)))
                        .then(Commands.literal("accept").executes(PlayerCommands::accept))
                        .then(Commands.literal("decline").executes(PlayerCommands::decline))
                        .then(Commands.literal("leave").executes(PlayerCommands::leave))
                        .then(Commands.literal("kick")
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(memberNames(c), b))
                                        .executes(PlayerCommands::kick)))
                        .then(Commands.literal("info").executes(PlayerCommands::info)))
                .then(Commands.literal("stats")
                        .executes(c -> stats(c, c.getSource().getPlayerOrException().getGameProfile()))
                        .then(Commands.literal("reset").requires(s -> s.hasPermission(2))
                                .then(Commands.literal("all").executes(c -> reset(c, null)))
                                .then(Commands.argument("player", GameProfileArgument.gameProfile())
                                        .executes(c -> {
                                            int n = 0;
                                            for (GameProfile p : GameProfileArgument.getGameProfiles(c, "player")) n += reset(c, p);
                                            return n;
                                        })))
                        .then(Commands.argument("player", GameProfileArgument.gameProfile()).requires(s -> s.hasPermission(2))
                                .executes(c -> {
                                    int n = 0;
                                    for (GameProfile p : GameProfileArgument.getGameProfiles(c, "player")) n += stats(c, p);
                                    return n;
                                })))
                .then(Commands.literal("optout").executes(c -> optOut(c, true)))
                .then(Commands.literal("optin").executes(c -> optOut(c, false))));
    }

    // ─── helpers ───

    private static boolean fr() {
        return Config.fr();
    }

    private static void ok(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal("§6[Party XP] §f" + text), false);
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }

    private static void tell(ServerPlayer p, String text) {
        if (p != null) p.sendSystemMessage(Component.literal("§6[Party XP] §f" + text));
    }

    /** Player name from the server's profile cache (works for offline players too). */
    public static String name(MinecraftServer server, UUID id) {
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) return online.getGameProfile().getName();
        var cache = server.getProfileCache();
        if (cache != null) {
            var profile = cache.get(id);
            if (profile.isPresent()) return profile.get().getName();
        }
        return id.toString().substring(0, 8);
    }

    private static void tellParty(MinecraftServer server, Parties.Party party, String text, UUID except) {
        for (UUID m : party.members) if (!m.equals(except)) tell(server.getPlayerList().getPlayer(m), text);
    }

    private static List<String> memberNames(CommandContext<CommandSourceStack> c) {
        List<String> out = new ArrayList<>();
        ServerPlayer self = c.getSource().getPlayer();
        if (self == null) return out;
        Parties.Party party = Parties.get(c.getSource().getServer()).partyOf(self.getUUID());
        if (party == null) return out;
        for (UUID m : party.members) if (!m.equals(self.getUUID())) out.add(name(c.getSource().getServer(), m));
        return out;
    }

    // ─── party ───

    private static int create(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        ServerPlayer self = c.getSource().getPlayerOrException();
        Parties parties = Parties.get(c.getSource().getServer());
        if (parties.partyOf(self.getUUID()) != null) {
            return fail(c, fr() ? "Tu es déjà dans un groupe (/partyxp party leave)." : "You are already in a party (/partyxp party leave).");
        }
        String partyName = name == null || name.isBlank() ? self.getGameProfile().getName() + (fr() ? " et compagnie" : "'s party") : name.trim();
        if (partyName.length() > 32) partyName = partyName.substring(0, 32);
        parties.create(self.getUUID(), partyName);
        String n = partyName;
        ok(c, (fr() ? "Groupe §a" + n + "§f créé. Invite tes amis : §e/partyxp party invite <joueur>"
                : "Party §a" + n + "§f created. Invite your friends: §e/partyxp party invite <player>"));
        return 1;
    }

    private static int invite(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer self = c.getSource().getPlayerOrException();
        ServerPlayer target = EntityArgument.getPlayer(c, "player");
        MinecraftServer server = c.getSource().getServer();
        Parties parties = Parties.get(server);
        if (target == self) return fail(c, fr() ? "Tu ne peux pas t'inviter toi-même." : "You cannot invite yourself.");
        Parties.Party party = parties.partyOf(self.getUUID());
        if (party == null) party = parties.create(self.getUUID(), self.getGameProfile().getName() + (fr() ? " et compagnie" : "'s party"));
        if (parties.partyOf(target.getUUID()) == party) {
            return fail(c, target.getGameProfile().getName() + (fr() ? " est déjà dans ton groupe." : " is already in your party."));
        }
        if (party.members.size() >= Config.PARTY_MAX_SIZE.get()) {
            return fail(c, (fr() ? "Groupe complet (" : "Party full (") + Config.PARTY_MAX_SIZE.get() + ").");
        }
        int seconds = Config.PARTY_INVITE_SECONDS.get();
        Parties.invite(target.getUUID(), party.id, self.getUUID(), System.currentTimeMillis() + seconds * 1000L);

        boolean fr = fr();
        MutableComponent msg = Component.literal("§6[Party XP] §f" + self.getGameProfile().getName()
                + (fr ? " t'invite dans le groupe §a" : " invites you to the party §a") + party.name + " §7(" + seconds + " s) ");
        msg.append(Component.literal(fr ? "[Accepter]" : "[Accept]").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/partyxp party accept"))));
        msg.append(Component.literal(" "));
        msg.append(Component.literal(fr ? "[Refuser]" : "[Decline]").withStyle(s -> s.withColor(ChatFormatting.RED)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/partyxp party decline"))));
        target.sendSystemMessage(msg);
        ok(c, (fr ? "Invitation envoyée à " : "Invitation sent to ") + target.getGameProfile().getName() + ".");
        return 1;
    }

    private static int accept(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer self = c.getSource().getPlayerOrException();
        MinecraftServer server = c.getSource().getServer();
        Parties parties = Parties.get(server);
        Parties.Invite invite = Parties.invitation(self.getUUID(), System.currentTimeMillis());
        if (invite == null) return fail(c, fr() ? "Aucune invitation en attente (ou elle a expiré)." : "No pending invitation (or it expired).");
        Parties.Party party = parties.byId(invite.partyId());
        Parties.clearInvite(self.getUUID());
        if (party == null) return fail(c, fr() ? "Ce groupe n'existe plus." : "That party no longer exists.");
        if (parties.partyOf(self.getUUID()) == party) return fail(c, fr() ? "Tu es déjà dans ce groupe." : "You are already in that party.");
        if (party.members.size() >= Config.PARTY_MAX_SIZE.get()) return fail(c, fr() ? "Le groupe est complet." : "The party is full.");
        Parties.Party old = parties.leave(self.getUUID());
        if (old != null && parties.exists(old)) tellParty(server, old, self.getGameProfile().getName() + (fr() ? " a quitté le groupe." : " left the party."), null);
        parties.join(party, self.getUUID());
        tellParty(server, party, self.getGameProfile().getName() + (fr() ? " a rejoint le groupe." : " joined the party."), self.getUUID());
        ok(c, (fr() ? "Tu as rejoint le groupe §a" : "You joined the party §a") + party.name + "§f.");
        return 1;
    }

    private static int decline(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer self = c.getSource().getPlayerOrException();
        Parties.Invite invite = Parties.invitation(self.getUUID(), System.currentTimeMillis());
        if (invite == null) return fail(c, fr() ? "Aucune invitation en attente." : "No pending invitation.");
        Parties.clearInvite(self.getUUID());
        tell(c.getSource().getServer().getPlayerList().getPlayer(invite.inviter()),
                self.getGameProfile().getName() + (fr() ? " a refusé ton invitation." : " declined your invitation."));
        ok(c, fr() ? "Invitation refusée." : "Invitation declined.");
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer self = c.getSource().getPlayerOrException();
        MinecraftServer server = c.getSource().getServer();
        Parties parties = Parties.get(server);
        Parties.Party party = parties.partyOf(self.getUUID());
        if (party == null) return fail(c, fr() ? "Tu n'es dans aucun groupe." : "You are not in a party.");
        boolean wasLeader = self.getUUID().equals(party.leader());
        parties.leave(self.getUUID());
        if (parties.exists(party)) {
            tellParty(server, party, self.getGameProfile().getName() + (fr() ? " a quitté le groupe." : " left the party."), null);
            if (wasLeader) {
                tellParty(server, party, name(server, party.leader()) + (fr() ? " est le nouveau chef." : " is the new leader."), null);
            }
        }
        ok(c, fr() ? "Tu as quitté le groupe." : "You left the party.");
        return 1;
    }

    private static int kick(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer self = c.getSource().getPlayerOrException();
        MinecraftServer server = c.getSource().getServer();
        Parties parties = Parties.get(server);
        Parties.Party party = parties.partyOf(self.getUUID());
        if (party == null) return fail(c, fr() ? "Tu n'es dans aucun groupe." : "You are not in a party.");
        if (!self.getUUID().equals(party.leader())) return fail(c, fr() ? "Seul le chef peut exclure un joueur." : "Only the leader can kick a player.");
        String wanted = StringArgumentType.getString(c, "player");
        UUID target = null;
        for (UUID m : party.members) if (name(server, m).equalsIgnoreCase(wanted)) target = m;
        if (target == null || target.equals(self.getUUID())) {
            return fail(c, wanted + (fr() ? " n'est pas dans ton groupe." : " is not in your party."));
        }
        parties.leave(target);
        tell(server.getPlayerList().getPlayer(target), (fr() ? "Tu as été exclu du groupe " : "You were kicked from the party ") + party.name + ".");
        tellParty(server, party, name(server, target) + (fr() ? " a été exclu du groupe." : " was kicked from the party."), self.getUUID());
        ok(c, name(server, target) + (fr() ? " a été exclu." : " was kicked."));
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer self = c.getSource().getPlayerOrException();
        MinecraftServer server = c.getSource().getServer();
        boolean fr = fr();
        for (String line : groupLines(server, self.getUUID(), fr)) {
            c.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    /** "Your group" lines for /partyxp and /partyxp party info. */
    public static List<String> groupLines(MinecraftServer server, UUID player, boolean fr) {
        List<String> out = new ArrayList<>();
        Parties.Party party = Parties.get(server).partyOf(player);
        if (party != null) {
            StringBuilder members = new StringBuilder();
            for (UUID m : party.members) {
                if (members.length() > 0) members.append("§7, ");
                boolean online = server.getPlayerList().getPlayer(m) != null;
                members.append(online ? "§f" : "§8").append(name(server, m));
                if (m.equals(party.leader())) members.append(fr ? " §6(chef)" : " §6(leader)");
            }
            out.add(" §7" + (fr ? "Groupe" : "Party") + ": §a" + party.name + " §7(" + party.members.size() + "/"
                    + Config.PARTY_MAX_SIZE.get() + ") " + members);
            if (!Config.USE_BUILT_IN.get() || !Teams.enabled()) {
                out.add(" §8" + (fr ? "(groupes intégrés désactivés dans la config)" : "(built-in parties are disabled in the config)"));
            }
        } else {
            out.add(" §7" + (fr ? "Groupe: §faucun §8(/partyxp party create)" : "Party: §fnone §8(/partyxp party create)"));
        }
        String ftb = FtbTeamsCompat.isLoaded() ? FtbTeamsCompat.partyName(player) : null;
        if (ftb != null) out.add(" §7FTB Teams: §f" + ftb);
        String team = Teams.VANILLA.teamName(player);
        if (team != null) out.add(" §7" + (fr ? "Équipe /team" : "/team") + ": §f" + team);
        return out;
    }

    // ─── stats ───

    private static int stats(CommandContext<CommandSourceStack> c, GameProfile profile) {
        MinecraftServer server = c.getSource().getServer();
        boolean fr = fr();
        PlayerShareData.Entry e = PlayerShareData.get(server).entry(profile.getId());
        c.getSource().sendSuccess(() -> Component.literal("§6§lParty XP Share §r§7— " + (fr ? "statistiques de " : "stats of ") + "§f" + profile.getName()), false);
        long received = e == null ? 0 : e.received, given = e == null ? 0 : e.given, kills = e == null ? 0 : e.sharedKills;
        line(c, fr ? "XP reçue grâce au partage" : "XP received from sharing", "§a" + received);
        line(c, fr ? "XP cédée aux autres (tes kills)" : "XP given to others (your kills)", "§e" + given);
        line(c, fr ? "Kills partagés" : "Shared kills", String.valueOf(kills));
        if (e != null && !e.partners.isEmpty()) {
            StringBuilder top = new StringBuilder();
            int rank = 1;
            for (Map.Entry<UUID, Long> p : PlayerShareData.top3(e)) {
                if (top.length() > 0) top.append("§7, ");
                top.append("§f").append(rank++).append(". ").append(name(server, p.getKey())).append(" §7(").append(p.getValue()).append(" XP)");
            }
            line(c, fr ? "Meilleurs partenaires" : "Top partners", top.toString());
        }
        return 1;
    }

    private static void line(CommandContext<CommandSourceStack> c, String label, String value) {
        c.getSource().sendSuccess(() -> Component.literal(" §7" + label + ": §f" + value), false);
    }

    private static int reset(CommandContext<CommandSourceStack> c, GameProfile profile) {
        PlayerShareData.get(c.getSource().getServer()).reset(profile == null ? null : profile.getId());
        boolean fr = fr();
        c.getSource().sendSuccess(() -> Component.literal("§6[Party XP] §f" + (profile == null
                ? (fr ? "Statistiques de tous les joueurs remises à zéro." : "Stats of every player reset.")
                : (fr ? "Statistiques de " : "Stats of ") + profile.getName() + (fr ? " remises à zéro." : " reset."))), true);
        return 1;
    }

    // ─── opt-out ───

    private static int optOut(CommandContext<CommandSourceStack> c, boolean out) throws CommandSyntaxException {
        ServerPlayer self = c.getSource().getPlayerOrException();
        boolean fr = fr();
        if (out && !Config.ALLOW_OPT_OUT.get()) {
            return fail(c, fr ? "Le retrait du partage est désactivé sur ce serveur." : "Opting out is disabled on this server.");
        }
        PlayerShareData.get(c.getSource().getServer()).setOptOut(self.getUUID(), out);
        ok(c, out
                ? (fr ? "Tu ne participes plus au partage : tu ne reçois rien et tes kills gardent leur XP normale. §7(/partyxp optin)"
                      : "You opted out: you receive no shared XP and your kills keep their normal XP. §7(/partyxp optin)")
                : (fr ? "Tu participes de nouveau au partage d'XP." : "You opted back in to XP sharing."));
        return 1;
    }
}
