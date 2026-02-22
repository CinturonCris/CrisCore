package c.cris.CrisStealCore.messages;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

public class WelcomeMessageManager implements Listener {

    private final Main plugin;

    public WelcomeMessageManager(Main plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!plugin.getConfig().getBoolean("messages.enable-welcome", true)) {
            return;
        }

        Player player = event.getPlayer();
        String playerName = player.getName();
        
        // Check if it's first join
        boolean isFirstJoin = !plugin.getPlayerDataManager().getPlayerDataFile(player.getUniqueId()).exists();
        
        if (isFirstJoin) {
            sendFirstJoinMessage(player);
        } else {
            sendWelcomeBackMessage(player);
        }
    }

    private void sendFirstJoinMessage(Player player) {
        String message = plugin.getConfig().getString("messages.first-join", 
            "&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
            "&c&lWelcome to Lifesteal SMP!\n" +
            "&7Your journey begins with &c20 hearts&7.\n" +
            "&7Fight to survive and steal hearts from others!\n" +
            "&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        
        player.sendMessage(ColorUtils.color(message));
        
        // Broadcast to all players
        String broadcast = plugin.getConfig().getString("messages.first-join-broadcast",
            "&a&l+ &f{player} &7joined the Lifesteal SMP for the first time!");
        broadcast = broadcast.replace("{player}", player.getName());
        Bukkit.broadcastMessage(ColorUtils.color(broadcast));
    }

    private void sendWelcomeBackMessage(Player player) {
        int hearts = plugin.getPlayerDataManager().getHearts(player.getUniqueId());
        String message = plugin.getConfig().getString("messages.welcome-back",
            "&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
            "&c&lWelcome back to Lifesteal SMP!\n" +
            "&7You currently have &c{hearts} hearts&7.\n" +
            "&7Good luck in your battles!\n" +
            "&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        
        message = message.replace("{hearts}", String.valueOf(hearts));
        player.sendMessage(ColorUtils.color(message));
    }
}
