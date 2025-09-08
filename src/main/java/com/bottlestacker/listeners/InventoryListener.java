package com.bottlestacker.listeners;

import com.bottlestacker.BottleStackerPlugin;
import com.bottlestacker.utils.AntiDupeUtils;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.ItemStack;

public class InventoryListener implements Listener {
    
    private final BottleStackerPlugin plugin;
    private final AntiDupeUtils antiDupeUtils;

    public InventoryListener(BottleStackerPlugin plugin) {
        this.plugin = plugin;
        this.antiDupeUtils = new AntiDupeUtils(plugin);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.isCancelled()) {
            return;
        }

        ItemStack cursor = event.getCursor();
        ItemStack clicked = event.getCurrentItem();

        // Handle different click types
        switch (event.getClick()) {
            case LEFT:
            case RIGHT:
                handleRegularClick(event, cursor, clicked);
                break;
            case SHIFT_LEFT:
            case SHIFT_RIGHT:
                handleShiftClick(event);
                break;
            case DOUBLE_CLICK:
                handleDoubleClick(event);
                break;
            default:
                break;
        }
    }

    private void handleRegularClick(InventoryClickEvent event, ItemStack cursor, ItemStack clicked) {
        if (cursor == null || clicked == null) {
            return;
        }

        if (!plugin.getStackManager().canStack(cursor, clicked)) {
            return;
        }

        // Validate before stacking
        if (!antiDupeUtils.validateItemOperation(cursor, clicked)) {
            event.setCancelled(true);
            return;
        }

        // Attempt to stack items
        int originalCursorAmount = cursor.getAmount();
        int originalClickedAmount = clicked.getAmount();
        
        ItemStack remaining = plugin.getStackManager().stackItems(clicked, cursor);
        
        // Update cursor
        if (remaining == null) {
            event.setCursor(null);
        } else {
            event.setCursor(remaining);
        }

        // Log the operation for anti-dupe
        antiDupeUtils.logItemOperation(event.getWhoClicked().getName(), 
            "stack", originalCursorAmount + originalClickedAmount, 
            clicked.getAmount() + (remaining != null ? remaining.getAmount() : 0));

        event.setCancelled(true);
    }

    private void handleShiftClick(InventoryClickEvent event) {
        ItemStack clicked = event.getCurrentItem();
        if (!plugin.getStackManager().isStackable(clicked)) {
            return;
        }

        // Validate the operation
        if (!antiDupeUtils.validateItemOperation(clicked, null)) {
            event.setCancelled(true);
            return;
        }

        // Let the event proceed but monitor for issues
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            // Verify inventory integrity after the shift-click
            antiDupeUtils.verifyInventoryIntegrity(event.getWhoClicked().getInventory());
        });
    }

    private void handleDoubleClick(InventoryClickEvent event) {
        ItemStack cursor = event.getCursor();
        if (!plugin.getStackManager().isStackable(cursor)) {
            return;
        }

        // Validate the operation
        if (!antiDupeUtils.validateItemOperation(cursor, null)) {
            event.setCancelled(true);
            return;
        }

        // Custom double-click logic for stackable items
        int maxStackSize = plugin.getStackManager().getMaxStackSize(cursor);
        if (cursor.getAmount() >= maxStackSize) {
            return; // Already at max stack
        }

        // Collect similar items from inventory
        int totalCollected = collectSimilarItems(event, cursor, maxStackSize);
        
        if (totalCollected > 0) {
            event.setCancelled(true);
        }
    }

    private int collectSimilarItems(InventoryClickEvent event, ItemStack cursor, int maxStackSize) {
        int collected = 0;
        int needed = maxStackSize - cursor.getAmount();
        
        for (int i = 0; i < event.getInventory().getSize(); i++) {
            if (needed <= 0) break;
            
            ItemStack item = event.getInventory().getItem(i);
            if (item == null || !plugin.getStackManager().canStack(cursor, item)) {
                continue;
            }
            
            int takeAmount = Math.min(needed, item.getAmount());
            item.setAmount(item.getAmount() - takeAmount);
            
            if (item.getAmount() <= 0) {
                event.getInventory().setItem(i, null);
            }
            
            cursor.setAmount(cursor.getAmount() + takeAmount);
            collected += takeAmount;
            needed -= takeAmount;
        }
        
        return collected;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        // Verify inventory integrity when closing
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            antiDupeUtils.verifyInventoryIntegrity(event.getPlayer().getInventory());
        });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        // Handle dragging of stackable items
        ItemStack draggedItem = event.getOldCursor();
        
        if (!plugin.getStackManager().isStackable(draggedItem)) {
            return;
        }

        // Validate drag operation
        if (!antiDupeUtils.validateItemOperation(draggedItem, null)) {
            event.setCancelled(true);
            return;
        }

        // Custom drag logic for stackable items
        handleCustomDrag(event);
    }

    private void handleCustomDrag(InventoryDragEvent event) {
        ItemStack draggedItem = event.getOldCursor();
        int maxStackSize = plugin.getStackManager().getMaxStackSize(draggedItem);
        
        // Cancel if trying to create stacks larger than allowed
        for (Integer slot : event.getRawSlots()) {
            ItemStack slotItem = event.getInventory().getItem(slot);
            if (slotItem != null && plugin.getStackManager().canStack(draggedItem, slotItem)) {
                int newAmount = slotItem.getAmount() + 1; // Assuming 1 item per slot in drag
                if (newAmount > maxStackSize) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }
}