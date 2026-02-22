package c.cris.CrisStealCore.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import c.cris.CrisStealCore.Main;

public class StatsCommand implements CommandExecutor {
    private final Main plugin;
    public StatsCommand(Main plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Only players."); return true; }
        int hearts = plugin.getPlayerDataManager().getHearts(p.getUniqueId());
        p.sendMessage(plugin.getLang().msg("stats.header"));
        p.sendMessage(plugin.getLang().msg("stats.hearts").replace("%amount%", String.valueOf(hearts)));
        p.sendMessage(plugin.getLang().msg("stats.kills").replace("%amount%", String.valueOf(plugin.getPlayerDataManager().getInt(p.getUniqueId(), "stats.kills"))));
        p.sendMessage(plugin.getLang().msg("stats.deaths").replace("%amount%", String.valueOf(plugin.getPlayerDataManager().getInt(p.getUniqueId(), "stats.deaths"))));
        p.sendMessage(plugin.getLang().msg("stats.stolen").replace("%amount%", String.valueOf(plugin.getPlayerDataManager().getInt(p.getUniqueId(), "stats.stolen"))));
        p.sendMessage(plugin.getLang().msg("stats.lost").replace("%amount%", String.valueOf(plugin.getPlayerDataManager().getInt(p.getUniqueId(), "stats.lost"))));
        return true;
    }
}


