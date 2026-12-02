package com.yoyolegrand.partyxpshare;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * /partyxp preset casual|fair|competitive. Pure table (no Minecraft classes), keyed by the /partyxp set option names.
 * "fair" is not stored here: it is the config defaults of the same keys, so there is only one source for them.
 * Never touches the language, the mob lists, Wave Survivor or boss settings.
 */
public final class Presets {

    private Presets() {}

    /** The only options a preset may change. */
    public static final Set<String> KEYS = Set.of("mode", "minContribution", "radius", "groupBonus", "groupBonusMax",
            "orbSharing", "orbMode", "teammates");

    public static final List<String> NAMES = List.of("casual", "fair", "competitive");

    private static final Map<String, String> CASUAL = new LinkedHashMap<>();
    private static final Map<String, String> COMPETITIVE = new LinkedHashMap<>();

    static {
        CASUAL.put("mode", "equal");
        CASUAL.put("minContribution", "0");
        CASUAL.put("groupBonus", "10");
        CASUAL.put("groupBonusMax", "50");
        CASUAL.put("orbSharing", "true");
        CASUAL.put("orbMode", "split");
        CASUAL.put("teammates", "true");
        CASUAL.put("radius", "48");

        COMPETITIVE.put("mode", "damage");
        COMPETITIVE.put("minContribution", "10");
        COMPETITIVE.put("radius", "24");
        COMPETITIVE.put("teammates", "false");
        COMPETITIVE.put("orbSharing", "false");
        COMPETITIVE.put("groupBonus", "0");
    }

    /** Values of a fixed preset (casual / competitive), or null for "fair" and unknown names. */
    public static Map<String, String> values(String name) {
        return switch (name) {
            case "casual" -> CASUAL;
            case "competitive" -> COMPETITIVE;
            default -> null;
        };
    }

    public static String description(String name, boolean fr) {
        return switch (name) {
            case "casual" -> fr
                    ? "parts égales, pas de seuil, bonus de groupe +10 % (max 50 %), partage des orbes, coéquipiers proches, rayon 48"
                    : "equal shares, no minimum, group bonus +10% (max 50%), orb sharing, nearby teammates, radius 48";
            case "fair" -> fr ? "les réglages par défaut (selon les dégâts, seuil 5 %, rayon 32)"
                    : "the default settings (by damage, 5% minimum, radius 32)";
            case "competitive" -> fr
                    ? "selon les dégâts, seuil 10 %, rayon 24, pas de part aux coéquipiers, pas de partage des orbes, pas de bonus"
                    : "by damage, 10% minimum, radius 24, no teammate share, no orb sharing, no group bonus";
            default -> "";
        };
    }
}
