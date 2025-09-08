package com.bottlestacker.managers;

import com.bottlestacker.BottleStackerPlugin;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionType;

import java.util.HashSet;
import java.util.Set;

public class StackManager {
    
    private final BottleStackerPlugin plugin;
    private final Set<Material> stackableMaterials;

    public StackManager(BottleStackerPlugin plugin) {
        this.plugin = plugin;
        this.stackableMaterials = new HashSet<>();
        initializeStackableMaterials();
    }

    private void initializeStackableMaterials() {
        // Add all bottle and potion materials that should be stackable
        stackableMaterials.add(Material.GLASS_BOTTLE);
        stackableMaterials.add(Material.POTION);
        
        // Check for 1.12.2+ materials
        try {
            stackableMaterials.add(Material.valueOf("SPLASH_POTION"));
            stackableMaterials.add(Material.valueOf("LINGERING_POTION"));
        } catch (IllegalArgumentException e) {
            // Materials don't exist in this version
        }
        
        // Add water bottle (it's a potion with water type)
        stackableMaterials.add(Material.POTION);
    }

    public boolean isStackable(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }
        
        return stackableMaterials.contains(item.getType()) || isCustomPotion(item);
    }

    private boolean isCustomPotion(ItemStack item) {
        // Check if it's a custom potion (could be from plugins like Brewery, Disease, etc.)
        if (item.hasItemMeta() && item.getItemMeta() instanceof PotionMeta) {
            return true;
        }
        return false;
    }

    public boolean canStack(ItemStack item1, ItemStack item2) {
        if (!isStackable(item1) || !isStackable(item2)) {
            return false;
        }
        
        if (item1.getType() != item2.getType()) {
            return false;
        }
        
        // Check if both items have the same metadata (potion effects, custom names, etc.)
        return item1.isSimilar(item2);
    }

    public int getMaxStackSize(ItemStack item) {
        if (!isStackable(item)) {
            return item.getMaxStackSize();
        }
        
        return plugin.getConfigManager().getStackLimit(item.getType());
    }

    public ItemStack stackItems(ItemStack target, ItemStack source) {
        if (!canStack(target, source)) {
            return source;
        }
        
        int maxStackSize = getMaxStackSize(target);
        int totalAmount = target.getAmount() + source.getAmount();
        
        if (totalAmount <= maxStackSize) {
            // All items can fit in the target stack
            target.setAmount(totalAmount);
            return null; // Source is completely consumed
        } else {
            // Partial stacking
            target.setAmount(maxStackSize);
            source.setAmount(totalAmount - maxStackSize);
            return source; // Return the remaining items
        }
    }

    public void updateItemStackSize(ItemStack item) {
        if (isStackable(item)) {
            int maxStackSize = getMaxStackSize(item);
            if (item.getAmount() > maxStackSize) {
                item.setAmount(maxStackSize);
            }
        }
    }

    public boolean isValidStackSize(ItemStack item, int amount) {
        if (!isStackable(item)) {
            return amount <= item.getMaxStackSize();
        }
        
        return amount <= getMaxStackSize(item) && amount > 0;
    }

    public ItemStack[] splitStack(ItemStack item, int maxStackSize) {
        if (item.getAmount() <= maxStackSize) {
            return new ItemStack[]{item};
        }
        
        int totalAmount = item.getAmount();
        int numStacks = (totalAmount + maxStackSize - 1) / maxStackSize; // Ceiling division
        ItemStack[] stacks = new ItemStack[numStacks];
        
        for (int i = 0; i < numStacks; i++) {
            int stackAmount = Math.min(maxStackSize, totalAmount - (i * maxStackSize));
            stacks[i] = item.clone();
            stacks[i].setAmount(stackAmount);
        }
        
        return stacks;
    }
}