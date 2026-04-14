package com.cireex.stabilizer.util;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.logging.Logger;

/**
 * utility for chat messages and formatting
 */
public class MessageUtil {

    private static final String PREFIX = "&8[&bCireeX&8] &7";

    public static final String PRIMARY = "&b";
    public static final String RESET = "&7";
    public static final String SUCCESS = "&a";
    public static final String ERROR = "&c";
    public static final String WARNING = "&e";

    public static String error(String message) {
        return colorize(PREFIX + ERROR + message);
    }

    public static String success(String message) {
        return colorize(PREFIX + SUCCESS + message);
    }

    public static String info(String message) {
        return colorize(PREFIX + RESET + message);
    }

    public static String warning(String message) {
        return colorize(PREFIX + WARNING + message);
    }

    public static void send(CommandSender sender, String message) {
        sender.sendMessage(colorize(PREFIX + message));
    }

    public static void sendSuccess(CommandSender sender, String message) {
        sender.sendMessage(colorize(PREFIX + "&a" + message));
    }

    public static void sendError(CommandSender sender, String message) {
        sender.sendMessage(colorize(PREFIX + "&c" + message));
    }

    public static void sendWarning(CommandSender sender, String message) {
        sender.sendMessage(colorize(PREFIX + "&e" + message));
    }

    public static void sendHeader(CommandSender sender, String title) {
        sender.sendMessage(colorize("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        sender.sendMessage(colorize("&b&l" + title));
        sender.sendMessage(colorize("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }

    public static void sendDivider(CommandSender sender) {
        sender.sendMessage(colorize("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }

    public static String colorize(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    public static void logBanner(Logger logger) {
        logger.info("╔════════════════════════════════════════╗");
        logger.info("║                                        ║");
        logger.info("║    CireeX Server Stabilizer v1.0.0    ║");
        logger.info("║    High-Performance TPS Controller    ║");
        logger.info("║                                        ║");
        logger.info("╚════════════════════════════════════════╝");
    }

    public static String formatTPS(double tps) {
        String color;
        if (tps >= 19.8) {
            color = "&a";
        } else if (tps >= 19.0) {
            color = "&e";
        } else {
            color = "&c";
        }
        return colorize(color + String.format("%.2f", tps));
    }

    public static String formatMSPT(double mspt) {
        String color;
        if (mspt <= 45) {
            color = "&a";
        } else if (mspt <= 50) {
            color = "&e";
        } else {
            color = "&c";
        }
        return colorize(color + String.format("%.2f", mspt) + "ms");
    }

    public static String formatMemory(int percent) {
        String color;
        if (percent < 80) {
            color = "&a";
        } else if (percent < 90) {
            color = "&e";
        } else {
            color = "&c";
        }
        return colorize(color + percent + "%");
    }

    public static String formatNumber(long number) {
        return String.format("%,d", number);
    }
}
