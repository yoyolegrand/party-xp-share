package com.yoyolegrand.partyxpshare;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.yoyolegrand.partyxpshare.compat.FtbTeamsCompat;
import com.yoyolegrand.partyxpshare.compat.WaveSurvivorCompat;
import com.yoyolegrand.partyxpshare.data.PlayerShareData;
import com.yoyolegrand.partyxpshare.team.TeamRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * /partyxp                         status (everyone)
 * /partyxp mode damage|equal|hybrid
 * /partyxp toggle                  master switch
 * /partyxp set <option> <value>    any option of the config file
 * /partyxp blacklist|whitelist add|remove|list <entity id or #tag>
 * /partyxp preset casual|fair|competitive|list
 * Player commands (party, stats, optout): see PlayerCommands.
 * Changes are saved to config/partyxpshare-common.toml right away.
 */
public final class PartyXpCommand {

    /** Short option names for /partyxp set. */
    private static final Map<String, ForgeConfigSpec.ConfigValue<?>> OPTIONS = new LinkedHashMap<>();

    static {
        OPTIONS.put("enabled", Config.ENABLED);
        OPTIONS.put("language", Config.LANGUAGE);
        OPTIONS.put("messages", Config.SHOW_MESSAGES);
        OPTIONS.put("allowOptOut", Config.ALLOW_OPT_OUT);
        OPTIONS.put("killSharing", Config.KILL_ENABLED);
        OPTIONS.put("mode", Config.MODE);
        OPTIONS.put("killerBonus", Config.KILLER_BONUS);
        OPTIONS.put("minContribution", Config.MIN_CONTRIBUTION);
        OPTIONS.put("radius", Config.SHARE_RADIUS);
        OPTIONS.put("timeout", Config.CONTRIBUTION_TIMEOUT);
        OPTIONS.put("groupBonus", Config.GROUP_BONUS_PER_PLAYER);
        OPTIONS.put("groupBonusMax", Config.GROUP_BONUS_MAX);
        OPTIONS.put("pets", Config.PETS_COUNT);
        OPTIONS.put("summonLookup", Config.SUMMON_LOOKUP);
        OPTIONS.put("indirectDamage", Config.CREDIT_INDIRECT);
        OPTIONS.put("delivery", Config.DELIVERY);
        OPTIONS.put("orbSharing", Config.ORB_ENABLED);
        OPTIONS.put("orbMode", Config.ORB_MODE);
        OPTIONS.put("orbBonus", Config.ORB_BONUS);
        OPTIONS.put("orbRadius", Config.ORB_RADIUS);
        OPTIONS.put("teams", Config.TEAMS_ENABLED);
        OPTIONS.put("teamMode", Config.TEAM_MODE);
        OPTIONS.put("teammates", Config.TEAMS_NEARBY);
        OPTIONS.put("teammateShare", Config.TEAMS_NEARBY_SHARE);
        OPTIONS.put("builtInParties", Config.USE_BUILT_IN);
        OPTIONS.put("ftbTeams", Config.USE_FTB);
        OPTIONS.put("vanillaTeams", Config.USE_VANILLA);
        OPTIONS.put("partyMaxSize", Config.PARTY_MAX_SIZE);
        OPTIONS.put("partyInviteSeconds", Config.PARTY_INVITE_SECONDS);
        OPTIONS.put("bosses", Config.BOSS_ENABLED);
        OPTIONS.put("bossMode", Config.BOSS_MODE);
        OPTIONS.put("bossRadius", Config.BOSS_RADIUS);
        OPTIONS.put("bossMinContribution", Config.BOSS_MIN_CONTRIBUTION);
        OPTIONS.put("bossGroupBonus", Config.BOSS_GROUP_BONUS_PER_PLAYER);
        OPTIONS.put("bossOverrideWs", Config.BOSS_OVERRIDE_WS);
        OPTIONS.put("ws", Config.WS_ENABLED);
        OPTIONS.put("wsMode", Config.WS_MODE);
        OPTIONS.put("wsRadius", Config.WS_RADIUS);
        OPTIONS.put("wsMinContribution", Config.WS_MIN_CONTRIBUTION);
        OPTIONS.put("wsSupport", Config.WS_SUPPORT_SHARE);
        OPTIONS.put("wsGroupBonus", Config.WS_GROUP_BONUS_PER_PLAYER);
        OPTIONS.put("wsHideMessages", Config.WS_HIDE_MESSAGES);
    }

    private PartyXpCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        SuggestionProvider<CommandSourceStack> optionNames = (c, b) -> SharedSuggestionProvider.suggest(OPTIONS.keySet(), b);
        SuggestionProvider<CommandSourceStack> optionValues = (c, b) -> {
            var v = OPTIONS.get(StringArgumentType.getString(c, "option"));
            return SharedSuggestionProvider.suggest(v == null ? List.of() : suggestions(v), b);
        };

        d.register(Commands.literal("partyxp")
                .executes(PartyXpCommand::status)
                .then(Commands.literal("toggle").requires(s -> s.hasPermission(2))
                        .executes(c -> setAndReport(c, "enabled", Boolean.toString(!Config.ENABLED.get()))))
                .then(Commands.literal("mode").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("value", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("damage", "equal", "hybrid"), b))
                                .executes(c -> setAndReport(c, "mode", StringArgumentType.getString(c, "value")))))
                .then(Commands.literal("set").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("option", StringArgumentType.word()).suggests(optionNames)
                                .then(Commands.argument("value", StringArgumentType.word()).suggests(optionValues)
                                        .executes(c -> setAndReport(c, StringArgumentType.getString(c, "option"),
                                                StringArgumentType.getString(c, "value"))))))
                .then(Commands.literal("preset").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("list").executes(PartyXpCommand::presetList))
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Presets.NAMES, b))
                                .executes(c -> preset(c, StringArgumentType.getString(c, "name").toLowerCase(Locale.ROOT)))))
                .then(listCommand("blacklist", Config.BLACKLIST))
                .then(listCommand("whitelist", Config.WHITELIST)));
        PlayerCommands.register(d);
    }

    // ─── presets ───

    private static int presetList(CommandContext<CommandSourceStack> c) {
        boolean fr = Config.fr();
        c.getSource().sendSuccess(() -> Component.literal(fr ? "§6[Party XP] §fPréréglages :" : "§6[Party XP] §fPresets:"), false);
        for (String n : Presets.NAMES) {
            c.getSource().sendSuccess(() -> Component.literal(" §e" + n + " §7— §f" + Presets.description(n, fr)), false);
        }
        c.getSource().sendSuccess(() -> Component.literal("§8/partyxp preset <" + String.join("|", Presets.NAMES) + ">"), false);
        return 1;
    }

    private static int preset(CommandContext<CommandSourceStack> c, String name) {
        boolean fr = Config.fr();
        if (!Presets.NAMES.contains(name)) {
            c.getSource().sendFailure(Component.literal((fr ? "Préréglage inconnu : " : "Unknown preset: ") + name
                    + " §7(" + String.join(", ", Presets.NAMES) + ")"));
            return 0;
        }
        Map<String, Object> wanted = new LinkedHashMap<>();
        Map<String, String> fixed = Presets.values(name);
        if (fixed == null) {   // fair = the config defaults
            for (String key : OPTIONS.keySet()) if (Presets.KEYS.contains(key)) wanted.put(key, OPTIONS.get(key).getDefault());
        } else {
            for (var e : fixed.entrySet()) wanted.put(e.getKey(), parse(OPTIONS.get(e.getKey()), e.getValue()));
        }
        List<String> changes = new ArrayList<>();
        for (var e : wanted.entrySet()) {
            ForgeConfigSpec.ConfigValue<?> value = OPTIONS.get(e.getKey());
            Object before = value.get();
            if (e.getValue() == null || e.getValue().equals(before)) continue;
            setRaw(value, e.getValue());
            changes.add(" §7" + e.getKey() + ": §c" + show(before) + " §7→ §a" + show(e.getValue()));
        }
        c.getSource().sendSuccess(() -> Component.literal("§6[Party XP] §f" + (fr ? "Préréglage §e" : "Preset §e") + name
                + (changes.isEmpty() ? (fr ? " §7: déjà appliqué, rien n'a changé." : " §7: already applied, nothing changed.")
                : (fr ? " §fappliqué (enregistré) :" : " §fapplied (saved):"))), true);
        for (String line : changes) c.getSource().sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static String show(Object o) {
        if (o instanceof Double d) return fmt(d);
        if (o instanceof Enum<?> e) return e.name().toLowerCase(Locale.ROOT);
        return String.valueOf(o);
    }

    // ─── status ───

    private static int status(CommandContext<CommandSourceStack> c) {
        boolean fr = Config.fr();
        CommandSourceStack s = c.getSource();
        s.sendSuccess(() -> Component.literal("§6§lParty XP Share §r§7— " + onOff(Config.ENABLED.get(), fr)), false);
        String mode = switch (Config.MODE.get()) {
            case DAMAGE -> fr ? "selon les dégâts" : "by damage";
            case EQUAL -> fr ? "part égale" : "equal shares";
            case HYBRID -> (fr ? "hybride (tueur " : "hybrid (killer ") + fmt(Config.KILLER_BONUS.get()) + "%)";
        };
        line(s, fr ? "Partage des kills" : "Kill sharing", onOff(Config.KILL_ENABLED.get(), fr) + " §7· §f" + mode);
        ServerPlayer self = s.getPlayer();
        if (self != null && PlayerShareData.optedOut(s.getServer(), self.getUUID())) {
            line(s, fr ? "Toi" : "You", fr ? "§cretiré du partage §7(/partyxp optin)" : "§copted out §7(/partyxp optin)");
        }
        line(s, fr ? "Contribution mini" : "Min contribution", fmt(Config.MIN_CONTRIBUTION.get())
                + (fr ? "% des dégâts §7(sans frapper : voir Équipes)" : "% of damage §7(non-hitters: see Teams)"));
        line(s, fr ? "Rayon / oubli" : "Radius / timeout", radius(Config.SHARE_RADIUS.get(), fr) + " §7· §f" + Config.CONTRIBUTION_TIMEOUT.get() + " s");
        line(s, fr ? "Bonus de groupe" : "Group bonus", "+" + fmt(Config.GROUP_BONUS_PER_PLAYER.get()) + "% / "
                + (fr ? "joueur (max " : "player (max ") + fmt(Config.GROUP_BONUS_MAX.get()) + "%) §7" + (fr ? "(0 % = désactivé)" : "(0% = off)"));
        line(s, fr ? "Livraison" : "Delivery", Config.DELIVERY.get().name());
        line(s, fr ? "Partage des orbes" : "Orb sharing", onOff(Config.ORB_ENABLED.get(), fr) + " §7· §f" + Config.ORB_MODE.get()
                + " §7· §f" + Config.ORB_RADIUS.get() + (fr ? " blocs" : " blocks"));
        String teamMode = switch (Config.TEAM_MODE.get()) {
            case AUTO -> fr ? "auto (groupe → coéquipiers, sinon tout le monde)" : "auto (group → teammates, else everyone)";
            case TEAM_ONLY -> fr ? "coéquipiers seulement" : "teammates only";
            case OFF -> fr ? "tout le monde" : "everyone";
        };
        line(s, fr ? "Équipes" : "Teams", onOff(Config.TEAMS_ENABLED.get(), fr) + (Config.TEAMS_ENABLED.get() ? " §7· §f" + teamMode : ""));
        if (Config.TEAMS_ENABLED.get()) {
            String sources = source(fr ? "groupes intégrés" : "built-in parties", true, Config.USE_BUILT_IN.get(), fr)
                    + "§7, " + source("FTB Teams", FtbTeamsCompat.isLoaded(), Config.USE_FTB.get(), fr)
                    + "§7, " + source(fr ? "/team vanilla" : "vanilla /team", true, Config.USE_VANILLA.get(), fr);
            line(s, fr ? "Sources" : "Sources", sources);
        }
        if (Config.TEAMS_ENABLED.get()) {
            String share = Config.MODE.get() == ShareMath.Mode.EQUAL ? (fr ? "part égale" : "equal share")
                    : fmt(Config.TEAMS_NEARBY_SHARE.get()) + "%";
            line(s, fr ? "Coéquipiers" : "Teammates", (fr ? "partage avec les coéquipiers proches : " : "teammates nearby share: ")
                    + onOff(Config.TEAMS_NEARBY.get(), fr) + (Config.TEAMS_NEARBY.get() ? " §7· §f" + share : ""));
        }
        if (self != null) for (String l : PlayerCommands.groupLines(s.getServer(), self.getUUID(), fr)) {
            s.sendSuccess(() -> Component.literal(l), false);
        }
        String bossMode = Config.BOSS_MODE.get() == Config.ModeOverride.GLOBAL ? (fr ? "comme global" : "same as global") : Config.BOSS_MODE.get().name();
        line(s, "Boss", onOff(Config.BOSS_ENABLED.get(), fr) + (Config.BOSS_ENABLED.get()
                ? " §7· §f" + bossMode + " §7· §f" + radius(Config.BOSS_RADIUS.get(), fr) : ""));
        if (WaveSurvivorCompat.isLoaded()) {
            String wsMode = Config.WS_MODE.get() == Config.ModeOverride.GLOBAL ? (fr ? "comme global" : "same as global") : Config.WS_MODE.get().name();
            line(s, "Wave Survivor", onOff(Config.WS_ENABLED.get(), fr) + " §7· §f" + wsMode + " §7· §f"
                    + radius(Config.WS_RADIUS.get(), fr) + " §7· §f" + (fr ? "soutien " : "support ") + fmt(Config.WS_SUPPORT_SHARE.get()) + "%");
        }
        if (s.hasPermission(2)) s.sendSuccess(() -> Component.literal(fr
                ? "§8/partyxp set <option> <valeur> · /partyxp mode <damage|equal|hybrid> · /partyxp preset list"
                : "§8/partyxp set <option> <value> · /partyxp mode <damage|equal|hybrid> · /partyxp preset list"), false);
        s.sendSuccess(() -> Component.literal(fr
                ? "§8/partyxp party · /partyxp stats · /partyxp optout"
                : "§8/partyxp party · /partyxp stats · /partyxp optout"), false);
        return 1;
    }

    private static String source(String name, boolean installed, boolean on, boolean fr) {
        if (!installed) return "§8" + name + (fr ? " (non installé)" : " (not installed)");
        return (on ? "§a" : "§c") + name + (on ? "" : (fr ? " (désactivé)" : " (off)"));
    }

    private static void line(CommandSourceStack s, String label, String value) {
        s.sendSuccess(() -> Component.literal(" §7" + label + ": §f" + value), false);
    }

    private static String onOff(boolean b, boolean fr) {
        return b ? (fr ? "§aactivé" : "§aon") : (fr ? "§cdésactivé" : "§coff");
    }

    private static String radius(int r, boolean fr) {
        return r <= 0 ? (fr ? "illimité" : "unlimited") : r + (fr ? " blocs" : " blocks");
    }

    private static String fmt(double d) {
        return d == Math.rint(d) ? Long.toString((long) d) : Double.toString(d);
    }

    // ─── set ───

    private static int setAndReport(CommandContext<CommandSourceStack> c, String option, String raw) {
        boolean fr = Config.fr();
        ForgeConfigSpec.ConfigValue<?> value = OPTIONS.get(option);
        if (value == null) {
            c.getSource().sendFailure(Component.literal((fr ? "Option inconnue : " : "Unknown option: ") + option));
            return 0;
        }
        Object parsed = parse(value, raw);
        if (parsed == null || !valid(value, parsed)) {
            c.getSource().sendFailure(Component.literal((fr ? "Valeur invalide pour " : "Invalid value for ") + option + ": " + raw
                    + (suggestions(value).isEmpty() ? "" : " §7(" + String.join(", ", suggestions(value)) + ")")));
            return 0;
        }
        setRaw(value, parsed);
        boolean frNow = Config.fr();
        c.getSource().sendSuccess(() -> Component.literal("§6[Party XP] §f" + option + " §7= §a" + parsed
                + (frNow ? " §7(enregistré)" : " §7(saved)")), true);
        return 1;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setRaw(ForgeConfigSpec.ConfigValue value, Object parsed) {
        value.set(parsed);
        value.save();
    }

    private static Object parse(ForgeConfigSpec.ConfigValue<?> value, String raw) {
        Object def = value.getDefault();
        try {
            if (def instanceof Boolean) {
                String r = raw.toLowerCase(Locale.ROOT);
                if (List.of("true", "on", "yes", "oui", "1").contains(r)) return true;
                if (List.of("false", "off", "no", "non", "0").contains(r)) return false;
                return null;
            }
            if (def instanceof Integer) return Integer.parseInt(raw);
            if (def instanceof Double) return Double.parseDouble(raw.replace(',', '.'));
            if (def instanceof Enum<?> e) {
                for (Object constant : e.getDeclaringClass().getEnumConstants()) {
                    if (((Enum<?>) constant).name().equalsIgnoreCase(raw)) return constant;
                }
                return null;
            }
            if (def instanceof String) return raw.toLowerCase(Locale.ROOT);
        } catch (NumberFormatException ignored) {
        }
        return null;
    }

    private static boolean valid(ForgeConfigSpec.ConfigValue<?> value, Object parsed) {
        Object spec = Config.SPEC.getSpec().get(value.getPath());
        return !(spec instanceof ForgeConfigSpec.ValueSpec vs) || vs.test(parsed);
    }

    private static List<String> suggestions(ForgeConfigSpec.ConfigValue<?> value) {
        Object def = value.getDefault();
        if (def instanceof Boolean) return List.of("true", "false");
        if (def instanceof Enum<?> e) {
            return Arrays.stream(e.getDeclaringClass().getEnumConstants()).map(x -> ((Enum<?>) x).name().toLowerCase(Locale.ROOT)).toList();
        }
        if (value == Config.LANGUAGE) return List.of("en", "fr");
        return List.of();
    }

    // ─── blacklist / whitelist ───

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> listCommand(
            String name, ForgeConfigSpec.ConfigValue<List<? extends String>> list) {
        return Commands.literal(name).requires(s -> s.hasPermission(2))
                .then(Commands.literal("list").executes(c -> {
                    List<? extends String> l = list.get();
                    c.getSource().sendSuccess(() -> Component.literal("§6[Party XP] §f" + name + ": §7"
                            + (l.isEmpty() ? (Config.fr() ? "(vide)" : "(empty)") : String.join(", ", l))), false);
                    return 1;
                }))
                .then(Commands.literal("add").then(Commands.argument("entry", StringArgumentType.greedyString())
                        .executes(c -> editList(c, name, list, StringArgumentType.getString(c, "entry").trim(), true))))
                .then(Commands.literal("remove").then(Commands.argument("entry", StringArgumentType.greedyString())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(list.get().stream().map(String::valueOf), b))
                        .executes(c -> editList(c, name, list, StringArgumentType.getString(c, "entry").trim(), false))));
    }

    private static int editList(CommandContext<CommandSourceStack> c, String name,
                                ForgeConfigSpec.ConfigValue<List<? extends String>> list, String entry, boolean add) {
        List<String> l = new ArrayList<>();
        for (String s : list.get()) l.add(s);
        boolean changed = add ? (!l.contains(entry) && l.add(entry)) : l.remove(entry);
        if (changed) {
            list.set(l);
            list.save();
        }
        boolean fr = Config.fr();
        String verb = add ? (fr ? "ajouté à" : "added to") : (fr ? "retiré de" : "removed from");
        c.getSource().sendSuccess(() -> Component.literal("§6[Party XP] §f" + entry + " §7"
                + (changed ? verb + " " + name : (fr ? "(aucun changement)" : "(no change)"))), true);
        return changed ? 1 : 0;
    }
}
