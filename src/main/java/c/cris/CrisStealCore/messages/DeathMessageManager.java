package c.cris.CrisStealCore.messages;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class DeathMessageManager implements Listener {

    private final Main plugin;
    private final File deathMessagesFile;
    private FileConfiguration deathConfig;
    private final Random random = new Random();
    private final Map<String, String> messageCache = new HashMap<>();

    public DeathMessageManager(Main plugin) {
        this.plugin = plugin;
        this.deathMessagesFile = new File(plugin.getDataFolder(), "deaths-messages.yml");
        loadConfig();
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void loadConfig() {
        deathConfig = YamlConfiguration.loadConfiguration(deathMessagesFile);
        messageCache.clear();
        plugin.getLogger().info("Loaded death messages from deaths-messages.yml");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!plugin.getMainConfig().getBoolean("messages.enable-death-messages", true)) {
            return;
        }
        
        // Check if custom death messages are enabled
        if (!plugin.getMainConfig().getBoolean("messages.enable-custom-death-messages", true)) {
            return; // Let default death messages show
        }

        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        String deathMessage = event.getDeathMessage();
        
        if (deathMessage == null) return;

        String formattedMessage = getFormattedDeathMessage(victim, killer, deathMessage);
        if (formattedMessage != null && !ColorUtils.isEmpty(formattedMessage)) {
            event.setDeathMessage(null);
            Bukkit.broadcastMessage(ColorUtils.color(formattedMessage));
        }
    }

    private String getFormattedDeathMessage(Player victim, Player killer, String originalMessage) {
        String messageKey = determineMessageKey(victim, killer, originalMessage);
        if (messageKey == null) return null;

        String template = getMessageTemplate(messageKey);
        if (template == null) return null;

        return formatMessage(template, victim, killer, originalMessage);
    }

    private String determineMessageKey(Player victim, Player killer, String originalMessage) {
        if (killer != null) {
            // PvP death
            if (originalMessage.contains("shot")) {
                return "pvp.arrow";
            } else if (originalMessage.contains("fireball")) {
                return "pvp.fireball";
            } else if (originalMessage.contains("trident")) {
                return "pvp.trident";
            } else {
                return "pvp.default";
            }
        } else {
            // Natural death
            if (originalMessage.contains("fell")) {
                return "natural.fall";
            } else if (originalMessage.contains("lava")) {
                return "natural.lava";
            } else if (originalMessage.contains("fire")) {
                return "natural.fire";
            } else if (originalMessage.contains("drowned")) {
                return "natural.drowning";
            } else if (originalMessage.contains("lightning")) {
                return "natural.lightning";
            } else if (originalMessage.contains("suffocated")) {
                return "natural.suffocation";
            } else if (originalMessage.contains("void")) {
                return "natural.void";
            } else if (originalMessage.contains("starved")) {
                return "natural.starve";
            } else if (originalMessage.contains("cactus")) {
                return "natural.cactus";
            } else if (originalMessage.contains("explosion")) {
                return "natural.explosion";
            } else if (originalMessage.contains("magic")) {
                return "natural.magic";
            } else if (originalMessage.contains("wither")) {
                return "natural.wither";
            } else if (originalMessage.contains("dragon")) {
                return "natural.dragon_breath";
            } else if (originalMessage.contains("anvil")) {
                return "natural.anvil";
            } else if (originalMessage.contains("falling block")) {
                return "natural.falling_block";
            } else if (originalMessage.contains("stalactite")) {
                return "natural.stalactite";
            } else if (originalMessage.contains("dripstone")) {
                return "natural.dripstone";
            } else if (originalMessage.contains("froze")) {
                return "natural.freeze";
            } else if (originalMessage.contains("hot floor")) {
                return "natural.hot_floor";
            } else if (originalMessage.contains("squished")) {
                return "natural.cramming";
            } else if (originalMessage.contains("dehydration")) {
                return "natural.dryout";
            } else if (originalMessage.contains("kinetic energy")) {
                return "natural.flyIntoWall";
            } else if (originalMessage.contains("sonic")) {
                return "natural.sonic_boom";
            } else {
                return "other.unknown";
            }
        }
    }

    private String getMessageTemplate(String key) {
        if (messageCache.containsKey(key)) {
            return messageCache.get(key);
        }

        String template = deathConfig.getString(key);
        if (template == null) {
            // Try to find a similar key or use default
            if (key.startsWith("pvp.")) {
                template = deathConfig.getString("pvp.default");
            } else if (key.startsWith("natural.")) {
                template = deathConfig.getString("natural.fall");
            } else {
                template = deathConfig.getString("other.unknown");
            }
        }

        if (template != null) {
            messageCache.put(key, template);
        }

        return template;
    }

    private String formatMessage(String template, Player victim, Player killer, String originalMessage) {
        String message = template;
        
        message = message.replace("{player}", victim.getName());
        if (killer != null) {
            message = message.replace("{killer}", killer.getName());
        }
        
        // Try to extract item name from original message
        String itemName = extractItemName(originalMessage);
        if (itemName != null) {
            message = message.replace("{item}", itemName);
        }
        
        return message;
    }

    private String extractItemName(String originalMessage) {
        // Simple extraction - look for common patterns
        if (originalMessage.contains("using")) {
            String[] parts = originalMessage.split("using ");
            if (parts.length > 1) {
                return parts[1].trim();
            }
        }
        return null;
    }
}
