package com.cireex.stabilizer.services;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import com.cireex.stabilizer.util.SafetyValidator;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * handles merging nearby items to save on entity count
 */
public class ItemOptimizer implements StabilizerService {

    private final StabilizerPlugin plugin;
    private BukkitTask mergeTask;

    public ItemOptimizer(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        if (!plugin.getConfigManager().isItemMergingEnabled()) {
            plugin.getLogger().info("Item merging is disabled in config");
            return;
        }

        plugin.getLogger().info("Starting item optimization...");

        int interval = plugin.getConfigManager().getItemMergeCheckInterval();
        mergeTask = Bukkit.getScheduler().runTaskTimer(plugin, this::performItemMerging,
                interval, interval);
    }

    @Override
    public void disable() {
        if (mergeTask != null) {
            mergeTask.cancel();
        }
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void performItemMerging() {
        int mergedCount = 0;

        for (World world : Bukkit.getWorlds()) {
            if (plugin.getConfigManager().isWorldProtected(world.getName())) {
                continue;
            }

            List<Item> items = new ArrayList<>();
            for (org.bukkit.entity.Entity entity : world.getEntities()) {
                if (entity instanceof Item) {
                    items.add((Item) entity);
                }
            }

            mergedCount += mergeItems(items);
        }

        if (mergedCount > 0 && plugin.getConfigManager().shouldLogAllActions()) {
            plugin.getLogger().info("Merged " + mergedCount + " items");
        }
    }

    private int mergeItems(List<Item> items) {
        int mergedCount = 0;
        Set<String> protectedItems = plugin.getConfigManager().getProtectedItems();
        double mergeRadius = plugin.getConfigManager().getItemMergeRadius();

        for (int i = 0; i < items.size(); i++) {
            Item item1 = items.get(i);

            if (!item1.isValid() || item1.isDead()) {
                continue;
            }

            if (isProtectedItem(item1, protectedItems)) {
                continue;
            }

            // avoid merging near players (prob PvP loot)
            if (SafetyValidator.isNearPlayers(item1.getLocation())) {
                continue;
            }

            ItemStack stack1 = item1.getItemStack();

            for (int j = i + 1; j < items.size(); j++) {
                Item item2 = items.get(j);

                if (!item2.isValid() || item2.isDead()) {
                    continue;
                }

                ItemStack stack2 = item2.getItemStack();

                if (canMerge(item1, item2, stack1, stack2, mergeRadius)) {
                    int newAmount = stack1.getAmount() + stack2.getAmount();
                    int maxStackSize = stack1.getMaxStackSize();

                    if (newAmount <= maxStackSize) {
                        stack1.setAmount(newAmount);
                        item1.setItemStack(stack1);
                        item2.remove();
                        mergedCount++;
                    } else {
                        stack1.setAmount(maxStackSize);
                        item1.setItemStack(stack1);
                        stack2.setAmount(newAmount - maxStackSize);
                        item2.setItemStack(stack2);
                    }
                }
            }
        }

        return mergedCount;
    }

    private boolean canMerge(Item item1, Item item2, ItemStack stack1, ItemStack stack2, double radius) {
        if (stack1.getType() != stack2.getType()) {
            return false;
        }

        if (item1.getLocation().distance(item2.getLocation()) > radius) {
            return false;
        }

        if (stack1.getDurability() != stack2.getDurability()) {
            return false;
        }

        if (!stack1.getEnchantments().equals(stack2.getEnchantments())) {
            return false;
        }

        if (stack1.hasItemMeta() != stack2.hasItemMeta()) {
            return false;
        }

        if (stack1.hasItemMeta() && !stack1.getItemMeta().equals(stack2.getItemMeta())) {
            return false;
        }

        return true;
    }

    private boolean isProtectedItem(Item item, Set<String> protectedItems) {
        Material material = item.getItemStack().getType();
        return protectedItems.contains(material.name());
    }

    public int getItemCount(Location location, double radius) {
        int count = 0;

        for (org.bukkit.entity.Entity entity : location.getWorld().getEntities()) {
            if (entity instanceof Item) {
                if (entity.getLocation().distance(location) <= radius) {
                    count++;
                }
            }
        }

        return count;
    }
}
