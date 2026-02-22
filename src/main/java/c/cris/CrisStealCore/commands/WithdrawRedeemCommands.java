package c.cris.CrisStealCore.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

public class WithdrawRedeemCommands implements CommandExecutor {
    private final Main plugin;
    public WithdrawRedeemCommands(Main plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage(plugin.getLang().msg("general.players-only")); return true; }
        if (label.equalsIgnoreCase("withdrawheart")) {
            if (args.length < 1) { p.sendMessage(plugin.getLang().msg("usage.withdrawheart")); return true; }
            int amount = Integer.parseInt(args[0]);
            int hearts = plugin.getPlayerDataManager().getHearts(p.getUniqueId());
            if (amount <= 0 || hearts - amount < plugin.getMainConfig().getInt("lifesteal.min-hearts", 2)) {
                p.sendMessage(plugin.getLang().msg("withdraw.not-enough-hearts"));
                return true;
            }
            plugin.getPlayerDataManager().setHearts(p.getUniqueId(), hearts - amount);
            plugin.getLifeStealManager().applyMaxHealth(p, hearts - amount);
            plugin.getItemsManager().give(p, plugin.getMainConfig().getString("withdraw.heart-item-id", "heart_1"), amount);
            p.sendMessage(plugin.getLang().msg("withdraw.success").replace("%amount%", String.valueOf(amount)));
            return true;
        }
        if (label.equalsIgnoreCase("redeemheart")) {
            String itemId = plugin.getMainConfig().getString("redeem.heart-item-id", "heart_1");
            // Search inventory for the matching custom item id and remove 1
            int removed = 0;
            for (int i = 0; i < p.getInventory().getSize() && removed < 1; i++) {
                org.bukkit.inventory.ItemStack stack = p.getInventory().getItem(i);
                if (stack == null || !stack.hasItemMeta()) continue;
                String id = stack.getItemMeta().getPersistentDataContainer().get(
                    new org.bukkit.NamespacedKey(plugin, "cris_item_id"),
                    org.bukkit.persistence.PersistentDataType.STRING
                );
                if (itemId.equals(id)) {
                    if (stack.getAmount() > 1) {
                        stack.setAmount(stack.getAmount() - 1);
                    } else {
                        p.getInventory().setItem(i, null);
                    }
                    removed = 1;
                }
            }
            if (removed == 0) {
                p.sendMessage(plugin.getLang().msg("redeem.no-item"));
                return true;
            }
            int current = plugin.getPlayerDataManager().getHearts(p.getUniqueId());
            int add = 1;
            // Respect max hearts clamp if configured
            int maxHearts = plugin.getMainConfig().getInt("settings.hearts.max", -1);
            boolean clamp = plugin.getMainConfig().getBoolean("settings.hearts.clamp-non-admin", true);
            int target = current + add;
            if (clamp && maxHearts > 0 && target > maxHearts) target = maxHearts;
            plugin.getPlayerDataManager().setHearts(p.getUniqueId(), target);
            plugin.getLifeStealManager().applyMaxHealth(p, target);
            p.sendMessage(plugin.getLang().msg("redeem.success").replace("%amount%", String.valueOf(target - current)));
            return true;
        }
        return true;
    }
}


