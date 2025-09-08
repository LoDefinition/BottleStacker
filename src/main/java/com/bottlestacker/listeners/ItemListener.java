package com.bottlestacker.listeners;

import com.bottlestacker.BottleStackerPlugin;
import com.bottlestacker.utils.AntiDupeUtils;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ItemListener implements Listener {
    
    private final BottleStackerPlugin plugin;
    private final AntiDupeUtils antiDupeUtils;
    private final Map<UUID, Long> lastPickupTime;

    public ItemListener(BottleStackerPlugin plugin) {
        this.plugin = plugin;
        this.antiDupeUtils = new AntiDupeUtils(plugin);
        this.lastPickupTime = new HashMap<>();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerPickupItem(PlayerPickupItemEvent event) {
        Item item = event.getItem();
        ItemStack itemStack = item.getItemStack();
        Player player = event.getPlayer();
        
        // Work in all game modes: survival, creative, adventure, spectator
        // Only spectator mode should not be able to pick up items, but that's handled by Minecraft itself
        
        if (!plugin.getStackManager().isStackable(itemStack)) {
            return;
        }

        // Anti-spam protection
        UUID playerId = player.getUniqueId();
        long currentTime = System.currentTimeMillis();
        Long lastTime = lastPickupTime.get(playerId);
        
        if (lastTime != null && currentTime - lastTime < 50) { // 50ms cooldown
            return; // Ignore rapid pickups to prevent spam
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

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        ItemStack itemStack = event.getItemDrop().getItemStack();
        Player player = event.getPlayer();
        
        if (!plugin.getStackManager().isStackable(itemStack)) {
            return;
        }

        // Validate drop operation
        if (!antiDupeUtils.validateItemOperation(itemStack, null)) {
            event.setCancelled(true);
            return;
        }

        // Ensure dropped item doesn't exceed stack limits
        int maxStackSize = plugin.getStackManager().getMaxStackSize(itemStack);
        if (itemStack.getAmount() > maxStackSize) {
            // Split the item into multiple drops
            ItemStack[] stacks = plugin.getStackManager().splitStack(itemStack, maxStackSize);
            
            event.setCancelled(true); // Cancel original drop
            
            // Drop each stack separately - ground stacking will handle combining them
            for (ItemStack stack : stacks) {
                player.getWorld().dropItemNaturally(player.getLocation(), stack);
            }
            
            // Log the operation
            antiDupeUtils.logItemOperation(player.getName(), "drop", 
                itemStack.getAmount(), itemStack.getAmount());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onItemMerge(ItemMergeEvent event) {
        // Let vanilla Minecraft handle ground item merging naturally
        // We only handle inventory-based merging on pickup
        // No need to cancel or modify vanilla ground merging
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        
        // Verify and fix inventory on join
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            antiDupeUtils.verifyInventoryIntegrity(player.getInventory());
            fixInventoryStackSizes(player);
        }, 20L); // Wait 1 second after join
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        
        // Clean up tracking data
        lastPickupTime.remove(playerId);
        
        // Final inventory verification
        antiDupeUtils.verifyInventoryIntegrity(player.getInventory());
        fixInventoryStackSizes(player);
    }

    private void fixInventoryStackSizes(Player player) {
        boolean modified = false;
        ItemStack[] contents = player.getInventory().getContents();
        
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item == null || !plugin.getStackManager().isStackable(item)) {
                continue;
            }
            
            int maxStackSize = plugin.getStackManager().getMaxStackSize(item);
            if (item.getAmount() > maxStackSize) {
                // Split oversized stacks
                ItemStack[] stacks = plugin.getStackManager().splitStack(item, maxStackSize);
                contents[i] = stacks[0]; // Put first stack in current slot
                modified = true;
                
                // Try to place remaining stacks in inventory
                for (int j = 1; j < stacks.length; j++) {
                    boolean placed = false;
                    for (int k = 0; k < contents.length; k++) {
                        if (contents[k] == null) {
                            contents[k] = stacks[j];
                            placed = true;
                            break;
                        }
                    }
                    
                    // If can't place in inventory, drop it
                    if (!placed) {
                        player.getWorld().dropItemNaturally(player.getLocation(), stacks[j]);
                    }
                }
            }
        }
        
        if (modified) {
            player.getInventory().setContents(contents);
            
            if (plugin.getMessageUtils().hasAdminPermission(player)) {
                plugin.getMessageUtils().sendDebugMessage(player, 
                    "Fixed oversized stacks in your inventory");
            }
        }
    }
}