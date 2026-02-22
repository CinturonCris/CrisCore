package c.cris.CrisStealCore.player;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import c.cris.CrisStealCore.Main;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PlayerDataManager {

    private final Main plugin;
    private final File dataFolder;
    private final Map<UUID, FileConfiguration> cache = new HashMap<>();

    public PlayerDataManager(Main plugin) {
        this.plugin = plugin;
        this.dataFolder = new File(plugin.getDataFolder(), "data");
        if (!dataFolder.exists()) dataFolder.mkdirs();
    }

    private File getFile(UUID uuid) {
        return new File(dataFolder, uuid.toString() + ".yml");
    }

    public FileConfiguration getConfig(UUID uuid) {
        return cache.computeIfAbsent(uuid, id -> {
            File file = getFile(id);
            FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            if (!cfg.isSet("hearts.base")) {
                int defaultHearts = plugin.getConfig().getInt("settings.default-hearts", 20);
                cfg.set("hearts.base", defaultHearts);
                cfg.set("hearts.extra", 0);
                saveConfig(id, cfg);
            }
            return cfg;
        });
    }

    public int getHearts(UUID uuid) {
        return getBaseHearts(uuid) + getExtraHearts(uuid);
    }

    public int getBaseHearts(UUID uuid) {
        return getConfig(uuid).getInt("hearts.base", 20);
    }

    public int getExtraHearts(UUID uuid) {
        return getConfig(uuid).getInt("hearts.extra", 0);
    }

    public void setBaseHearts(UUID uuid, int amount) {
        FileConfiguration cfg = getConfig(uuid);
        int extra = cfg.getInt("hearts.extra", 0);
        int max = plugin.getMainConfig().getInt("settings.hearts.max", -1);
        int clamped = Math.max(0, amount);
        if (max > 0) {
            clamped = Math.min(clamped, Math.max(0, max - extra));
        }
        cfg.set("hearts.base", clamped);
        saveConfig(uuid, cfg);
        if (max > 0 && amount != clamped) {
            org.bukkit.entity.Player p = org.bukkit.Bukkit.getPlayer(uuid);
            if (p != null) {
                String msg = plugin.getLang().msg("general.heart-limit-reached");
                if (msg != null && !c.cris.CrisStealCore.Utils.ColorUtils.isEmpty(msg)) {
                    p.sendMessage(c.cris.CrisStealCore.Utils.ColorUtils.color(msg.replace("{heart-limit}", String.valueOf(max))));
                }
            }
        }
    }

    public void setExtraHearts(UUID uuid, int amount) {
        FileConfiguration cfg = getConfig(uuid);
        int base = cfg.getInt("hearts.base", plugin.getConfig().getInt("settings.default-hearts", 20));
        int max = plugin.getMainConfig().getInt("settings.hearts.max", -1);
        int clamped = Math.max(0, amount);
        if (max > 0) {
            clamped = Math.min(clamped, Math.max(0, max - base));
        }
        cfg.set("hearts.extra", clamped);
        saveConfig(uuid, cfg);
        if (max > 0 && amount != clamped) {
            org.bukkit.entity.Player p = org.bukkit.Bukkit.getPlayer(uuid);
            if (p != null) {
                String msg = plugin.getLang().msg("general.heart-limit-reached");
                if (msg != null && !c.cris.CrisStealCore.Utils.ColorUtils.isEmpty(msg)) {
                    p.sendMessage(c.cris.CrisStealCore.Utils.ColorUtils.color(msg.replace("{heart-limit}", String.valueOf(max))));
                }
            }
        }
    }

    public void addBaseHearts(UUID uuid, int delta) {
        setBaseHearts(uuid, getBaseHearts(uuid) + delta);
    }

    public void addExtraHearts(UUID uuid, int delta) {
        setExtraHearts(uuid, getExtraHearts(uuid) + delta);
    }

    // Legacy methods for compatibility
    public void setHearts(UUID uuid, int amount) {
        // This sets total hearts, so we need to adjust base hearts
        int extra = getExtraHearts(uuid);
        setBaseHearts(uuid, Math.max(0, amount - extra));
    }

    public void addHearts(UUID uuid, int delta) {
        // This adds to total hearts, so we add to base hearts
        addBaseHearts(uuid, delta);
    }

    public int getInt(UUID uuid, String path) {
        return getConfig(uuid).getInt(path, 0);
    }

    public void addInt(UUID uuid, String path, int delta) {
        FileConfiguration cfg = getConfig(uuid);
        cfg.set(path, cfg.getInt(path, 0) + delta);
        saveConfig(uuid, cfg);
    }

    public long getCooldown(UUID uuid, String key) {
        return getConfig(uuid).getLong("cooldowns." + key, 0L);
    }

    public void setCooldown(UUID uuid, String key, long millisEpoch) {
        FileConfiguration cfg = getConfig(uuid);
        cfg.set("cooldowns." + key, millisEpoch);
        saveConfig(uuid, cfg);
    }

    public void flushAll() {
        for (Map.Entry<UUID, FileConfiguration> e : cache.entrySet()) {
            saveConfig(e.getKey(), e.getValue());
        }
    }

    public void saveConfig(UUID uuid, FileConfiguration cfg) {
        try {
            cfg.save(getFile(uuid));
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed saving data for " + uuid + ": " + ex.getMessage());
        }
    }

    public String getPlayerName(UUID uuid) {
        OfflinePlayer p = Bukkit.getOfflinePlayer(uuid);
        return p != null && p.getName() != null ? p.getName() : uuid.toString();
    }

    public File getPlayerDataFile(UUID uuid) {
        return getFile(uuid);
    }

    // Custom ban system
    public boolean isBanned(UUID uuid) {
        FileConfiguration cfg = getConfig(uuid);
        boolean banned = cfg.getBoolean("ban.isBanned", false);
        if (banned) {
            long banTime = cfg.getLong("ban.banTime", 0L);
            long banDuration = cfg.getLong("ban.banDuration", -1L); // -1 = permanent
            if (banDuration > 0) {
                long now = System.currentTimeMillis();
                if (now - banTime >= banDuration) {
                    // Ban expired, unban
                    unban(uuid);
                    return false;
                }
            }
        }
        return banned;
    }

    public void ban(UUID uuid, long durationMillis) {
        FileConfiguration cfg = getConfig(uuid);
        cfg.set("ban.isBanned", true);
        cfg.set("ban.banTime", System.currentTimeMillis());
        cfg.set("ban.banDuration", durationMillis);
        saveConfig(uuid, cfg);
    }

    public void unban(UUID uuid) {
        FileConfiguration cfg = getConfig(uuid);
        cfg.set("ban.isBanned", false);
        cfg.set("ban.banTime", 0L);
        cfg.set("ban.banDuration", 0L);
        saveConfig(uuid, cfg);
    }

    public long getBanTimeLeft(UUID uuid) {
        if (!isBanned(uuid)) return 0L;
        FileConfiguration cfg = getConfig(uuid);
        long banTime = cfg.getLong("ban.banTime", 0L);
        long banDuration = cfg.getLong("ban.banDuration", -1L);
        if (banDuration == -1L) return -1L; // permanent
        long elapsed = System.currentTimeMillis() - banTime;
        return Math.max(0L, banDuration - elapsed);
    }

    public String getBanTimeLeftFormatted(UUID uuid) {
        long timeLeft = getBanTimeLeft(uuid);
        if (timeLeft == -1L) return "permanent";
        if (timeLeft == 0L) return "0m";
        
        long seconds = timeLeft / 1000L;
        long minutes = seconds / 60L;
        long hours = minutes / 60L;
        long days = hours / 24L;
        
        if (days > 0) {
            return days + "d" + (hours % 24 > 0 ? ":" + (hours % 24) + "h" : "");
        } else if (hours > 0) {
            return hours + "h" + (minutes % 60 > 0 ? ":" + (minutes % 60) + "m" : "");
        } else if (minutes > 0) {
            return minutes + "m" + (seconds % 60 > 0 ? ":" + (seconds % 60) + "s" : "");
        } else {
            return seconds + "s";
        }
    }
}


