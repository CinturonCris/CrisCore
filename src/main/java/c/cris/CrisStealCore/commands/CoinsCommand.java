package c.cris.CrisStealCore.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

public class CoinsCommand implements CommandExecutor {

    private final Main plugin;

    public CoinsCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ColorUtils.color("&cThis command can only be used by players."));
            return true;
        }

        // Check if coins system is enabled
        if (!plugin.getConfig().getBoolean("settings.economy.use-coins", true)) {
            String disabledMsg = plugin.getConfig().getString("coins.messages.disabled", "&cCoins system is disabled.");
            player.sendMessage(ColorUtils.color(disabledMsg));
            return true;
        }

        // Get player's balance
        double balance = plugin.getCurrencyManager().getBalance(player.getUniqueId());
        String formattedBalance = plugin.getCurrencyManager().formatAmount(balance);
        
        // Get currency name and symbol from config
        String currencyName = plugin.getConfig().getString("coins.name", "Coins");
        String symbol = plugin.getConfig().getString("coins.symbol", "⛁");
        
        // Get messages from coins.yml
        String header = plugin.getConfig().getString("coins.messages.balance-header", "&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        String title = plugin.getConfig().getString("coins.messages.balance-title", "&6&l%currency% &7Balance")
                .replace("%currency%", currencyName);
        String amount = plugin.getConfig().getString("coins.messages.balance-amount", "&7Your balance: &6%symbol% %amount%")
                .replace("%symbol%", symbol)
                .replace("%amount%", formattedBalance);
        String footer = plugin.getConfig().getString("coins.messages.balance-footer", "&7Use &f/heart shop &7to spend your coins!");
        String separator = plugin.getConfig().getString("coins.messages.balance-separator", "&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        
        // Send balance message
        player.sendMessage(ColorUtils.color(header));
        player.sendMessage(ColorUtils.color(title));
        player.sendMessage(ColorUtils.color(""));
        player.sendMessage(ColorUtils.color(amount));
        player.sendMessage(ColorUtils.color(""));
        player.sendMessage(ColorUtils.color(footer));
        player.sendMessage(ColorUtils.color(separator));

        return true;
    }
}
