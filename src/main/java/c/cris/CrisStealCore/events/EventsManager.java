package c.cris.CrisStealCore.events;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

import java.io.File;
import java.util.*;

public class EventsManager implements Listener {

    private final Main plugin;
    private final Map<String, EventData> loadedEvents = new HashMap<>();
    private final Map<String, ActiveEvent> activeEvents = new HashMap<>();
    private final Map<String, BossBar> eventBossBars = new HashMap<>();
    private final File eventsFolder;
    private final File dataFile;
    private FileConfiguration dataConfig;

    public EventsManager(Main plugin) {
        this.plugin = plugin;
        this.eventsFolder = new File(plugin.getDataFolder(), "events");
        if (!eventsFolder.exists()) {
            eventsFolder.mkdirs();
        }
        this.dataFile = new File(plugin.getDataFolder(), "events-data.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.createNewFile();
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to create events-data.yml: " + e.getMessage());
            }
        }
        this.dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        
        loadEventFiles();
        loadActiveEventsFromData(true);
        
        Bukkit.getPluginManager().registerEvents(this, plugin);
        
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            checkActiveEvents();
            updateBossBars();
            saveActiveEventsToData();
        }, 0L, 20L);
        
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            updateBossBarTexts();
        }, 0L, 20L);
    }

    public void reload() {
        for (BossBar bossBar : eventBossBars.values()) {
            if (bossBar != null) {
                bossBar.removeAll();
            }
        }
        eventBossBars.clear();
        loadedEvents.clear();
        activeEvents.clear();
        loadEventFiles();
        loadActiveEventsFromData(false);
        for (Map.Entry<String, ActiveEvent> entry : activeEvents.entrySet()) {
            createBossBar(entry.getKey(), entry.getValue());
        }
    }

    private void loadEventFiles() {
        File[] files = eventsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) return;
        
        for (File file : files) {
            String eventName = file.getName().replace(".yml", "");
            try {
                FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
                EventData event = new EventData(eventName, cfg);
                loadedEvents.put(eventName, event);
                plugin.getLogger().info("Loaded event: " + eventName);
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load event file " + file.getName() + ": " + e.getMessage());
            }
        }
    }

    private void loadActiveEventsFromData(boolean createBossBars) {
        if (dataConfig == null) return;
        ConfigurationSection activeSection = dataConfig.getConfigurationSection("active-events");
        if (activeSection == null) return;
        
        for (String eventName : activeSection.getKeys(false)) {
            EventData eventData = loadedEvents.get(eventName);
            if (eventData == null) continue;
            
            long endTime = activeSection.getLong(eventName + ".end-time", 0);
            if (endTime > System.currentTimeMillis()) {
                ActiveEvent active = new ActiveEvent(eventData, endTime);
                activeEvents.put(eventName, active);
                if (createBossBars) {
                    createBossBar(eventName, active);
                }
                plugin.getLogger().info("Restored active event: " + eventName);
            }
        }
    }

    private void saveActiveEventsToData() {
        if (dataConfig == null) return;
        
        ConfigurationSection activeSection = dataConfig.getConfigurationSection("active-events");
        if (activeSection == null) {
            activeSection = dataConfig.createSection("active-events");
        }
        
        for (Map.Entry<String, ActiveEvent> entry : activeEvents.entrySet()) {
            activeSection.set(entry.getKey() + ".end-time", entry.getValue().getEndTime());
        }
        
        try {
            dataConfig.save(dataFile);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to save events-data.yml: " + e.getMessage());
        }
    }

    private void checkActiveEvents() {
        long currentTime = System.currentTimeMillis();
        List<String> toRemove = new ArrayList<>();
        
        for (Map.Entry<String, ActiveEvent> entry : activeEvents.entrySet()) {
            ActiveEvent active = entry.getValue();
            if (currentTime >= active.getEndTime()) {
                endEvent(entry.getKey(), active);
                toRemove.add(entry.getKey());
            } else {
                sendPeriodicMessages(entry.getKey(), active, currentTime);
            }
        }
        
        for (String eventName : toRemove) {
            activeEvents.remove(eventName);
        }
    }

    private void sendPeriodicMessages(String eventName, ActiveEvent active, long currentTime) {
        EventData eventData = active.getEventData();
        int intervalSeconds = eventData.getMessageInterval();
        if (intervalSeconds <= 0) return;
        
        long elapsed = (currentTime - active.getStartTime()) / 1000L;
        if (elapsed > 0 && elapsed % intervalSeconds == 0 && currentTime - active.getLastMessage() >= (intervalSeconds * 1000L)) {
            List<String> messages = eventData.getIntervalMessages();
            if (messages != null && !messages.isEmpty()) {
                String msg = messages.get(new Random().nextInt(messages.size()));
                msg = msg.replace("%time_left%", formatTimeLeft(active.getTimeLeft()));
                Bukkit.broadcastMessage(ColorUtils.color(msg));
            }
            active.setLastMessage(currentTime);
        }
    }

    public boolean startEvent(String eventName) {
        if (activeEvents.containsKey(eventName)) {
            return false;
        }
        
        EventData eventData = loadedEvents.get(eventName);
        if (eventData == null) {
            return false;
        }
        
        if (!eventData.isEnabled()) {
            plugin.getLogger().warning("Cannot start event " + eventName + " - it is disabled in config");
            return false;
        }
        
        long durationSeconds = eventData.getDuration();
        long endTime = System.currentTimeMillis() + (durationSeconds * 1000L);
        ActiveEvent active = new ActiveEvent(eventData, endTime);
        activeEvents.put(eventName, active);
        
        sendStartMessages(eventName, active);
        runStartCommands(eventData);
        applyVisualEffects(eventData);
        createBossBar(eventName, active);
        saveActiveEventsToData();
        
        plugin.getLogger().info("Started event: " + eventName);
        return true;
    }

    public boolean stopEvent(String eventName) {
        ActiveEvent active = activeEvents.remove(eventName);
        if (active != null) {
            sendStopMessages(eventName, active);
            removeBossBar(eventName);
            saveActiveEventsToData();
            plugin.getLogger().info("Stopped event: " + eventName);
            return true;
        }
        return false;
    }

    public boolean pauseEvent(String eventName) {
        ActiveEvent active = activeEvents.get(eventName);
        if (active == null || active.isPaused()) {
            return false;
        }
        
        long remainingTime = active.getTimeLeft();
        active.setPausedRemaining(remainingTime);
        active.setPaused(true);
        saveActiveEventsToData();
        plugin.getLogger().info("Paused event: " + eventName);
        return true;
    }

    public boolean resumeEvent(String eventName) {
        ActiveEvent active = activeEvents.get(eventName);
        if (active == null || !active.isPaused()) {
            return false;
        }
        
        long endTime = System.currentTimeMillis() + active.getPausedRemaining();
        active.setEndTime(endTime);
        active.setPaused(false);
        saveActiveEventsToData();
        plugin.getLogger().info("Resumed event: " + eventName);
        return true;
    }

    private void sendStartMessages(String eventName, ActiveEvent active) {
        EventData eventData = active.getEventData();
        List<String> messages = eventData.getStartMessages();
        if (messages == null || messages.isEmpty()) return;
        
        for (String msg : messages) {
            msg = msg.replace("%event_name%", eventName)
                     .replace("%duration%", formatDuration(eventData.getDuration()));
            Bukkit.broadcastMessage(ColorUtils.color(msg));
        }
    }

    private void sendStopMessages(String eventName, ActiveEvent active) {
        EventData eventData = active.getEventData();
        List<String> messages = eventData.getEndMessages();
        if (messages == null || messages.isEmpty()) return;
        
        for (String msg : messages) {
            msg = msg.replace("%event_name%", eventName);
            Bukkit.broadcastMessage(ColorUtils.color(msg));
        }
    }

    private void endEvent(String eventName, ActiveEvent active) {
        sendStopMessages(eventName, active);
        runEndCommands(active.getEventData());
        removeBossBar(eventName);
        plugin.getLogger().info("Event ended: " + eventName);
    }
    
    private void runStartCommands(EventData eventData) {
        List<String> commands = eventData.getStartCommands();
        if (commands == null || commands.isEmpty()) return;
        
        for (String cmd : commands) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            });
        }
    }
    
    private void runEndCommands(EventData eventData) {
        List<String> commands = eventData.getEndCommands();
        if (commands == null || commands.isEmpty()) return;
        
        for (String cmd : commands) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            });
        }
    }
    
    private void applyVisualEffects(EventData eventData) {
        String particle = eventData.getStartParticle();
        String sound = eventData.getStartSound();
        
        if (particle != null && !particle.isEmpty()) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                try {
                    c.cris.CrisStealCore.effects.EffectsManager.playParticle(p, particle);
                } catch (Exception ignored) {}
            }
        }
        
        if (sound != null && !sound.isEmpty()) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                try {
                    c.cris.CrisStealCore.effects.EffectsManager.playSound(p, sound);
                } catch (Exception ignored) {}
            }
        }
    }

    public Set<String> getLoadedEventNames() {
        return new HashSet<>(loadedEvents.keySet());
    }

    public Set<String> getActiveEventNames() {
        return new HashSet<>(activeEvents.keySet());
    }

    public boolean isEventActive(String eventName) {
        return activeEvents.containsKey(eventName);
    }

    public long getEventTimeLeft(String eventName) {
        ActiveEvent active = activeEvents.get(eventName);
        if (active == null) return 0;
        return active.getTimeLeft();
    }

    public String getEventTimeLeftFormatted(String eventName) {
        long timeLeft = getEventTimeLeft(eventName);
        if (timeLeft <= 0) return "N/A";
        return formatTimeLeft(timeLeft);
    }

    public boolean isEventValidForWorld(String eventName, World world) {
        EventData eventData = loadedEvents.get(eventName);
        if (eventData == null) return false;
        List<String> validWorlds = eventData.getValidWorlds();
        return validWorlds.isEmpty() || validWorlds.contains(world.getName());
    }

    public double getLifestealMultiplier(String eventName, World world) {
        if (!isEventActive(eventName)) return 1.0;
        if (!isEventValidForWorld(eventName, world)) return 1.0;
        EventData eventData = loadedEvents.get(eventName);
        return eventData != null ? eventData.getLifestealMultiplier() : 1.0;
    }

    public double getMobDropMultiplier(String eventName, World world) {
        if (!isEventActive(eventName)) return 1.0;
        if (!isEventValidForWorld(eventName, world)) return 1.0;
        EventData eventData = loadedEvents.get(eventName);
        return eventData != null ? eventData.getMobDropMultiplier() : 1.0;
    }

    public double getPlayerKillDropMultiplier(String eventName, World world) {
        if (!isEventActive(eventName)) return 1.0;
        if (!isEventValidForWorld(eventName, world)) return 1.0;
        EventData eventData = loadedEvents.get(eventName);
        return eventData != null ? eventData.getPlayerKillDropMultiplier() : 1.0;
    }

    public double getMobHealthMultiplier(String eventName, World world) {
        if (!isEventActive(eventName)) return 1.0;
        if (!isEventValidForWorld(eventName, world)) return 1.0;
        EventData eventData = loadedEvents.get(eventName);
        return eventData != null ? eventData.getMobHealthMultiplier() : 1.0;
    }

    public double getMobDamageMultiplier(String eventName, World world) {
        if (!isEventActive(eventName)) return 1.0;
        if (!isEventValidForWorld(eventName, world)) return 1.0;
        EventData eventData = loadedEvents.get(eventName);
        return eventData != null ? eventData.getMobDamageMultiplier() : 1.0;
    }

    public double getGlobalMobHealthMultiplier(World world) {
        double multiplier = 1.0;
        for (String eventName : activeEvents.keySet()) {
            if (isEventValidForWorld(eventName, world)) {
                multiplier *= getMobHealthMultiplier(eventName, world);
            }
        }
        return multiplier;
    }

    public double getGlobalMobDamageMultiplier(World world) {
        double multiplier = 1.0;
        for (String eventName : activeEvents.keySet()) {
            if (isEventValidForWorld(eventName, world)) {
                multiplier *= getMobDamageMultiplier(eventName, world);
            }
        }
        return multiplier;
    }

    @EventHandler
    public void onMobSpawn(org.bukkit.event.entity.EntitySpawnEvent event) {
        if (event.getEntity() instanceof Player) return;
        if (!(event.getEntity() instanceof org.bukkit.entity.LivingEntity living)) return;
        
        World world = living.getWorld();
        double healthMultiplier = getGlobalMobHealthMultiplier(world);
        
        if (healthMultiplier != 1.0) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                org.bukkit.attribute.AttributeInstance maxHealthAttr = living.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                if (maxHealthAttr != null) {
                    double maxHealth = maxHealthAttr.getBaseValue();
                    maxHealthAttr.setBaseValue(maxHealth * healthMultiplier);
                    living.setHealth(maxHealthAttr.getValue());
                }
            });
        }
    }

    @EventHandler
    public void onMobDamage(org.bukkit.event.entity.EntityDamageEvent event) {
        if (event.getEntity() instanceof Player) return;
        
        World world = event.getEntity().getWorld();
        double damageMultiplier = getGlobalMobDamageMultiplier(world);
        
        if (damageMultiplier != 1.0) {
            event.setDamage(event.getDamage() * damageMultiplier);
        }
    }

    private String formatTimeLeft(long milliseconds) {
        long seconds = milliseconds / 1000L;
        long minutes = seconds / 60L;
        long hours = minutes / 60L;
        
        if (hours > 0) {
            return hours + "h " + (minutes % 60) + "m";
        } else if (minutes > 0) {
            return minutes + "m " + (seconds % 60) + "s";
        } else {
            return seconds + "s";
        }
    }

    private String formatDuration(long seconds) {
        long minutes = seconds / 60L;
        long hours = minutes / 60L;
        
        if (hours > 0) {
            return hours + " hours " + (minutes % 60) + " minutes";
        } else if (minutes > 0) {
            return minutes + " minutes";
        } else {
            return seconds + " seconds";
        }
    }

    private void createBossBar(String eventName, ActiveEvent active) {
        removeBossBar(eventName);
        
        EventData eventData = active.getEventData();
        if (!eventData.isBossBarEnabled()) return;
        
        String text = eventData.getBossBarText();
        if (text == null || text.isEmpty()) return;
        
        BarColor color = getBossBarColor(eventData.getBossBarColor());
        
        BossBar bossBar = Bukkit.createBossBar("", color, BarStyle.SOLID);
        bossBar.setVisible(true);
        
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isEventValidForWorld(eventName, player.getWorld())) {
                bossBar.addPlayer(player);
            }
        }
        
        eventBossBars.put(eventName, bossBar);
        updateBossBarText(eventName, active);
    }
    
    private void updateBossBarText(String eventName, ActiveEvent active) {
        BossBar bossBar = eventBossBars.get(eventName);
        if (bossBar == null) return;
        
        EventData eventData = active.getEventData();
        String textTemplate = eventData.getBossBarText();
        String timeFormat = eventData.getBossBarTimeFormat();
        
        long timeLeft = active.getTimeLeft();
        double progress = 1.0;
        
        if (eventData.getDuration() > 0) {
            long totalTime = eventData.getDuration() * 1000L;
            progress = Math.max(0.0, Math.min(1.0, (double) timeLeft / totalTime));
        }
        
        String timeLeftFormatted = formatBossBarTime(timeLeft, timeFormat);
        String finalText = textTemplate.replace("%event_name%", eventName)
                                       .replace("%time_left%", timeLeftFormatted)
                                       .replace("%time_left_raw%", String.valueOf(timeLeft / 1000L));
        
        bossBar.setTitle(ColorUtils.color(finalText));
        bossBar.setProgress(progress);
    }
    
    private void updateBossBarTexts() {
        for (Map.Entry<String, ActiveEvent> entry : activeEvents.entrySet()) {
            String eventName = entry.getKey();
            ActiveEvent active = entry.getValue();
            updateBossBarText(eventName, active);
        }
    }
    
    private void updateBossBars() {
        Set<String> activeEventNames = new HashSet<>(activeEvents.keySet());
        Set<String> bossBarNames = new HashSet<>(eventBossBars.keySet());
        
        for (String eventName : bossBarNames) {
            if (!activeEventNames.contains(eventName)) {
                removeBossBar(eventName);
            }
        }
        
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (Map.Entry<String, ActiveEvent> entry : activeEvents.entrySet()) {
                String eventName = entry.getKey();
                BossBar bossBar = eventBossBars.get(eventName);
                if (bossBar == null) continue;
                
                EventData eventData = entry.getValue().getEventData();
                if (!eventData.isBossBarEnabled()) continue;
                
                if (isEventValidForWorld(eventName, player.getWorld())) {
                    if (!bossBar.getPlayers().contains(player)) {
                        bossBar.addPlayer(player);
                    }
                } else {
                    if (bossBar.getPlayers().contains(player)) {
                        bossBar.removePlayer(player);
                    }
                }
            }
        }
    }
    
    private void removeBossBar(String eventName) {
        BossBar bossBar = eventBossBars.remove(eventName);
        if (bossBar != null) {
            bossBar.removeAll();
        }
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        for (Map.Entry<String, ActiveEvent> entry : activeEvents.entrySet()) {
            String eventName = entry.getKey();
            BossBar bossBar = eventBossBars.get(eventName);
            if (bossBar == null) continue;
            
            EventData eventData = entry.getValue().getEventData();
            if (!eventData.isBossBarEnabled()) continue;
            
            if (isEventValidForWorld(eventName, player.getWorld())) {
                bossBar.addPlayer(player);
            }
        }
    }
    
    private BarColor getBossBarColor(String colorName) {
        if (colorName == null || colorName.isEmpty()) return BarColor.RED;
        
        try {
            return BarColor.valueOf(colorName.toUpperCase());
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid bossbar color: " + colorName + ", using RED");
            return BarColor.RED;
        }
    }
    
    private String formatBossBarTime(long milliseconds, String format) {
        if (format == null || format.isEmpty()) {
            return formatTimeLeft(milliseconds);
        }
        
        long totalSeconds = milliseconds / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        
        String result = format.replace("%hours%", String.valueOf(hours))
                              .replace("%minutes%", String.valueOf(minutes))
                              .replace("%seconds%", String.valueOf(seconds))
                              .replace("%h%", String.valueOf(hours))
                              .replace("%m%", String.valueOf(minutes))
                              .replace("%s%", String.valueOf(seconds));
        
        return result;
    }

    public void shutdown() {
        for (BossBar bossBar : eventBossBars.values()) {
            bossBar.removeAll();
        }
        eventBossBars.clear();
        saveActiveEventsToData();
    }

    public static class EventData {
        private final String name;
        private final boolean enabled;
        private final long duration;
        private final List<String> startMessages;
        private final List<String> endMessages;
        private final List<String> intervalMessages;
        private final int messageInterval;
        private final List<String> validWorlds;
        private final double lifestealMultiplier;
        private final double mobDropMultiplier;
        private final double playerKillDropMultiplier;
        private final double mobHealthMultiplier;
        private final double mobDamageMultiplier;
        private final List<String> startCommands;
        private final List<String> endCommands;
        private final String startParticle;
        private final String startSound;
        private final boolean bossBarEnabled;
        private final String bossBarColor;
        private final String bossBarText;
        private final String bossBarTimeFormat;

        public EventData(String name, FileConfiguration cfg) {
            this.name = name;
            this.enabled = cfg.getBoolean("enabled", true);
            this.duration = cfg.getLong("duration", 300);
            this.startMessages = cfg.getStringList("messages.start");
            this.endMessages = cfg.getStringList("messages.end");
            this.intervalMessages = cfg.getStringList("messages.interval");
            this.messageInterval = cfg.getInt("messages.interval-seconds", 0);
            this.validWorlds = cfg.getStringList("valid-worlds");
            this.lifestealMultiplier = cfg.getDouble("multipliers.lifesteal", 1.0);
            this.mobDropMultiplier = cfg.getDouble("multipliers.mob-drops", 1.0);
            this.playerKillDropMultiplier = cfg.getDouble("multipliers.player-kill-drops", 1.0);
            this.mobHealthMultiplier = cfg.getDouble("multipliers.mob-health", 1.0);
            this.mobDamageMultiplier = cfg.getDouble("multipliers.mob-damage", 1.0);
            this.startCommands = cfg.getStringList("commands.start");
            this.endCommands = cfg.getStringList("commands.end");
            this.startParticle = cfg.getString("effects.particle", null);
            this.startSound = cfg.getString("effects.sound", null);
            this.bossBarEnabled = cfg.getBoolean("bossbar.enabled", false);
            this.bossBarColor = cfg.getString("bossbar.color", "RED");
            this.bossBarText = cfg.getString("bossbar.text", "%event_name%");
            this.bossBarTimeFormat = cfg.getString("bossbar.time-format", "%m%m %s%s");
        }

        public String getName() { return name; }
        public boolean isEnabled() { return enabled; }
        public long getDuration() { return duration; }
        public List<String> getStartMessages() { return startMessages; }
        public List<String> getEndMessages() { return endMessages; }
        public List<String> getIntervalMessages() { return intervalMessages; }
        public int getMessageInterval() { return messageInterval; }
        public List<String> getValidWorlds() { return validWorlds; }
        public double getLifestealMultiplier() { return lifestealMultiplier; }
        public double getMobDropMultiplier() { return mobDropMultiplier; }
        public double getPlayerKillDropMultiplier() { return playerKillDropMultiplier; }
        public double getMobHealthMultiplier() { return mobHealthMultiplier; }
        public double getMobDamageMultiplier() { return mobDamageMultiplier; }
        public List<String> getStartCommands() { return startCommands; }
        public List<String> getEndCommands() { return endCommands; }
        public String getStartParticle() { return startParticle; }
        public String getStartSound() { return startSound; }
        public boolean isBossBarEnabled() { return bossBarEnabled; }
        public String getBossBarColor() { return bossBarColor; }
        public String getBossBarText() { return bossBarText; }
        public String getBossBarTimeFormat() { return bossBarTimeFormat; }
    }

    public static class ActiveEvent {
        private final EventData eventData;
        private long endTime;
        private long lastMessage;
        private boolean paused;
        private long pausedRemaining;

        public ActiveEvent(EventData eventData, long endTime) {
            this.eventData = eventData;
            this.endTime = endTime;
            this.lastMessage = System.currentTimeMillis();
            this.paused = false;
            this.pausedRemaining = 0;
        }

        public EventData getEventData() { return eventData; }
        public long getEndTime() { return endTime; }
        public long getStartTime() { return endTime - (eventData.getDuration() * 1000L); }
        public long getTimeLeft() { return paused ? pausedRemaining : Math.max(0, endTime - System.currentTimeMillis()); }
        public long getLastMessage() { return lastMessage; }
        public boolean isPaused() { return paused; }
        public long getPausedRemaining() { return pausedRemaining; }

        public void setEndTime(long endTime) { this.endTime = endTime; }
        public void setLastMessage(long lastMessage) { this.lastMessage = lastMessage; }
        public void setPaused(boolean paused) { this.paused = paused; }
        public void setPausedRemaining(long pausedRemaining) { this.pausedRemaining = pausedRemaining; }
    }
}

