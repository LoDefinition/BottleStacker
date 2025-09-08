package com.bottlestacker.utils;

import com.bottlestacker.BottleStackerPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

public class MessageUtils {
    
    private final BottleStackerPlugin plugin;

    public MessageUtils(BottleStackerPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean hasAdminPermission(Player player) {
        return player.hasPermission("bottlestacker.admin") || player.hasPermission("bottlestacker.*");
    }

    public void sendAdminMessage(Player player, String message) {
        if (hasAdminPermission(player)) {
            player.sendMessage(ChatColor.AQUA + "[BottleStacker] " + message);
        }
    }

    public void broadcastToAdmins(String message) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (hasAdminPermission(player)) {
                player.sendMessage(ChatColor.AQUA + "[BottleStacker] " + message);
            }
        }
    }

    public void sendDebugMessage(Player player, String message) {
        if (plugin.getConfigManager().isDebugMode() && hasAdminPermission(player)) {
            player.sendMessage(ChatColor.AQUA + "[BottleStacker Debug] " + message);
        }
    }

    public void broadcastDebugToAdmins(String message) {
        if (plugin.getConfigManager().isDebugMode()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (hasAdminPermission(player)) {
                    player.sendMessage(ChatColor.AQUA + "[BottleStacker Debug] " + message);
                }
            }
        }
    }
}