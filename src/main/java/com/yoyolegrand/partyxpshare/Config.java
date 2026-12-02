package com.yoyolegrand.partyxpshare;

import com.yoyolegrand.partyxpshare.ShareMath.Mode;
import com.yoyolegrand.partyxpshare.team.TeamRules;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/**
 * config/partyxpshare-common.toml — reloaded automatically when the file is saved,
 * and editable in game with /partyxp set ...
 */
public final class Config {

    public enum Delivery { ORBS, DIRECT }
    public enum OrbMode { SPLIT, BONUS }
    public enum ModeOverride { GLOBAL, DAMAGE, EQUAL, HYBRID }

    public static final ForgeConfigSpec SPEC;

    // general
    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.ConfigValue<String> LANGUAGE;
    public static final ForgeConfigSpec.BooleanValue SHOW_MESSAGES;
    public static final ForgeConfigSpec.BooleanValue ALLOW_OPT_OUT;

    // kill sharing
    public static final ForgeConfigSpec.BooleanValue KILL_ENABLED;
    public static final ForgeConfigSpec.EnumValue<Mode> MODE;
    public static final ForgeConfigSpec.DoubleValue KILLER_BONUS;
    public static final ForgeConfigSpec.DoubleValue MIN_CONTRIBUTION;
    public static final ForgeConfigSpec.IntValue SHARE_RADIUS;
    public static final ForgeConfigSpec.IntValue CONTRIBUTION_TIMEOUT;
    public static final ForgeConfigSpec.DoubleValue GROUP_BONUS_PER_PLAYER;
    public static final ForgeConfigSpec.DoubleValue GROUP_BONUS_MAX;
    public static final ForgeConfigSpec.BooleanValue PETS_COUNT;
    public static final ForgeConfigSpec.BooleanValue SUMMON_LOOKUP;
    public static final ForgeConfigSpec.BooleanValue CREDIT_INDIRECT;
    public static final ForgeConfigSpec.EnumValue<Delivery> DELIVERY;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> BLACKLIST;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> WHITELIST;

    // orb sharing
    public static final ForgeConfigSpec.BooleanValue ORB_ENABLED;
    public static final ForgeConfigSpec.EnumValue<OrbMode> ORB_MODE;
    public static final ForgeConfigSpec.DoubleValue ORB_BONUS;
    public static final ForgeConfigSpec.IntValue ORB_RADIUS;

    // teams (FTB Teams)
    public static final ForgeConfigSpec.BooleanValue TEAMS_ENABLED;
    public static final ForgeConfigSpec.EnumValue<TeamRules.Mode> TEAM_MODE;
    public static final ForgeConfigSpec.BooleanValue USE_BUILT_IN;
    public static final ForgeConfigSpec.BooleanValue USE_FTB;
    public static final ForgeConfigSpec.BooleanValue USE_VANILLA;

    // built-in parties
    public static final ForgeConfigSpec.IntValue PARTY_MAX_SIZE;
    public static final ForgeConfigSpec.IntValue PARTY_INVITE_SECONDS;

    // bosses
    public static final ForgeConfigSpec.BooleanValue BOSS_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> BOSS_ENTITIES;
    public static final ForgeConfigSpec.EnumValue<ModeOverride> BOSS_MODE;
    public static final ForgeConfigSpec.IntValue BOSS_RADIUS;
    public static final ForgeConfigSpec.DoubleValue BOSS_MIN_CONTRIBUTION;
    public static final ForgeConfigSpec.DoubleValue BOSS_GROUP_BONUS_PER_PLAYER;
    public static final ForgeConfigSpec.BooleanValue BOSS_OVERRIDE_WS;
    public static final ForgeConfigSpec.BooleanValue TEAMS_NEARBY;
    public static final ForgeConfigSpec.DoubleValue TEAMS_NEARBY_SHARE;

    // wave survivor
    public static final ForgeConfigSpec.BooleanValue WS_ENABLED;
    public static final ForgeConfigSpec.EnumValue<ModeOverride> WS_MODE;
    public static final ForgeConfigSpec.IntValue WS_RADIUS;
    public static final ForgeConfigSpec.DoubleValue WS_MIN_CONTRIBUTION;
    public static final ForgeConfigSpec.DoubleValue WS_SUPPORT_SHARE;
    public static final ForgeConfigSpec.DoubleValue WS_GROUP_BONUS_PER_PLAYER;
    public static final ForgeConfigSpec.BooleanValue WS_HIDE_MESSAGES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("Party XP Share — every option can also be changed in game: /partyxp set <option> <value>",
                "The file is reloaded automatically when you save it.").push("general");
        ENABLED = b.comment("Master switch for the whole mod.").define("enabled", true);
        LANGUAGE = b.comment("Language of the in-game messages: en or fr.")
                .define("language", "en", o -> o instanceof String s && (s.equals("en") || s.equals("fr")));
        SHOW_MESSAGES = b.comment("Show '+12 XP (35% damage)' in the action bar when a kill is shared.")
                .define("showMessages", true);
        ALLOW_OPT_OUT = b.comment("Players may use /partyxp optout: they receive no shared XP, their kills keep the vanilla drop",
                        "and their damage does not count in other players' shares.")
                .define("allowOptOut", true);
        b.pop();

        b.comment("Kill sharing: when a mob dies, its XP is split between the players who hurt it.").push("killSharing");
        KILL_ENABLED = b.define("enabled", true);
        MODE = b.comment("DAMAGE = split by share of damage dealt (20% damage -> 20% XP)",
                        "EQUAL  = same share for every participant (4 players -> 25% each)",
                        "HYBRID = the killer gets killerBonusPercent, the rest is split by damage")
                .defineEnum("mode", Mode.DAMAGE);
        KILLER_BONUS = b.comment("HYBRID only: % of the XP reserved for the player who lands the killing blow.")
                .defineInRange("killerBonusPercent", 30.0, 0.0, 100.0);
        MIN_CONTRIBUTION = b.comment("Players below this % of the total damage get nothing (stops 'one hit and wait' leeching).",
                        "Only applies to players who hit the mob: nearby FTB teammates are handled by [teams] includeNearbyTeammates.")
                .defineInRange("minContributionPercent", 5.0, 0.0, 100.0);
        SHARE_RADIUS = b.comment("Max distance (blocks) between a participant and the mob when it dies. 0 = no limit (same dimension).")
                .defineInRange("shareRadius", 32, 0, 1024);
        CONTRIBUTION_TIMEOUT = b.comment("A player's damage is forgotten if they have not hit the mob for this many seconds.")
                .defineInRange("contributionTimeoutSeconds", 30, 1, 3600);
        GROUP_BONUS_PER_PLAYER = b.comment("Extra XP (in %) per additional participant, to reward teamwork. 0 = off (total XP is never increased).")
                .defineInRange("groupBonusPerPlayerPercent", 0.0, 0.0, 100.0);
        GROUP_BONUS_MAX = b.comment("Cap of the group bonus (in %).")
                .defineInRange("groupBonusMaxPercent", 50.0, 0.0, 1000.0);
        PETS_COUNT = b.comment("Damage dealt by tamed pets / owned summons counts for their owner.")
                .define("petsCountForOwner", true);
        SUMMON_LOOKUP = b.comment("Summons from mods that are not 'ownable' (e.g. Iron's Spells): look for a public getSummoner() or getOwner()",
                        "method and credit the player it returns. Only used when petsCountForOwner is true.")
                .define("summonOwnerLookup", true);
        CREDIT_INDIRECT = b.comment("Damage with no attacker (fire, poison, wither...) counts for the last player who hit the mob.")
                .define("creditIndirectDamage", true);
        DELIVERY = b.comment("ORBS   = XP orbs appear on each player (Mending works as usual)",
                        "DIRECT = XP is added straight to the player (Mending is still applied)")
                .defineEnum("delivery", Config.Delivery.ORBS);
        BLACKLIST = b.comment("Mobs never shared. Entity ids or tags, e.g. [\"minecraft:wither\", \"#forge:bosses\"]")
                .defineListAllowEmpty("entityBlacklist", List.of(), o -> o instanceof String);
        WHITELIST = b.comment("If not empty, ONLY these mobs are shared. Entity ids or tags.")
                .defineListAllowEmpty("entityWhitelist", List.of(), o -> o instanceof String);
        b.pop();

        b.comment("Orb sharing: when a player picks up an XP orb, nearby players get part of it.",
                "Works for every XP source (mining, smelting, fishing...). Orbs from shared kills are never shared twice.").push("orbSharing");
        ORB_ENABLED = b.define("enabled", false);
        ORB_MODE = b.comment("SPLIT = the orb is split evenly between the picker and nearby players (no extra XP)",
                        "BONUS = the picker keeps everything, nearby players each get bonusPercent of it on top")
                .defineEnum("mode", OrbMode.SPLIT);
        ORB_BONUS = b.comment("BONUS only: % of the orb given to each nearby player.")
                .defineInRange("bonusPercent", 25.0, 0.0, 100.0);
        ORB_RADIUS = b.comment("Radius (blocks) around the picker.")
                .defineInRange("radius", 16, 1, 256);
        b.pop();

        b.comment("Teams: who counts as a teammate. Two players are teammates as soon as one active source says so:",
                "built-in parties (/partyxp party), FTB Teams parties (if installed; personal teams do not count) and vanilla /team.",
                "Applies to kill sharing, orb sharing and the Wave Survivor support share.").push("teams");
        TEAMS_ENABLED = b.comment("Master switch for every team feature.").define("enabled", true);
        USE_BUILT_IN = b.comment("Use Party XP Share's own parties (/partyxp party create, invite...).").define("useBuiltInParties", true);
        USE_FTB = b.comment("Use FTB Teams parties (only when FTB Teams is installed).").define("useFtbTeams", true);
        USE_VANILLA = b.comment("Use vanilla scoreboard teams (/team).").define("useVanillaTeams", true);
        TEAM_MODE = b.comment("AUTO      = the killer has a group -> only teammates share; no group -> everybody who helped shares",
                        "TEAM_ONLY = only players in the same group as the killer share; a player without a group shares with nobody",
                        "OFF       = everybody who helped shares the XP (no team check)",
                        "If the killer is not a player (fire, arrow, pet...), the player who dealt the most damage is the reference.")
                .defineEnum("mode", TeamRules.Mode.AUTO);
        TEAMS_NEARBY = b.comment("Party share: when a mob dies, the killer's FTB teammates within the share radius get a share",
                        "even if they did not hit it (minContributionPercent does not apply to them).",
                        "A kill with a teammate nearby is therefore never a solo kill.")
                .define("includeNearbyTeammates", true);
        TEAMS_NEARBY_SHARE = b.comment("DAMAGE / HYBRID: % of the XP split between those nearby teammates.",
                        "EQUAL: ignored, each of them gets a full equal share.",
                        "In Wave Survivor hordes it replaces the support share for teammates.")
                .defineInRange("teammateSharePercent", 25.0, 0.0, 100.0);
        b.pop();

        b.comment("Built-in parties: /partyxp party create [name], invite <player>, accept, decline, leave, kick <player>, info.").push("party");
        PARTY_MAX_SIZE = b.comment("Maximum number of players in a party.").defineInRange("maxSize", 8, 2, 100);
        PARTY_INVITE_SECONDS = b.comment("An invitation expires after this many seconds.").defineInRange("inviteSeconds", 60, 10, 3600);
        b.pop();

        b.comment("Special rules for bosses. The Ender Dragon is never handled here: its XP appears directly as orbs,",
                "so it is only shared by orb sharing (when enabled).").push("bosses");
        BOSS_ENABLED = b.define("enabled", true);
        BOSS_ENTITIES = b.comment("Mobs treated as bosses. Entity ids or tags.")
                .defineListAllowEmpty("bossEntities", List.of("#forge:bosses", "minecraft:wither", "minecraft:elder_guardian", "minecraft:warden"),
                        o -> o instanceof String);
        BOSS_MODE = b.comment("Mode for bosses. GLOBAL = same as killSharing.mode.").defineEnum("mode", ModeOverride.EQUAL);
        BOSS_RADIUS = b.comment("Share radius for bosses. 0 = no limit.").defineInRange("shareRadius", 96, 0, 1024);
        BOSS_MIN_CONTRIBUTION = b.comment("Minimum contribution for bosses. -1 = same as killSharing.")
                .defineInRange("minContributionPercent", 0.0, -1.0, 100.0);
        BOSS_GROUP_BONUS_PER_PLAYER = b.comment("Group bonus per extra participant for bosses. -1 = same as killSharing.")
                .defineInRange("groupBonusPerPlayerPercent", -1.0, -1.0, 100.0);
        BOSS_OVERRIDE_WS = b.comment("false = a Wave Survivor horde boss uses the [waveSurvivor] rules; true = it uses these boss rules.")
                .define("overrideWaveSurvivor", false);
        b.pop();

        b.comment("Wave Survivor compatibility (only used when Wave Survivor is installed).",
                "These settings apply to horde mobs, bosses and Kingdom units.").push("waveSurvivor");
        WS_ENABLED = b.define("enabled", true);
        WS_MODE = b.comment("Mode for horde mobs. GLOBAL = same as killSharing.mode.")
                .defineEnum("mode", ModeOverride.GLOBAL);
        WS_RADIUS = b.comment("Share radius for horde mobs (arenas are big). 0 = no limit.")
                .defineInRange("shareRadius", 64, 0, 1024);
        WS_MIN_CONTRIBUTION = b.comment("Minimum contribution for horde mobs. -1 = same as killSharing.")
                .defineInRange("minContributionPercent", -1.0, -1.0, 100.0);
        WS_SUPPORT_SHARE = b.comment("% of a horde mob's XP split between nearby players who did NOT hit it",
                        "(builders, healers, players defending elsewhere in the arena). 0 = off.")
                .defineInRange("supportSharePercent", 10.0, 0.0, 100.0);
        WS_GROUP_BONUS_PER_PLAYER = b.comment("Group bonus per extra participant for horde mobs. -1 = same as killSharing.")
                .defineInRange("groupBonusPerPlayerPercent", -1.0, -1.0, 100.0);
        WS_HIDE_MESSAGES = b.comment("Hide the action bar messages for horde mobs (Wave Survivor already uses the action bar).")
                .define("hideMessagesDuringHorde", true);
        b.pop();

        SPEC = b.build();
    }

    private Config() {}

    public static boolean fr() {
        return "fr".equals(LANGUAGE.get());
    }
}
