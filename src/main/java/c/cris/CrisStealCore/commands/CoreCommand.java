package c.cris.CrisStealCore.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

import java.util.*;

public class CoreCommand implements CommandExecutor {
    private final Main plugin;
    public CoreCommand(Main plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            sender.sendMessage(ColorUtils.color("&c&lCrisStealCore &7- &fLifesteal Plugin"));
            sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            sender.sendMessage(ColorUtils.color("&7• &c/hearts &7- Show your current hearts"));
            sender.sendMessage(ColorUtils.color("&7• &c/heart shop &7- Open the heart shop"));
            sender.sendMessage(ColorUtils.color("&7• &c/stats &7- View your statistics"));
            sender.sendMessage(ColorUtils.color("&7• &c/withdrawheart <amount> &7- Convert hearts to items"));
            sender.sendMessage(ColorUtils.color("&7• &c/redeemheart &7- Use a heart item"));
            sender.sendMessage(ColorUtils.color("&7• &c/criscore top &7- View heart leaderboard"));
            sender.sendMessage(ColorUtils.color("&7• &c/criscore list &7- List custom items"));
            sender.sendMessage(ColorUtils.color("&7• &c/criscore help &7- Show this help"));
            sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            return true;
        }

        if (args[0].equalsIgnoreCase("help")) {
            sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            sender.sendMessage(ColorUtils.color("&c&lCrisStealCore &7- &fHelp Menu"));
            sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            sender.sendMessage(ColorUtils.color("&c&lPlayer Commands:"));
            sender.sendMessage(ColorUtils.color("&7  &c/hearts &7- Display your current heart count"));
            sender.sendMessage(ColorUtils.color("&7  &c/heart shop &7- Open the heart shop GUI"));
            sender.sendMessage(ColorUtils.color("&7  &c/stats &7- View your kill/death statistics"));
            sender.sendMessage(ColorUtils.color("&7  &c/withdrawheart <amount> &7- Convert hearts to items"));
            sender.sendMessage(ColorUtils.color("&7  &c/redeemheart &7- Use a heart item to gain hearts"));
            sender.sendMessage(ColorUtils.color("&c&lInformation Commands:"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscore top &7- View top 10 players by hearts"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscore list &7- List all available custom items"));
            sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            return true;
        }

        if (args[0].equalsIgnoreCase("top")) {
            // Build a simple top from loaded data (online only for performance)
            List<UUID> ids = new ArrayList<>();
            plugin.getServer().getOnlinePlayers().forEach(p -> ids.add(p.getUniqueId()));
            ids.sort((a,b) -> Integer.compare(plugin.getPlayerDataManager().getHearts(b), plugin.getPlayerDataManager().getHearts(a)));
            sender.sendMessage(ColorUtils.color("&8[&cCrisSMPCore&8] &7Top Hearts:"));
            int i = 1;
            for (UUID id : ids) {
                String name = plugin.getPlayerDataManager().getPlayerName(id);
                int hearts = plugin.getPlayerDataManager().getHearts(id);
                sender.sendMessage(ColorUtils.color("&7" + (i++) + ". &f" + name + " &8» &c" + hearts));
                if (i > 10) break;
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("list")) {
            try {
                var method = plugin.getItemsManager().getClass().getDeclaredMethod("getItemIds");
                @SuppressWarnings("unchecked")
                var ids = (Collection<String>) method.invoke(plugin.getItemsManager());
                sender.sendMessage(plugin.getLang().msg("admin.list-header").replace("%items%", String.join(", ", ids)));
            } catch (Exception e) {
                sender.sendMessage(ColorUtils.color("&cNo items found."));
            }
            return true;
        }
        return true;
    }
}


