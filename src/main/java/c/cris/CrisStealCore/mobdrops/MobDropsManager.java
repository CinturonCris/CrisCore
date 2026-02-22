package c.cris.CrisStealCore.mobdrops;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

import java.io.File;
import java.util.Random;

public class MobDropsManager implements Listener {

    private final Main plugin;
    private final File file;
    private FileConfiguration cfg;
    private final Random random = new Random();

    public MobDropsManager(Main plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "custom-drops.yml");
        if (!file.exists()) plugin.saveResource("custom-drops.yml", false);
        this.cfg = YamlConfiguration.loadConfiguration(file);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void reload() { this.cfg = YamlConfiguration.loadConfiguration(file); }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        if (event.getEntity() instanceof Player) {
            return;
        }
        
        EntityType type = event.getEntityType();
        ConfigurationSection mobs = cfg.getConfigurationSection("mobs");
        if (mobs == null) return;
        ConfigurationSection mob = mobs.getConfigurationSection(type.name());
        if (mob == null) return;

        boolean toInventory = cfg.getString("delivery", "inventory").equalsIgnoreCase("inventory");
        Player killer = event.getEntity().getKiller();

        double mobDropMultiplier = 1.0;
        for (String eventName : plugin.getEventsManager().getActiveEventNames()) {
            double eventMultiplier = plugin.getEventsManager().getMobDropMultiplier(eventName, event.getEntity().getWorld());
            mobDropMultiplier *= eventMultiplier;
        }

        for (String key : mob.getKeys(false)) {
            ConfigurationSection drop = mob.getConfigurationSection(key);
            if (drop == null) continue;
            String itemId = drop.getString("item-id");
            String materialStr = drop.getString("material");
            double chance = drop.getDouble("chance", 0.0);
            String message = drop.getString("message", null);
            
            if (mobDropMultiplier > 1.0) {
                double roll = random.nextDouble() * 100.0;
                int timesToRoll = (int) mobDropMultiplier;
                double decimalPart = mobDropMultiplier - timesToRoll;
                boolean dropped = false;
                
                for (int i = 0; i < timesToRoll; i++) {
                    if (roll <= chance) {
                        dropped = true;
                        break;
                    }
                    roll = random.nextDouble() * 100.0;
                }
                
                if (!dropped && decimalPart > 0 && random.nextDouble() <= decimalPart) {
                    if (roll <= chance) {
                        dropped = true;
                    }
                }
                
                if (!dropped) continue;
            } else {
                if (random.nextDouble() * 100.0 > chance) continue;
            }
            
            ItemStack item = null;
            if (materialStr != null && !materialStr.isEmpty()) {
                // Normal item drop
                Material mat = Material.matchMaterial(materialStr);
                if (mat != null) {
                    item = new ItemStack(mat);
                } else {
                    plugin.getLogger().warning("Invalid material in custom-drops.yml: " + materialStr);
                }
            } else if (itemId != null && !itemId.isEmpty()) {
                // Custom item drop
                item = plugin.getItemsManager().buildItem(itemId);
            }
            
            if (item == null) continue;
            if (toInventory && killer != null) {
                killer.getInventory().addItem(item);
            } else {
                event.getEntity().getWorld().dropItemNaturally(event.getEntity().getLocation(), item);
            }
            if (message != null && !ColorUtils.isEmpty(message) && killer != null) {
                String itemName = itemId != null ? itemId : (materialStr != null ? materialStr : "item");
                String finalMessage = ColorUtils.color(message.replace("%item%", itemName));
                if (finalMessage != null && !ColorUtils.isEmpty(finalMessage)) {
                    killer.sendMessage(finalMessage);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerKill(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        
        if (killer == null) {
            return;
        }
        
        if (plugin.getMainConfig().getBoolean("anti-exploit.enabled", true)) {
            boolean blockSameIp = plugin.getMainConfig().getBoolean("anti-exploit.block-same-ip", true);
            int window = plugin.getMainConfig().getInt("anti-exploit.repeat-kill-window-seconds", 120);
            
            java.util.UUID vId = victim.getUniqueId();
            java.util.UUID kId = killer.getUniqueId();
            String vIp = plugin.getPlayerDataManager().getConfig(vId).getString("ip", "");
            String kIp = plugin.getPlayerDataManager().getConfig(kId).getString("ip", "");
            long now = System.currentTimeMillis();
            long lastKill = plugin.getPlayerDataManager().getConfig(vId).getLong("anti.lastKilledBy." + kId, 0L);
            
            boolean sameIp = blockSameIp && !vIp.isEmpty() && vIp.equalsIgnoreCase(kIp);
            boolean repeatKill = (window > 0) && (lastKill > 0) && (now - lastKill < window * 1000L);
            
            boolean bypassActive = plugin.getMainConfig().getBoolean("anti-exploit.admin-bypass.enabled", true);
            boolean hasBypass = bypassActive && killer.hasPermission(plugin.getMainConfig().getString("anti-exploit.admin-bypass.permission", "cris.core.bypass"));
            
            if (sameIp || repeatKill) {
                if (!hasBypass && plugin.getMainConfig().getBoolean("anti-exploit.prevent-drops-on-exploit", true)) {
                    return;
                }
            }
        }
        
        ConfigurationSection playerKills = cfg.getConfigurationSection("player-kills");
        if (playerKills == null) {
            return;
        }
        
        double playerKillDropMultiplier = 1.0;
        for (String eventName : plugin.getEventsManager().getActiveEventNames()) {
            double eventDropMultiplier = plugin.getEventsManager().getPlayerKillDropMultiplier(eventName, victim.getWorld());
            playerKillDropMultiplier *= eventDropMultiplier;
        }

        for (String key : playerKills.getKeys(false)) {
            ConfigurationSection drop = playerKills.getConfigurationSection(key);
            if (drop == null) continue;
            
            String itemId = drop.getString("item-id");
            String materialStr = drop.getString("material");
            
            if ((itemId == null || itemId.isEmpty()) && (materialStr == null || materialStr.isEmpty())) {
                continue;
            }
            
            double chance = drop.getDouble("chance", 0.0);
            
            double rollValue = random.nextDouble() * 100.0;
            
            boolean dropped = false;
            
            if (playerKillDropMultiplier > 1.0) {
                int timesToRoll = (int) playerKillDropMultiplier;
                double decimalPart = playerKillDropMultiplier - timesToRoll;
                
                for (int i = 0; i < timesToRoll; i++) {
                    if (rollValue <= chance) {
                        dropped = true;
                        break;
                    }
                    rollValue = random.nextDouble() * 100.0;
                }
                
                if (!dropped && decimalPart > 0 && random.nextDouble() <= decimalPart) {
                    if (rollValue <= chance) {
                        dropped = true;
                    }
                }
            } else {
                if (rollValue <= chance) {
                    dropped = true;
                }
            }
            
            if (dropped) {
                ItemStack item = null;
                if (materialStr != null && !materialStr.isEmpty()) {
                    // Normal item drop
                    Material mat = Material.matchMaterial(materialStr);
                    if (mat != null) {
                        item = new ItemStack(mat);
                    } else {
                        plugin.getLogger().warning("Invalid material in custom-drops.yml (player-kills): " + materialStr);
                    }
                } else if (itemId != null && !itemId.isEmpty()) {
                    // Custom item drop
                    item = plugin.getItemsManager().buildItem(itemId);
                    if (item == null) {
                        plugin.getLogger().warning("Failed to build item for player-kill drop: " + itemId);
                    }
                }
                
                if (item == null) continue;
                
                victim.getWorld().dropItemNaturally(victim.getLocation(), item);
                
                String message = drop.getString("message", null);
                if (message != null && !ColorUtils.isEmpty(message)) {
                    message = message.replace("{victim}", victim.getName())
                                     .replace("{killer}", killer.getName())
                                     .replace("%victim%", victim.getName())
                                     .replace("%killer%", killer.getName());
                    
                    String finalMessage = ColorUtils.color(message);
                    if (finalMessage != null && !ColorUtils.isEmpty(finalMessage)) {
                        killer.sendMessage(finalMessage);
                        
                        if (victim.isOnline()) {
                            victim.sendMessage(finalMessage);
                        }
                    }
                }
            }
        }
    }
}


