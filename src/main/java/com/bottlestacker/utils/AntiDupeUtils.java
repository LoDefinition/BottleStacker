package com.bottlestacker.utils;

import com.bottlestacker.BottleStackerPlugin;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AntiDupeUtils {
    
    private final BottleStackerPlugin plugin;
    private final Map<String, Long> lastOperationTime;
    private final Map<String, Integer> operationCount;
    private static final long OPERATION_COOLDOWN = 50; // 50ms between operations
    private static final int MAX_OPERATIONS_PER_SECOND = 20;

    public AntiDupeUtils(BottleStackerPlugin plugin) {
        this.plugin = plugin;
        this.lastOperationTime = new ConcurrentHashMap<>();
        this.operationCount = new ConcurrentHashMap<>();
        
        // Clean up old data every 30 seconds
        plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, 
            this::cleanupOldData, 600L, 600L);
    }

    public boolean validateItemOperation(ItemStack item1, ItemStack item2) {
        if (item1 == null) {
            return false;
        }

        // Check for invalid item amounts
        if (item1.getAmount() <= 0 || item1.getAmount() > 2304) { // 36 * 64 max possible
            plugin.getLogger().warning("Invalid item amount detected: " + item1.getAmount());
            return false;
        }

        if (item2 != null && (item2.getAmount() <= 0 || item2.getAmount() > 2304)) {
            plugin.getLogger().warning("Invalid item amount detected: " + item2.getAmount());
            return false;
        }

        // Check stack limits
        if (!plugin.getStackManager().isValidStackSize(item1, item1.getAmount())) {
            return false;
        }

        if (item2 != null && !plugin.getStackManager().isValidStackSize(item2, item2.getAmount())) {
            return false;
        }

        return true;
    }

    public boolean isOperationAllowed(String playerName) {
        long currentTime = System.currentTimeMillis();
        String key = playerName.toLowerCase();
        
        // Check operation cooldown
        Long lastTime = lastOperationTime.get(key);
        if (lastTime != null && currentTime - lastTime < OPERATION_COOLDOWN) {
            return false;
        }

        // Check operation rate limit
        Integer count = operationCount.get(key);
        if (count == null) {
            count = 0;
        }

        if (count >= MAX_OPERATIONS_PER_SECOND) {
            plugin.getLogger().warning("Player " + playerName + " exceeded operation rate limit");
            return false;
        }

        // Update tracking
        lastOperationTime.put(key, currentTime);
        operationCount.put(key, count + 1);
        
        return true;
    }

    public void logItemOperation(String playerName, String operation, int beforeAmount, int afterAmount) {
        if (plugin.getConfigManager().isDebugMode()) {
            String message = String.format("Player %s performed %s: %d -> %d items", 
                playerName, operation, beforeAmount, afterAmount);
            plugin.getLogger().info(message);
            plugin.getMessageUtils().broadcastDebugToAdmins(message);
        }

        // Validate the operation result
        if (beforeAmount > 0 && afterAmount <= 0) {
            plugin.getLogger().warning("Possible item loss detected for player " + playerName + 
                ": " + beforeAmount + " -> " + afterAmount);
        } else if (afterAmount > beforeAmount * 2) {
            plugin.getLogger().warning("Possible item duplication detected for player " + playerName + 
                ": " + beforeAmount + " -> " + afterAmount);
        }
    }

    public void verifyInventoryIntegrity(Inventory inventory) {
        if (inventory == null) {
            return;
        }

        boolean foundIssue = false;
        ItemStack[] contents = inventory.getContents();
        
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item == null || !plugin.getStackManager().isStackable(item)) {
                continue;
            }

            // Check for oversized stacks
            int maxStackSize = plugin.getStackManager().getMaxStackSize(item);
            if (item.getAmount() > maxStackSize) {
                plugin.getLogger().warning("Found oversized stack: " + item.getType() + 
                    " amount: " + item.getAmount() + " (max: " + maxStackSize + ")");
                
                // Fix the stack size
                item.setAmount(maxStackSize);
                foundIssue = true;
            }

            // Check for invalid amounts
            if (item.getAmount() <= 0) {
                plugin.getLogger().warning("Found invalid item stack with amount: " + item.getAmount());
                contents[i] = null;
                foundIssue = true;
            }
        }

        if (foundIssue) {
            inventory.setContents(contents);
            plugin.getLogger().info("Fixed inventory integrity issues");
        }
    }

    public boolean detectDuplicationAttempt(ItemStack before, ItemStack after) {
        if (before == null || after == null) {
            return false;
        }

        // Check if amount increased suspiciously
        if (after.getAmount() > before.getAmount() * 2) {
            plugin.getLogger().severe("Possible duplication attempt detected: " + 
                before.getAmount() + " -> " + after.getAmount());
            return true;
        }

        return false;
    }

    public void handleSuspiciousActivity(String playerName, String reason) {
        String message = "Suspicious activity detected for player " + playerName + ": " + reason;
        plugin.getLogger().warning(message);
        plugin.getMessageUtils().broadcastToAdmins("⚠ " + message);
    }

    private void cleanupOldData() {
        long currentTime = System.currentTimeMillis();
        
        // Clean up operation counts (reset every second)
        lastOperationTime.entrySet().removeIf(entry -> 
            currentTime - entry.getValue() > 1000);
        
        // Reset operation counts
        operationCount.clear();
    }

    public void validatePlayerInventory(String playerName, Inventory inventory) {
        if (!isOperationAllowed(playerName)) {
            handleSuspiciousActivity(playerName, "Too many rapid operations");
            return;
        }

        verifyInventoryIntegrity(inventory);
        
        // Count total stackable items for sanity check
        int totalStackableItems = 0;
        for (ItemStack item : inventory.getContents()) {
            if (item != null && plugin.getStackManager().isStackable(item)) {
                totalStackableItems += item.getAmount();
            }
        }

        // Log if player has an unusual amount of stackable items
        if (totalStackableItems > 2304) { // More than 36 full stacks
            handleSuspiciousActivity(playerName, 
                "Unusually high amount of stackable items: " + totalStackableItems);
        }
    }
}