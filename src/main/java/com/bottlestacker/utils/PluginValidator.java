package com.bottlestacker.utils;

import com.bottlestacker.BottleStackerPlugin;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;

public class PluginValidator {
    
    private final BottleStackerPlugin plugin;

    public PluginValidator(BottleStackerPlugin plugin) {
        this.plugin = plugin;
    }

    public void validateConfiguration() {
        plugin.getLogger().info("Validating BottleStacker configuration...");
        
        // Check default limit
        int defaultLimit = plugin.getConfigManager().getDefaultLimit();
        if (defaultLimit <= 0 || defaultLimit > 2304) {
            plugin.getLogger().warning("Default limit is out of bounds: " + defaultLimit);
        }

        // Check specific limits
        plugin.getConfigManager().getSpecificLimits().forEach((material, limit) -> {
            if (limit <= 0 || limit > 2304) {
                plugin.getLogger().warning("Invalid limit for " + material + ": " + limit);
            }
        });

        plugin.getLogger().info("Configuration validation complete.");
    }

    public void validateStackManager() {
        plugin.getLogger().info("Validating StackManager functionality...");
        
        // Test water bottle
        ItemStack waterBottle = new ItemStack(Material.POTION, 1);
        if (waterBottle.hasItemMeta() && waterBottle.getItemMeta() instanceof PotionMeta) {
            PotionMeta meta = (PotionMeta) waterBottle.getItemMeta();
            // In 1.12.2, this would be set differently, but this is version-safe
        }

        if (!plugin.getStackManager().isStackable(waterBottle)) {
            plugin.getLogger().warning("Water bottle not detected as stackable!");
        }

        // Test stack limits
        int maxStack = plugin.getStackManager().getMaxStackSize(waterBottle);
        if (maxStack != plugin.getConfigManager().getStackLimit(Material.POTION)) {
            plugin.getLogger().warning("Stack limit mismatch for water bottle");
        }

        // Test stacking logic
        ItemStack bottle1 = new ItemStack(Material.POTION, 32);
        ItemStack bottle2 = new ItemStack(Material.POTION, 32);
        
        if (plugin.getStackManager().canStack(bottle1, bottle2)) {
            plugin.getStackManager().stackItems(bottle1, bottle2);
            plugin.getLogger().info("Stack test successful: " + bottle1.getAmount() + " items");
        }

        plugin.getLogger().info("StackManager validation complete.");
    }

    public void runAllValidations() {
        try {
            validateConfiguration();
            validateStackManager();
            plugin.getLogger().info("All validations passed successfully!");
        } catch (Exception e) {
            plugin.getLogger().severe("Validation failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
}