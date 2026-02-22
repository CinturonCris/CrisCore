package c.cris.CrisStealCore.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import c.cris.CrisStealCore.Main;

public class HeartsCommand implements CommandExecutor {

    private final Main plugin;

    public HeartsCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (label.equalsIgnoreCase("hearts")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Only players.");
                return true;
            }
            int hearts = plugin.getPlayerDataManager().getHearts(p.getUniqueId());
            p.sendMessage(plugin.getLang().msg("hearts.you-have").replace("%amount%", String.valueOf(hearts)));
            return true;
        }

        if (label.equalsIgnoreCase("heart")) {
            if (args.length > 0 && args[0].equalsIgnoreCase("shop")) {
                if (sender instanceof Player p) {
                    plugin.getHeartShopGUI().open(p);
                } else {
                    sender.sendMessage("Only players.");
                }
                return true;
            }
            sender.sendMessage(plugin.getLang().msg("general.only-players"));
            return true;
        }
        return true;
    }
}


