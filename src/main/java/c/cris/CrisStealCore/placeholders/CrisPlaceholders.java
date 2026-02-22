package c.cris.CrisStealCore.placeholders;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

import java.io.File;
import java.util.Set;

public class CrisPlaceholders extends PlaceholderExpansion {

    private final Main plugin;
    private FileConfiguration placeholdersCfg;

    public CrisPlaceholders(Main plugin) {
        this.plugin = plugin;
        loadConfig();
    }

    private void loadConfig() {
        File file = new File(plugin.getDataFolder(), "placeholders.yml");
        if (!file.exists()) {
            plugin.saveResource("placeholders.yml", false);
        }
        placeholdersCfg = YamlConfiguration.loadConfiguration(file);
    }

    public void reload() {
        loadConfig();
    }

    @Override
    public String getIdentifier() {
        return "criscore";
    }

    @Override
    public String getAuthor() {
        return "CinturonCris";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() { return true; }

    @Override
    public boolean canRegister() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (player == null || player.getUniqueId() == null) return "";

        // Hearts
        if (params.equalsIgnoreCase("hearts")) {
            int hearts = plugin.getPlayerDataManager().getHearts(player.getUniqueId());
            String format = placeholdersCfg.getString("hearts.formatted", "&c%hearts% ❤");
            return ColorUtils.color(format.replace("%hearts%", String.valueOf(hearts)));
        }
        if (params.equalsIgnoreCase("hearts_raw")) {
            return String.valueOf(plugin.getPlayerDataManager().getHearts(player.getUniqueId()));
        }

        // Stats
        if (params.equalsIgnoreCase("kills")) {
            return String.valueOf(plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.kills"));
        }
        if (params.equalsIgnoreCase("deaths")) {
            return String.valueOf(plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.deaths"));
        }
        if (params.equalsIgnoreCase("stolen")) {
            return String.valueOf(plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.stolen"));
        }
        if (params.equalsIgnoreCase("lost")) {
            return String.valueOf(plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.lost"));
        }
        
        // K/D Ratio
        if (params.equalsIgnoreCase("kd_ratio")) {
            int kills = plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.kills");
            int deaths = plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.deaths");
            if (deaths == 0) return "∞";
            double ratio = (double) kills / deaths;
            return String.format("%.2f", ratio);
        }
        if (params.equalsIgnoreCase("kd_ratio_formatted")) {
            int kills = plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.kills");
            int deaths = plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.deaths");
            String ratio = deaths == 0 ? "∞" : String.format("%.2f", (double) kills / deaths);
            String format = placeholdersCfg.getString("stats.kd_ratio", "&7K/D: &f%ratio%");
            return ColorUtils.color(format.replace("%ratio%", ratio));
        }

        // Coins
        if (params.equalsIgnoreCase("coins")) {
            double coins = plugin.getCurrencyManager().getBalance(player.getUniqueId());
            return plugin.getCurrencyManager().formatAmount(coins);
        }
        if (params.equalsIgnoreCase("coins_raw")) {
            double coins = plugin.getCurrencyManager().getBalance(player.getUniqueId());
            return String.valueOf(coins);
        }
        if (params.equalsIgnoreCase("coins_formatted")) {
            double coins = plugin.getCurrencyManager().getBalance(player.getUniqueId());
            String format = placeholdersCfg.getString("balance.formatted", "&6%amount% ⛁");
            return ColorUtils.color(format.replace("%amount%", plugin.getCurrencyManager().formatAmount(coins)));
        }

        // Test placeholder to verify format loading
        if (params.equalsIgnoreCase("test_format")) {
            String fmt = placeholdersCfg.getString("cooldown.format", "%seconds%s");
            return "Format: " + fmt + " | Hours: 2, Minutes: 30, Seconds: 45 = " + 
                   fmt.replace("%hours%", "2")
                      .replace("%minutes%", "30")
                      .replace("%seconds%", "45");
        }
        
        // Reload config placeholder
        if (params.equalsIgnoreCase("reload_config")) {
            reload();
            return "Placeholders config reloaded!";
        }
        
        // Debug cooldown placeholder
        if (params.equalsIgnoreCase("debug_cooldown")) {
            return "Available items: " + String.join(", ", plugin.getItemsManager().getItemIds());
        }
        
        // Debug specific cooldown
        if (params.toLowerCase().startsWith("debug_cooldown_")) {
            String id = params.substring("debug_cooldown_".length()).replace("-", "_");
            long now = System.currentTimeMillis();
            long expiry = plugin.getPlayerDataManager().getCooldown(player.getUniqueId(), "item_" + id);
            long remaining = Math.max(0, expiry - now);
            return "Item: " + id + " | Now: " + now + " | Expiry: " + expiry + " | Remaining: " + remaining + "ms (" + (remaining/1000) + "s)";
        }

        // Cooldown by item id: cooldown_<id>
        if (params.toLowerCase().startsWith("cooldown_")) {
            String id = params.substring("cooldown_".length());
            // Convert hyphens to underscores for item ID compatibility
            id = id.replace("-", "_");
            
            // Check if item exists
            if (!plugin.getItemsManager().itemExists(id)) {
                return "Invalid item: " + id;
            }
            
            long now = System.currentTimeMillis();
            long expiry = plugin.getPlayerDataManager().getCooldown(player.getUniqueId(), "item_" + id);
            long remaining = Math.max(0, expiry - now);
            long totalSeconds = remaining / 1000L;
            
            // Calculate time units
            long hours = totalSeconds / 3600L;
            long minutes = (totalSeconds % 3600L) / 60L;
            long seconds = totalSeconds % 60L;
            
            String fmt = placeholdersCfg.getString("cooldown.format", "%seconds%s");
            
            // If no cooldown remaining, return "Ready" or "0s"
            if (totalSeconds <= 0) {
                return "Ready";
            }
            
            // Smart formatting - only show relevant time units
            if (hours > 0) {
                return fmt
                    .replace("%hours%", String.valueOf(hours))
                    .replace("%minutes%", String.valueOf(minutes))
                    .replace("%seconds%", String.valueOf(seconds));
            } else if (minutes > 0) {
                // If no hours, show minutes:seconds format
                String minutesFormat = fmt.replace("%hours%h:", "").replace("%hours%", "");
                return minutesFormat
                    .replace("%minutes%", String.valueOf(minutes))
                    .replace("%seconds%", String.valueOf(seconds));
            } else {
                // If no hours or minutes, show only seconds
                String secondsFormat = fmt.replace("%hours%h:", "").replace("%minutes%m:", "").replace("%hours%", "").replace("%minutes%", "");
                return secondsFormat.replace("%seconds%", String.valueOf(seconds));
            }
        }

        if (params.equalsIgnoreCase("active_event")) {
            Set<String> activeEvents = plugin.getEventsManager().getActiveEventNames();
            if (activeEvents.isEmpty()) {
                return "None";
            }
            return String.join(", ", activeEvents);
        }

        if (params.equalsIgnoreCase("active_event_count")) {
            return String.valueOf(plugin.getEventsManager().getActiveEventNames().size());
        }

        if (params.toLowerCase().startsWith("event_time_")) {
            String eventName = params.substring("event_time_".length());
            long timeLeft = plugin.getEventsManager().getEventTimeLeft(eventName);
            if (timeLeft <= 0) return "N/A";
            return plugin.getEventsManager().getEventTimeLeftFormatted(eventName);
        }

        if (params.toLowerCase().startsWith("event_active_")) {
            String eventName = params.substring("event_active_".length());
            return plugin.getEventsManager().isEventActive(eventName) ? "Yes" : "No";
        }

        return null;
    }
}


