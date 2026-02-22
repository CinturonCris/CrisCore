package c.cris.CrisStealCore.lifesteal;

import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

import java.io.File;
import java.util.Date;
import java.util.UUID;

public class LifeStealManager implements Listener {

    private final Main plugin;
    private final File deathsMessagesFile;
    private FileConfiguration deathsCfg;

    public LifeStealManager(Main plugin) {
        this.plugin = plugin;
        this.deathsMessagesFile = new File(plugin.getDataFolder(), "deaths-messages.yml");
        this.deathsCfg = YamlConfiguration.loadConfiguration(deathsMessagesFile);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        // Lifesteal disabled-worlds support
        java.util.List<String> disabledWorlds = plugin.getMainConfig().getStringList("lifesteal.disabled-worlds");
        boolean lifestealDisabledHere = disabledWorlds != null && disabledWorlds.contains(victim.getWorld().getName());
        int stealAmount = plugin.getMainConfig().getInt("lifesteal.steal-on-kill", 2); // health points (1 heart=2)
        int minHearts = plugin.getMainConfig().getInt("lifesteal.min-hearts", 2);

        // Update messages config live
        this.deathsCfg = YamlConfiguration.loadConfiguration(deathsMessagesFile);

        UUID vId = victim.getUniqueId();
        int vHearts = plugin.getPlayerDataManager().getHearts(vId);

        // Always run configured death extras first, regardless of later early returns
        runConfiguredDeathExtras(victim, killer);

        if (!lifestealDisabledHere && killer != null) {
            // Anti-exploit checks
            if (plugin.getMainConfig().getBoolean("anti-exploit.enabled", true)) {
                boolean blockSameIp = plugin.getMainConfig().getBoolean("anti-exploit.block-same-ip", true);
                int window = plugin.getMainConfig().getInt("anti-exploit.repeat-kill-window-seconds", 120);

                String vIp = plugin.getPlayerDataManager().getConfig(vId).getString("ip", "");  
                String kIp = plugin.getPlayerDataManager().getConfig(killer.getUniqueId()).getString("ip", "");
                long now = System.currentTimeMillis();
                long lastKill = plugin.getPlayerDataManager().getConfig(vId).getLong("anti.lastKilledBy." + killer.getUniqueId(), 0L);
                boolean sameIp = blockSameIp && !vIp.isEmpty() && vIp.equalsIgnoreCase(kIp);
                boolean repeatKill = (window > 0) && (lastKill > 0) && (now - lastKill < window * 1000L);

                // Check admin bypass
                boolean bypassActive = plugin.getMainConfig().getBoolean("anti-exploit.admin-bypass.enabled", true);
                boolean hasBypass = bypassActive && killer.hasPermission(plugin.getMainConfig().getString("anti-exploit.admin-bypass.permission", "cris.core.bypass"));

                if (sameIp || repeatKill) {
                    // Mark lastKill timestamp anyway
                    plugin.getPlayerDataManager().getConfig(vId).set("anti.lastKilledBy." + killer.getUniqueId(), now);
                    plugin.getPlayerDataManager().flushAll();
                    
                    // Send warning message to admins if same IP detected
                    if (sameIp) {
                        String warningMsg = plugin.getMainConfig().getString("anti-exploit.warn-message-withSameIp", "");
                        if (warningMsg != null && !warningMsg.isEmpty()) {
                            warningMsg = warningMsg.replace("{player}", killer.getName()).replace("{player-other}", victim.getName());
                            for (Player admin : Bukkit.getOnlinePlayers()) {
                                if (admin.hasPermission("cris.core.bypass") || admin.isOp()) {
                                    admin.sendMessage(ColorUtils.color(warningMsg));
                                }
                            }
                        }
                    }
                    
                    // Do not steal hearts, optionally prevent drops
                    if (!hasBypass && plugin.getMainConfig().getBoolean("anti-exploit.prevent-drops-on-exploit", true)) {
                        event.getDrops().clear();
                        event.setDroppedExp(0);
                    }
                    
                    if (!hasBypass) {
                        return; // abort steal flow
                    }
                }
                // record last kill timestamp
                plugin.getPlayerDataManager().getConfig(vId).set("anti.lastKilledBy." + killer.getUniqueId(), now);
                plugin.getPlayerDataManager().flushAll();
            }
            UUID kId = killer.getUniqueId();
            
            int vBaseHearts = plugin.getPlayerDataManager().getBaseHearts(vId);
            int vExtraHearts = plugin.getPlayerDataManager().getExtraHearts(vId);
            int kBaseHearts = plugin.getPlayerDataManager().getBaseHearts(kId);
            int kExtraHearts = plugin.getPlayerDataManager().getExtraHearts(kId);

            double lifestealMultiplier = 1.0;
            for (String eventName : plugin.getEventsManager().getActiveEventNames()) {
                double eventMultiplier = plugin.getEventsManager().getLifestealMultiplier(eventName, victim.getWorld());
                lifestealMultiplier *= eventMultiplier;
            }
            
            int baseHeartsToSteal = stealAmount / 2;
            if (baseHeartsToSteal <= 0) baseHeartsToSteal = 1;
            
            int heartsToStealHearts = (int) Math.round(baseHeartsToSteal * lifestealMultiplier);
            if (heartsToStealHearts <= 0) heartsToStealHearts = 1;

            int newVictimBase = Math.max(minHearts, vBaseHearts - heartsToStealHearts);
            int actualStolen = vBaseHearts - newVictimBase;
            int newKillerBase = kBaseHearts + actualStolen;
            
            // Apply heart limit to killer's total hearts (base + extra)
            int maxHearts = plugin.getMainConfig().getInt("settings.hearts.max", -1);
            boolean clamp = plugin.getMainConfig().getBoolean("settings.hearts.clamp-non-admin", true);
            if (clamp && maxHearts > 0) {
                int totalKillerHearts = newKillerBase + kExtraHearts;
                if (totalKillerHearts > maxHearts) {
                    int oldKillerBase = kBaseHearts;
                    newKillerBase = Math.max(0, maxHearts - kExtraHearts);
                    actualStolen = newKillerBase - oldKillerBase;
                    if (actualStolen < 0) actualStolen = 0;
                    
                    int adjustedVictimBase = vBaseHearts - actualStolen;
                    newVictimBase = Math.max(minHearts, adjustedVictimBase);
                }
            }

            plugin.getPlayerDataManager().setBaseHearts(vId, newVictimBase);
            plugin.getPlayerDataManager().setBaseHearts(kId, newKillerBase);

            // stats
            plugin.getPlayerDataManager().addInt(kId, "stats.kills", 1);
            plugin.getPlayerDataManager().addInt(vId, "stats.deaths", 1);
            plugin.getPlayerDataManager().addInt(kId, "stats.stolen", actualStolen);
            plugin.getPlayerDataManager().addInt(vId, "stats.lost", actualStolen);

            applyMaxHealth(victim, newVictimBase + vExtraHearts);
            applyMaxHealth(killer, newKillerBase + kExtraHearts);

            // Custom death message with hearts stolen
            String customDeathMsg = deathsCfg.getString("kill-format", "&c⚔ &f%killer% &7stole &c%amount% &7heart(s) from &f%victim%&7!");
            customDeathMsg = customDeathMsg.replace("%killer%", killer.getName())
                                         .replace("%victim%", victim.getName())
                                         .replace("%amount%", String.valueOf(actualStolen));
            event.setDeathMessage(ColorUtils.color(customDeathMsg));

            String msg = plugin.getLang().msg("deaths.steal-broadcast");
            msg = msg.replace("%killer%", killer.getName())
                     .replace("%victim%", victim.getName())
                     .replace("%amount%", String.valueOf(actualStolen));
            Bukkit.broadcastMessage(ColorUtils.color(msg));
        } else if (!lifestealDisabledHere) {
            // Natural death - optional penalties (only affect base hearts)
            int loseOnDeath = plugin.getMainConfig().getInt("lifesteal.lose-on-death", 0);
            if (loseOnDeath > 0) {
                int vBaseHearts = plugin.getPlayerDataManager().getBaseHearts(vId);
                int vExtraHearts = plugin.getPlayerDataManager().getExtraHearts(vId);
                int newVictimBase = Math.max(minHearts, vBaseHearts - (loseOnDeath / 2));
                plugin.getPlayerDataManager().setBaseHearts(vId, newVictimBase);
                applyMaxHealth(victim, newVictimBase + vExtraHearts);
            }
            plugin.getPlayerDataManager().addInt(vId, "stats.deaths", 1);
        }

        // Lives-based ban check (skip if lifesteal disabled in this world)
        if (!lifestealDisabledHere && plugin.getMainConfig().getBoolean("settings.lives.enabled", true)) {
            plugin.getPlayerDataManager().addInt(vId, "lives.deaths", 1);
            int deaths = plugin.getPlayerDataManager().getInt(vId, "lives.deaths");
            int maxDeaths = plugin.getMainConfig().getInt("settings.lives.max-deaths", 3);
            if (deaths >= maxDeaths) {
                // Reset base hearts if configured (keep extra hearts)
                if (plugin.getMainConfig().getBoolean("settings.lives.reset-hearts-on-ban", true)) {
                    int def = plugin.getMainConfig().getInt("settings.default-hearts", 20);
                    plugin.getPlayerDataManager().setBaseHearts(vId, def);
                }
                handleBan(victim);
                return;
            }
        }

        // Heart-based ban fallback
        int after = plugin.getPlayerDataManager().getHearts(vId);
        if (!lifestealDisabledHere && (after <= 0 || after <= plugin.getMainConfig().getInt("lifesteal.ban-at-hearts", 0))) {
            if (plugin.getMainConfig().getBoolean("lifesteal.enable-ban", true)) {
                handleBan(victim);
            }
        }

        // (effects already executed at the beginning)
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        int hearts = plugin.getPlayerDataManager().getHearts(p.getUniqueId());
        applyMaxHealth(p, hearts);
        // (Ban handling is done in pre-login now)
        
        // Save IP for anti-exploit
        try {
            String ip = p.getAddress() != null && p.getAddress().getAddress() != null ? p.getAddress().getAddress().getHostAddress() : "";
            plugin.getPlayerDataManager().getConfig(p.getUniqueId()).set("ip", ip);
            plugin.getPlayerDataManager().flushAll();
        } catch (Exception ignored) {}
        // First join items once
        String key = "first_join_given";
        long flag = plugin.getPlayerDataManager().getCooldown(p.getUniqueId(), key);
        if (flag == 0L) {
            plugin.getItemsManager().handleFirstJoin(p);
            plugin.getPlayerDataManager().setCooldown(p.getUniqueId(), key, System.currentTimeMillis());
        }
    }

    public void applyMaxHealth(Player player, int hearts) {
        double health = Math.max(1.0, hearts);
        if (player.getAttribute(Attribute.MAX_HEALTH) != null) {
            player.getAttribute(Attribute.MAX_HEALTH).setBaseValue(health);
            if (player.getHealth() > health) player.setHealth(health);
        }
    }

    private void handleBan(Player victim) {
        UUID uuid = victim.getUniqueId();
        // Always use custom ban system to fully control messages
        int banDurationMinutes = plugin.getMainConfig().getInt("settings.lives.ban.duration-minutes", -1);
        long durationMillis = banDurationMinutes == -1 ? -1L : (banDurationMinutes * 60 * 1000L);
        plugin.getPlayerDataManager().ban(uuid, durationMillis);
        // Kick with custom message
        String timeLeft = plugin.getPlayerDataManager().getBanTimeLeftFormatted(uuid);
        String kickMsg = ColorUtils.color(String.join("\n", plugin.getMainConfig().getStringList("settings.lives.ban.kickMessage").stream().map(s->s.replace("{TIME}", timeLeft)).toList()));
        victim.kickPlayer(kickMsg);
    }

    private String timeString() {
        int minutes = plugin.getMainConfig().getInt("settings.lives.ban.duration-minutes", -1);
        if (minutes < 0) return "permanent";
        if (minutes == 0) return "0m";
        int h = minutes / 60; int m = minutes % 60;
        if (h > 0) return h + "h" + (m>0?":"+m+"m":"");
        return m + "m";
    }

    private void runConfiguredDeathExtras(Player victim, Player killer) {
        try { plugin.reloadMainConfig(); } catch (Throwable ignored) {}
        org.bukkit.configuration.file.FileConfiguration cfg = plugin.getMainConfig();
        org.bukkit.configuration.ConfigurationSection sec = cfg.getConfigurationSection("on-player-death");
        if (sec == null) return;
        if (!cfg.getBoolean("on-player-death.enabled", false)) return;
        
        java.util.List<String> disabledWorlds = cfg.getStringList("on-player-death.disabled-worlds");
        if (disabledWorlds != null && disabledWorlds.contains(victim.getWorld().getName())) {
            return;
        }

        String victimName = victim.getName();
        String killerName = killer != null ? killer.getName() : "";

        java.util.List<String> cmds = cfg.getStringList("on-player-death.execute-commands");
        if (cmds != null) {
            for (String raw : cmds) {
                if (raw == null || raw.isEmpty()) continue;
                String parsed = raw.replace("%player_name%", victimName).replace("%victim%", victimName).replace("%killer%", killerName);
                if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                    try { parsed = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(victim, parsed); } catch (Throwable ignored) {}
                }
                if (parsed.toLowerCase(java.util.Locale.ROOT).startsWith("criscore ") || parsed.toLowerCase(java.util.Locale.ROOT).startsWith("criscoreadmin ")) {
                    victim.performCommand(parsed);
                } else {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
                }
            }
        }

        String sound = cfg.getString("on-player-death.sound", null);
        if (sound != null) {
            c.cris.CrisStealCore.effects.EffectsManager.playSound(victim, sound);
        }
        String particles = cfg.getString("on-player-death.particles-effect", null);
        if (particles != null) {
            c.cris.CrisStealCore.effects.EffectsManager.playParticle(victim, particles);
        }

        String title = cfg.getString("on-player-death.title.message", null);
        String subtitle = cfg.getString("on-player-death.subtitle.message", null);
        String actionBar = cfg.getString("on-player-death.actionbar.message", null);
        int fadeIn = cfg.getInt("on-player-death.title.fade-in", 10);
        int stay = cfg.getInt("on-player-death.title.stay", 70);
        int fadeOut = cfg.getInt("on-player-death.title.fade-out", 20);

        if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                if (title != null) title = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(victim, title);
                if (subtitle != null) subtitle = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(victim, subtitle);
                if (actionBar != null) actionBar = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(victim, actionBar);
            } catch (Throwable ignored) {}
        }
        if ((title != null && !c.cris.CrisStealCore.Utils.ColorUtils.isEmpty(title)) || (subtitle != null && !c.cris.CrisStealCore.Utils.ColorUtils.isEmpty(subtitle))) {
            String finalTitle = (title != null && !c.cris.CrisStealCore.Utils.ColorUtils.isEmpty(title)) ? title : "";
            String finalSubtitle = (subtitle != null && !c.cris.CrisStealCore.Utils.ColorUtils.isEmpty(subtitle)) ? subtitle : "";
            victim.sendTitle(c.cris.CrisStealCore.Utils.ColorUtils.color(finalTitle), c.cris.CrisStealCore.Utils.ColorUtils.color(finalSubtitle), fadeIn, stay, fadeOut);
        }
        if (actionBar != null && !c.cris.CrisStealCore.Utils.ColorUtils.isEmpty(actionBar)) {
            victim.sendActionBar(c.cris.CrisStealCore.Utils.ColorUtils.color(actionBar));
        }

        if (cfg.getBoolean("on-player-death.messages.enabled", false)) {
            java.util.List<String> deathMessages = cfg.getStringList("on-player-death.messages.on-death");
            if (deathMessages != null && !deathMessages.isEmpty()) {
                for (String msg : deathMessages) {
                    if (msg != null && !c.cris.CrisStealCore.Utils.ColorUtils.isEmpty(msg)) {
                        String parsed = msg.replace("%player_name%", victimName).replace("%victim%", victimName).replace("%killer%", killerName);
                        if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                            try { parsed = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(victim, parsed); } catch (Throwable ignored) {}
                        }
                        if (!c.cris.CrisStealCore.Utils.ColorUtils.isEmpty(parsed)) {
                            victim.sendMessage(c.cris.CrisStealCore.Utils.ColorUtils.color(parsed));
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        UUID uuid = event.getUniqueId();
        if (plugin.getPlayerDataManager().isBanned(uuid)) {
            String timeLeft = plugin.getPlayerDataManager().getBanTimeLeftFormatted(uuid);
            String msg = ColorUtils.color(String.join("\n", plugin.getMainConfig().getStringList("settings.lives.ban.joinBannedMessage").stream().map(s->s.replace("{TIME}", timeLeft)).toList()));
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, msg);
        }
    }
}