package com.bottlestacker;

import com.bottlestacker.commands.BottleStackerCommand;
import com.bottlestacker.config.ConfigManager;
import com.bottlestacker.listeners.InventoryListener;
import com.bottlestacker.listeners.ItemListener;
import com.bottlestacker.listeners.VersionCompatibleListener;
import com.bottlestacker.managers.StackManager;
import com.bottlestacker.utils.MessageUtils;
import com.bottlestacker.utils.PluginValidator;
import org.bukkit.ChatColor;
import org.bukkit.plugin.java.JavaPlugin;

public class BottleStackerPlugin extends JavaPlugin {

    private static BottleStackerPlugin instance;
    private ConfigManager configManager;
    private StackManager stackManager;
    private MessageUtils messageUtils;

    @Override
    public void onEnable() {
        instance = this;
        
        // Initialize components
        this.configManager = new ConfigManager(this);
        this.stackManager = new StackManager(this);
        this.messageUtils = new MessageUtils(this);
        
        // Load configuration
        configManager.loadConfig();
        
        // Register listeners
        getServer().getPluginManager().registerEvents(new InventoryListener(this), this);
        
        // Register version-appropriate pickup listener
        try {
            // Try to use newer EntityPickupItemEvent (1.12+)
            Class.forName("org.bukkit.event.entity.EntityPickupItemEvent");
            getServer().getPluginManager().registerEvents(new VersionCompatibleListener(this), this);
            getLogger().info("Using EntityPickupItemEvent for item pickup handling");
        } catch (ClassNotFoundException e) {
            // Fall back to legacy PlayerPickupItemEvent
            getServer().getPluginManager().registerEvents(new ItemListener(this), this);
            getLogger().info("Using PlayerPickupItemEvent for item pickup handling");
        }
        
        // Register commands
        getCommand("bottlestacker").setExecutor(new BottleStackerCommand(this));
        
        // Validate plugin functionality
        PluginValidator validator = new PluginValidator(this);
        getServer().getScheduler().runTaskLater(this, validator::runAllValidations, 20L);
        
        // Send load message to console and admins
        messageUtils.broadcastToAdmins(ChatColor.AQUA + "BottleStacker v" + getDescription().getVersion() + " has been enabled!");
        getLogger().info("BottleStacker v" + getDescription().getVersion() + " has been enabled!");
    }

    @Override
    public void onDisable() {
        messageUtils.broadcastToAdmins(ChatColor.AQUA + "BottleStacker has been disabled!");
        getLogger().info("BottleStacker has been disabled!");
        instance = null;
    }

    public static BottleStackerPlugin getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public StackManager getStackManager() {
        return stackManager;
    }

    public MessageUtils getMessageUtils() {
        return messageUtils;
    }
}