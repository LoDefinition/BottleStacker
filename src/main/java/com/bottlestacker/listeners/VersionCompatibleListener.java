package com.bottlestacker.listeners;

import com.bottlestacker.BottleStackerPlugin;
import com.bottlestacker.utils.AntiDupeUtils;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class VersionCompatibleListener implements Listener {
    
    private final BottleStackerPlugin plugin;
    private final AntiDupeUtils antiDupeUtils;
    private final Map<UUID, Long> lastPickupTime;

    public VersionCompatibleListener(BottleStackerPlugin plugin) {
        this.plugin = plugin;
        this.antiDupeUtils = new AntiDupeUtils(plugin);
        this.lastPickupTime = new HashMap<>();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getEntity();
        Item item = event.getItem();
        ItemStack itemStack = item.getItemStack();
        
        // Work in all game modes: survival, creative, adventure, spectator
        // Only spectator mode should not be able to pick up items, but that's handled by Minecraft itself
        
        if (!plugin.getStackManager().isStackable(itemStack)) {
            return;
        }

        // Anti-spam protection
        UUID playerId = player.getUniqueId();
        long currentTime = System.currentTimeMillis();
        Long lastTime = lastPickupTime.get(playerId);
        
        if (lastTime != null && currentTime - lastTime < 50) {
            return;
        }
        lastPickupTime.put(playerId, currentTime);

        // Validate pickup operation
        if (!antiDupeUtils.validateItemOperation(itemStack, null)) {
            event.setCancelled(true);
            return;
        }

        // Try to stack with existing items in inventory (aggressive merging)
        int originalAmount = itemStack.getAmount();
        int mergedAmount = tryStackInInventory(player, itemStack);
        
        if (mergedAmount > 0) {
            // Some or all items were successfully stacked
            if (mergedAmount == originalAmount) {
                // All items merged, remove the ground item completely
                item.remove();
                event.setCancelled(true);
            } else {
                // Partial merge, update the ground item with remaining amount
                int remainingAmount = originalAmount - mergedAmount;
                ItemStack updatedStack = itemStack.clone();
                updatedStack.setAmount(remainingAmount);
                item.setItemStack(updatedStack);
                event.setCancelled(true);
            }
            
            // Log the operation
            antiDupeUtils.logItemOperation(player.getName(), "pickup", 
                originalAmount, mergedAmount);
        }
    }

    private int tryStackInInventory(Player player, ItemStack itemToAdd) {
        ItemStack[] contents = player.getInventory().getContents();
        int remainingAmount = itemToAdd.getAmount();
        int originalAmount = itemToAdd.getAmount();
        boolean inventoryModified = false;
        
        // First pass: AGGRESSIVE merging - try to add to existing stacks even if inventory appears full
        // This is the key improvement for potion stacking
        for (int i = 0; i < contents.length && remainingAmount > 0; i++) {
            ItemStack slot = contents[i];
            if (slot == null || !plugin.getStackManager().canStack(slot, itemToAdd)) {
                continue;
            }
            
            int maxStack = plugin.getStackManager().getMaxStackSize(slot);
            int canAdd = maxStack - slot.getAmount();
            
            if (canAdd > 0) {
                int addAmount = Math.min(canAdd, remainingAmount);
                slot.setAmount(slot.getAmount() + addAmount);
                remainingAmount -= addAmount;
                inventoryModified = true;
            }
        }
        
        // Second pass: try to place in empty slots only if there are empty slots
        for (int i = 0; i < contents.length && remainingAmount > 0; i++) {
            if (contents[i] == null) {
                ItemStack newStack = itemToAdd.clone();
                int stackAmount = Math.min(remainingAmount, 
                    plugin.getStackManager().getMaxStackSize(itemToAdd));
                newStack.setAmount(stackAmount);
                contents[i] = newStack;
                remainingAmount -= stackAmount;
                inventoryModified = true;
            }
        }
        
        // Update inventory only if modified
        if (inventoryModified) {
            player.getInventory().setContents(contents);
        }
        
        // Return the number of items that were successfully merged
        return originalAmount - remainingAmount;
    }
}