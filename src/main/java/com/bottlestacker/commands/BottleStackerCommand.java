package com.bottlestacker.commands;

import com.bottlestacker.BottleStackerPlugin;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class BottleStackerCommand implements CommandExecutor {
    
    private final BottleStackerPlugin plugin;

    public BottleStackerCommand(BottleStackerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return showHelp(sender);
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "reload":
                return handleReload(sender);
            case "help":
            default:
                return showHelp(sender);
        }
    }

    private boolean handleReload(CommandSender sender) {
        if (!sender.hasPermission("bottlestacker.admin") && !sender.hasPermission("bottlestacker.*")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return true;
        }

        try {
            plugin.getConfigManager().reloadConfig();
            
            if (sender instanceof Player) {
                plugin.getMessageUtils().sendAdminMessage((Player) sender, "Configuration reloaded successfully!");
            } else {
                sender.sendMessage(ChatColor.AQUA + "[BottleStacker] Configuration reloaded successfully!");
            }
            
            // Broadcast to other admins
            if (sender instanceof Player) {
                plugin.getMessageUtils().broadcastToAdmins("Configuration reloaded by " + sender.getName());
            }
            
        } catch (Exception e) {
            sender.sendMessage(ChatColor.RED + "Error reloading configuration: " + e.getMessage());
            plugin.getLogger().severe("Error reloading configuration: " + e.getMessage());
            e.printStackTrace();
        }

        return true;
    }

    private boolean showHelp(CommandSender sender) {
        if (!sender.hasPermission("bottlestacker.admin") && !sender.hasPermission("bottlestacker.*")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return true;
        }

        sender.sendMessage(ChatColor.AQUA + "=== BottleStacker Commands ===");
        sender.sendMessage(ChatColor.AQUA + "/bottlestacker reload" + ChatColor.WHITE + " - Reload the plugin configuration");
        sender.sendMessage(ChatColor.AQUA + "/bottlestacker help" + ChatColor.WHITE + " - Show this help message");
        
        return true;
    }
}