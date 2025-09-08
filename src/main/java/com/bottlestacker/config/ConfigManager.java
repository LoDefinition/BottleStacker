package com.bottlestacker.config;

import com.bottlestacker.BottleStackerPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashMap;
import java.util.Map;

public class ConfigManager {
    
    private final BottleStackerPlugin plugin;
    private FileConfiguration config;
    private int defaultLimit;
    private Map<Material, Integer> specificLimits;
    private boolean debugMode;

    public ConfigManager(BottleStackerPlugin plugin) {
        this.plugin = plugin;
        this.specificLimits = new HashMap<>();
    }

    public void loadConfig() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        config = plugin.getConfig();
        
        // Load default limit
        defaultLimit = config.getInt("default-limit", 64);
        
        // Load specific limits
        specificLimits.clear();
        if (config.isConfigurationSection("specific-limits")) {
            boolean isLegacy = plugin.getServer().getVersion().contains("1.12.2");
            for (String materialName : config.getConfigurationSection("specific-limits").getKeys(false)) {
                Material material = null;
                if (isLegacy) {
                    try {
                        material = Material.valueOf(materialName.toUpperCase());
                    } catch (IllegalArgumentException e) {
                        plugin.getLogger().warning("Invalid material in config: " + materialName);
                    }
                } else {
                    material = Material.matchMaterial(materialName);
                    if (material == null) {
                        plugin.getLogger().warning("Invalid material in config: " + materialName);
                    }
                }
                if (material != null) {
                    int limit = config.getInt("specific-limits." + materialName);
                    specificLimits.put(material, limit);
                }
            }
        }
        
        // Load debug mode
        debugMode = config.getBoolean("debug", false);
    }

    public void reloadConfig() {
        loadConfig();
    }

    public int getDefaultLimit() {
        return defaultLimit;
    }

    public int getStackLimit(Material material) {
        return specificLimits.getOrDefault(material, defaultLimit);
    }

    public boolean isDebugMode() {
        return debugMode;
    }

    public Map<Material, Integer> getSpecificLimits() {
        return new HashMap<>(specificLimits);
    }

    public int getMaxStackCheckGroups() {
        return config.getInt("max-stack-check-groups", 5);
    }
    
    public int getMaxItemsPerCheck() {
        return config.getInt("max-items-per-check", 50);
    }
}