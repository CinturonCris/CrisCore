package c.cris.CrisStealCore.resurrection;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;
import org.bukkit.NamespacedKey;

import java.io.File;
import java.util.*;

public class ResurrectionManager implements Listener {
    
    private final Main plugin;
    private final File configFile;
    private FileConfiguration cfg;
    
    // Active resurrections: player UUID -> ResurrectionData
    private final Map<UUID, ResurrectionData> activeResurrections = new HashMap<>();
    
    // Dead players waiting: player UUID -> DeadPlayerData
    private final Map<UUID, DeadPlayerData> deadPlayers = new HashMap<>();
    
    // Revivers: player UUID -> UUID of player they're reviving
    private final Map<UUID, UUID> revivers = new HashMap<>();
    // One-shot suppression for ItemsManager when we intentionally cancel interaction for resurrection item
    private final java.util.Set<UUID> ignoreNextItemUse = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());
    
    public ResurrectionManager(Main plugin) {
        this.plugin = plugin;
        this.configFile = new File(plugin.getDataFolder(), "resurrection-logic.yml");
        if (!configFile.exists()) {
            plugin.saveResource("resurrection-logic.yml", false);
        }
        loadConfig();
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }
    
    public void loadConfig() {
        cfg = YamlConfiguration.loadConfiguration(configFile);
    }
    
    public void reload() {
        loadConfig();
        // Cancel all active resurrections on reload
        for (ResurrectionData data : new ArrayList<>(activeResurrections.values())) {
            cancelResurrection(data.reviver, data.victim, false);
        }
        activeResurrections.clear();
        revivers.clear();
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        // Check if resurrection is enabled in configuration.yml first
        if (!plugin.getMainConfig().getBoolean("resurrection.enabled", true)) {
            
            return;
        }
        
        // Check if resurrection is enabled in resurrection-logic.yml
        if (!cfg.getBoolean("enabled", true)) {
            
            return;
        }
        
        Player victim = event.getEntity();
        
        // Check if player is banned - don't create tomb if banned
        UUID vId = victim.getUniqueId();
        if (plugin.getPlayerDataManager().isBanned(vId)) {
            // Player is banned, don't create resurrection tomb
            return;
        }
        
        // Check disabled worlds
        List<String> disabledWorlds = cfg.getStringList("disabled-worlds");
        if (disabledWorlds != null && disabledWorlds.contains(victim.getWorld().getName())) {
            
            return;
        }
        
        int deathTimeout = cfg.getInt("death-timeout", 60);
        
        if (deathTimeout <= 0) {
            
            return; // Resurrection disabled if timeout is 0 or negative
        }
        
        // Create dead player data
        DeadPlayerData deadData = new DeadPlayerData();
        deadData.location = victim.getLocation().clone();
        deadData.deathTime = System.currentTimeMillis();
        deadData.timeout = deathTimeout * 1000L;
        
        
        
        // Store deadData first so spawnCorpse can access it
        deadPlayers.put(vId, deadData);
        
        deadData.corpse = spawnCorpse(victim, deadData);
        
        // Broadcast bleeding message
        String bleedingMsg = cfg.getString("on-bleeding.message", null);
        if (bleedingMsg != null && !bleedingMsg.trim().isEmpty()) {
            bleedingMsg = bleedingMsg.replace("{player}", victim.getName());
            Bukkit.broadcastMessage(ColorUtils.color(bleedingMsg));
        }
        
        // Start countdown task
        startDeathCountdown(victim, deadData);
        
        // Note: Let LifeStealManager process the death normally
        // Resurrection system only tracks if player can be revived
    }
    
    private ArmorStand spawnCorpse(Player player, DeadPlayerData deadData) {
        Location loc = player.getLocation();
        
        // Get configured offsets for hologram and head position
        double hologramOffsetY = cfg.getDouble("corpse.hologram.offset-y", 2.5);
        double headOffsetY = cfg.getDouble("corpse.head.offset-y", 0.0);
        
        // Adjust location based on head offset
        Location headLoc = loc.clone().add(0, headOffsetY, 0);
        
        ArmorStand corpse = (ArmorStand) headLoc.getWorld().spawnEntity(headLoc, EntityType.ARMOR_STAND);
        
        // Get hologram text from config
        String hologramText = cfg.getString("corpse.hologram.text", "&c&l✟ &7{player}");
        if (hologramText == null || hologramText.trim().isEmpty()) {
            hologramText = "&c&l✟ &7{player}";
        }
        hologramText = hologramText.replace("{player}", player.getName());
        
        // Check if hologram is separate
        boolean separateHologram = cfg.getBoolean("corpse.hologram.separate", false);
        
        // Only set custom name on corpse if hologram is NOT separate
        // If separate, the hologram will have the name, not the corpse
        if (!separateHologram) {
            corpse.setCustomName(ColorUtils.color(hologramText));
            corpse.setCustomNameVisible(true);
        } else {
            // When separate, corpse should not show name
            corpse.setCustomNameVisible(false);
        }
        
        corpse.setGravity(false);
        corpse.setVisible(false);
        corpse.setInvulnerable(true);
        corpse.setMarker(true);
        corpse.setBasePlate(false);
        corpse.setArms(false);
        
        // Set player's head on armor stand
        ItemStack skull = new ItemStack(org.bukkit.Material.PLAYER_HEAD);
        org.bukkit.inventory.meta.SkullMeta skullMeta = (org.bukkit.inventory.meta.SkullMeta) skull.getItemMeta();
        if (skullMeta != null) {
            skullMeta.setOwningPlayer(player);
            skull.setItemMeta(skullMeta);
            corpse.getEquipment().setHelmet(skull);
        }
        
        // Spawn hologram armor stand if needed (for separate hologram)
        // The hologram can be on a different position
        if (separateHologram) {
            Location hologramLoc = loc.clone().add(0, hologramOffsetY, 0);
            ArmorStand hologram = (ArmorStand) hologramLoc.getWorld().spawnEntity(hologramLoc, EntityType.ARMOR_STAND);
            hologram.setCustomName(ColorUtils.color(hologramText));
            hologram.setCustomNameVisible(true);
            hologram.setGravity(false);
            hologram.setVisible(false);
            hologram.setInvulnerable(true);
            hologram.setMarker(true);
            hologram.setBasePlate(false);
            hologram.setArms(false);
            hologram.setSmall(true);
            
            // Store hologram in deadData for cleanup
            if (deadData != null) {
                deadData.hologram = hologram;
            }
            
            // Spawn second hologram line if text2 is configured
            String hologramText2 = cfg.getString("corpse.hologram.text2", null);
            if (hologramText2 != null && !hologramText2.trim().isEmpty()) {
                double text2OffsetY = cfg.getDouble("corpse.hologram.text2-offset-y", 0.25);
                Location hologramLoc2 = loc.clone().add(0, hologramOffsetY - text2OffsetY, 0);
                ArmorStand hologram2 = (ArmorStand) hologramLoc2.getWorld().spawnEntity(hologramLoc2, EntityType.ARMOR_STAND);
                hologram2.setCustomName(ColorUtils.color(hologramText2));
                hologram2.setCustomNameVisible(true);
                hologram2.setGravity(false);
                hologram2.setVisible(false);
                hologram2.setInvulnerable(true);
                hologram2.setMarker(true);
                hologram2.setBasePlate(false);
                hologram2.setArms(false);
                hologram2.setSmall(true);
                
                // Store second hologram in deadData for cleanup
                if (deadData != null) {
                    deadData.hologram2 = hologram2;
                }
            } else if (deadData != null) {
                deadData.hologram2 = null;
            }
        } else {
            // If not separate, ensure hologram is null
            if (deadData != null) {
                deadData.hologram = null;
                deadData.hologram2 = null;
            }
        }
        
        return corpse;
    }
    
    private void startDeathCountdown(Player victim, DeadPlayerData deadData) {
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!deadPlayers.containsKey(victim.getUniqueId())) {
                return; // Already processed
            }
            
            long elapsed = System.currentTimeMillis() - deadData.deathTime;
            long remaining = deadData.timeout - elapsed;
            
            if (remaining <= 0) {
                // Time's up - permanent death
                handlePermanentDeath(victim);
                return;
            }
            
            int remainingSeconds = (int) (remaining / 1000);
            double remainingSecondsDecimal = remaining / 1000.0;
            UUID reviverId = deadData.currentReviver;
            String reviverName = reviverId != null ? Bukkit.getOfflinePlayer(reviverId).getName() : null;
            
            // Update hologram text2 if present (showing countdown with decimals)
            if (deadData.hologram2 != null && !deadData.hologram2.isDead()) {
                String hologramText2 = cfg.getString("corpse.hologram.text2", null);
                if (hologramText2 != null && !hologramText2.trim().isEmpty()) {
                    String formattedText2 = hologramText2.replace("{time}", String.format("%.1f", remainingSecondsDecimal));
                    deadData.hologram2.setCustomName(ColorUtils.color(formattedText2));
                }
            }
            
            // Send countdown messages to dead player
            String actionbarMsg = cfg.getString("dead-player.countdown.actionbar", "&c&lWaiting for revival... &7{time}s")
                    .replace("{time}", String.valueOf(remainingSeconds))
                    .replace("{reviver}", reviverName != null ? reviverName : "nobody");
            
            String titleMsg = cfg.getString("dead-player.countdown.title.message", "&c&lYOU ARE DEAD");
            String subtitleMsg = cfg.getString("dead-player.countdown.subtitle.message", "&7Someone can revive you! &e{time}s")
                    .replace("{time}", String.valueOf(remainingSeconds));
            
            victim.spigot().sendMessage(
                net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                net.md_5.bungee.api.chat.TextComponent.fromLegacyText(ColorUtils.color(actionbarMsg))
            );
            
            // Show title/subtitle only if content changed
            String coloredTitle = ColorUtils.color(titleMsg);
            String coloredSubtitle = ColorUtils.color(subtitleMsg);
            if (!coloredTitle.equals(deadData.lastTitle) || !coloredSubtitle.equals(deadData.lastSubtitle)) {
                // Only send if content changed
                if (remainingSeconds % 5 == 0 || remainingSeconds <= 5) {
                    int fadeIn = cfg.getInt("dead-player.countdown.title.fade-in", 10);
                    int stay = cfg.getInt("dead-player.countdown.title.stay", 40);
                    int fadeOut = cfg.getInt("dead-player.countdown.title.fade-out", 10);
                    victim.sendTitle(coloredTitle, coloredSubtitle, fadeIn, stay, fadeOut);
                    deadData.lastTitle = coloredTitle;
                    deadData.lastSubtitle = coloredSubtitle;
                }
            }
            
            // Update if being revived
            if (reviverId != null) {
                Player reviver = Bukkit.getPlayer(reviverId);
                if (reviver != null && reviver.isOnline()) {
                    int resTime = cfg.getInt("resurrection-time", 12);
                    long resElapsed = System.currentTimeMillis() - deadData.resurrectionStart;
                    int resRemaining = (int) Math.max(0, resTime - (resElapsed / 1000));
                    
                    String beingRevivedMsg = cfg.getString("dead-player.being-revived.actionbar", "&a&l{reviver} &7is resurrecting you! &e{time}s")
                            .replace("{reviver}", reviverName)
                            .replace("{time}", String.valueOf(resRemaining));
                    
                    victim.spigot().sendMessage(
                        net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                        net.md_5.bungee.api.chat.TextComponent.fromLegacyText(ColorUtils.color(beingRevivedMsg))
                    );
                    
                    if (resRemaining <= 0) {
                        // Resurrection complete - handled by resurrection task
                    }
                }
            }
        }, 0L, 20L); // Every second
        
        deadData.countdownTask = task;
    }
    
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onPlayerInteract(org.bukkit.event.player.PlayerInteractEvent event) {
        // Check if resurrection is enabled
        if (!plugin.getMainConfig().getBoolean("resurrection.enabled", true)) {
            return;
        }
        if (!cfg.getBoolean("enabled", true)) {
            return;
        }
        
        // Respect configurable click action (same semantics as items' activatorOption)
        String action = event.getAction().toString();
        String clickAction = cfg.getString("click_action", "ALL_CLICK").toUpperCase(java.util.Locale.ROOT);
        boolean isRight = action.contains("RIGHT_CLICK");
        boolean isLeft = action.contains("LEFT_CLICK");
        boolean shift = event.getPlayer().isSneaking();
        boolean matches;
        switch (clickAction) {
            case "RIGHT_CLICK": matches = isRight; break;
            case "LEFT_CLICK": matches = isLeft; break;
            case "SHIFT_RIGHT_CLICK": matches = shift && isRight; break;
            case "SHIFT_LEFT_CLICK": matches = shift && isLeft; break;
            case "ALL_CLICK": default: matches = isRight || isLeft; break;
        }
        if (!matches) {
            return; // Wrong activator for resurrection logic
        }
        
        Player reviver = event.getPlayer();
        
        // Check item in hand (check both main and off hand)
        ItemStack handItem = reviver.getInventory().getItemInMainHand();
        ItemStack offHandItem = reviver.getInventory().getItemInOffHand();
        
        ItemStack resItem = null;
        boolean isMainHand = false;
        if (handItem != null && !handItem.getType().isAir()) {
            resItem = handItem;
            isMainHand = true;
        } else if (offHandItem != null && !offHandItem.getType().isAir()) {
            resItem = offHandItem;
        }
        
        if (resItem == null) {
            return; // Not holding any item
        }
        
        ItemMeta meta = resItem.getItemMeta();
        if (meta == null) {
            return;
        }
        
        String itemId = meta.getPersistentDataContainer().get(
            new NamespacedKey(plugin, "cris_item_id"),
            PersistentDataType.STRING
        );
        
        String requiredItemId = cfg.getString("revive-item-id", "item-resurrection");
        if (itemId == null || !itemId.equals(requiredItemId)) {
            return; // Not the resurrection item - let ItemsManager handle it normally
        }
        
        // This is the resurrection item - cancel event immediately to prevent ItemsManager from processing it
        // We'll handle everything ourselves
        event.setCancelled(true);
        // Mark to ignore item-use once in ItemsManager for this player
        ignoreNextItemUse.add(reviver.getUniqueId());
        
        // Debug: Log that we're checking for dead players
        
        for (Map.Entry<UUID, DeadPlayerData> entry : deadPlayers.entrySet()) {
            DeadPlayerData dd = entry.getValue();
            if (dd.location != null) {
            }
        }
        
        // Check if item activator matches (verify if the item allows this type of interaction)
        var itemsManager = plugin.getItemsManager();
        var customItem = itemsManager.getItem(requiredItemId);
        if (customItem != null) {
            // Check if item allows right-click interactions
            String activatorOption = customItem.activatorOption != null ? customItem.activatorOption.toUpperCase(java.util.Locale.ROOT) : "ALL_CLICK";
            boolean allowsRightClick = activatorOption.equals("ALL_CLICK") || 
                                      activatorOption.equals("RIGHT_CLICK") || 
                                      activatorOption.equals("SHIFT_RIGHT_CLICK");
            
            if (!allowsRightClick) {
                String wrongActivatorMsg = cfg.getString("reviver.wrong-activator-message", "&cThis item cannot be used to revive players!");
                if (!ColorUtils.isEmpty(wrongActivatorMsg)) {
                    reviver.sendMessage(ColorUtils.color(wrongActivatorMsg));
                }
                // Event already cancelled, just return
                return;
            }
            
            // Check if player is sneaking and item requires shift
            boolean requiresShift = activatorOption.equals("SHIFT_RIGHT_CLICK");
            if (requiresShift && !reviver.isSneaking()) {
                String needShiftMsg = cfg.getString("reviver.need-shift-message", "&cYou must be sneaking to use this item!");
                if (!ColorUtils.isEmpty(needShiftMsg)) {
                    reviver.sendMessage(ColorUtils.color(needShiftMsg));
                }
                // Event already cancelled, just return
                return;
            }
        }
        
        // Check disabled worlds
        List<String> disabledWorlds = cfg.getStringList("disabled-worlds");
        if (disabledWorlds != null && disabledWorlds.contains(reviver.getWorld().getName())) {
            // Resurrection disabled in this world, event already cancelled
            return;
        }
        
        // Check cooldown
        long cooldownSeconds = cfg.getLong("cooldown", 0L);
        if (cooldownSeconds > 0) {
            long now = System.currentTimeMillis();
            long lastUsed = plugin.getPlayerDataManager().getCooldown(reviver.getUniqueId(), "resurrection_use");
            if (lastUsed > now) {
                long remaining = (lastUsed - now) / 1000;
                String cooldownMsg = cfg.getString("reviver.cooldown-message", "&cYou must wait &e{time}s &cbefore using this again!");
                if (!ColorUtils.isEmpty(cooldownMsg)) {
                    reviver.sendMessage(ColorUtils.color(cooldownMsg.replace("{time}", String.valueOf(remaining))));
                }
                
                // Cooldown effects
                String cooldownSound = cfg.getString("reviver.cooldown.sound", null);
                String cooldownParticles = cfg.getString("reviver.cooldown.particles", null);
                if (cooldownSound != null) {
                    c.cris.CrisStealCore.effects.EffectsManager.playSound(reviver, cooldownSound);
                }
                if (cooldownParticles != null) {
                    c.cris.CrisStealCore.effects.EffectsManager.playParticle(reviver, cooldownParticles);
                }
                
                String cooldownTitle = cfg.getString("reviver.cooldown.title", null);
                String cooldownSubtitle = cfg.getString("reviver.cooldown.subtitle", null);
                if (cooldownTitle != null || cooldownSubtitle != null) {
                    int fadeIn = cfg.getInt("reviver.cooldown.title.fade-in", 5);
                    int stay = cfg.getInt("reviver.cooldown.title.stay", 20);
                    int fadeOut = cfg.getInt("reviver.cooldown.title.fade-out", 5);
                    reviver.sendTitle(
                        ColorUtils.color(cooldownTitle != null ? cooldownTitle.replace("{time}", String.valueOf(remaining)) : ""),
                        ColorUtils.color(cooldownSubtitle != null ? cooldownSubtitle.replace("{time}", String.valueOf(remaining)) : ""),
                        fadeIn, stay, fadeOut
                    );
                }
                
                // On cooldown, event already cancelled, just return
                return;
            }
        }
        
        // Find nearest dead player within range
        Location reviverLoc = reviver.getLocation();
        UUID nearestVictimId = null;
        double nearestDistance = Double.MAX_VALUE;
        double maxRange = cfg.getDouble("revive-range", 1.5);
        
        
        
        for (Map.Entry<UUID, DeadPlayerData> entry : deadPlayers.entrySet()) {
            DeadPlayerData deadData = entry.getValue();
            if (deadData.location == null) {
                continue;
            }
            
            // Check if same world
            if (!deadData.location.getWorld().equals(reviverLoc.getWorld())) {
                
                continue;
            }
            
            double distance = reviverLoc.distance(deadData.location);
            
            
            if (distance <= maxRange && distance < nearestDistance) {
                // Check if player is looking towards the dead player
                org.bukkit.util.Vector direction = deadData.location.toVector().subtract(reviverLoc.toVector());
                if (direction.length() == 0) {
                    // Same position, always allow
                    nearestDistance = distance;
                    nearestVictimId = entry.getKey();
                    
                    continue;
                }
                
                direction.normalize();
                org.bukkit.util.Vector lookDirection = reviverLoc.getDirection().normalize();
                
                // Calculate dot product (angle between vectors)
                double dotProduct = direction.dot(lookDirection);
                
                
                // Allow if looking within ~45 degrees (dot product > 0.7)
                if (dotProduct > 0.7) {
                    nearestDistance = distance;
                    nearestVictimId = entry.getKey();
                    
                } else {
                    
                }
            } else {
                
            }
        }
        
        if (nearestVictimId == null) {            
            // Log all dead players for debugging
            if (!deadPlayers.isEmpty()) {
                for (Map.Entry<UUID, DeadPlayerData> entry : deadPlayers.entrySet()) {
                    DeadPlayerData dd = entry.getValue();
                    String playerName = Bukkit.getOfflinePlayer(entry.getKey()).getName();
                    if (dd.location != null) {
                        double dist = reviverLoc.distance(dd.location);
                        String worldMatch = dd.location.getWorld().equals(reviverLoc.getWorld()) ? "SAME" : "DIFF";
                    } else {
                    }
                }
            } else {
            }
            
            String noTargetMsg = cfg.getString("reviver.no-target-message", "&cNo dead player found nearby! Stand within &e{range} &cblocks and look at them.");
            if (!ColorUtils.isEmpty(noTargetMsg)) {
                reviver.sendMessage(ColorUtils.color(noTargetMsg.replace("{range}", String.valueOf(maxRange))));
            }
            
            // Event already cancelled at the start, just return
            return;
        }
                
        // Set cooldown
        if (cooldownSeconds > 0) {
            plugin.getPlayerDataManager().setCooldown(reviver.getUniqueId(), "resurrection_use", System.currentTimeMillis() + (cooldownSeconds * 1000L));
        }
        
        // Start resurrection
        startResurrection(reviver, nearestVictimId, resItem, isMainHand);
    }

    // Called by ItemsManager to decide if we should skip processing once
    public boolean consumeIgnoreNextItemUse(UUID playerId) {
        if (ignoreNextItemUse.remove(playerId)) return true;
        return false;
    }
    
    private void startResurrection(Player reviver, UUID victimId, ItemStack resItem, boolean isMainHand) {
        DeadPlayerData deadData = deadPlayers.get(victimId);
        if (deadData == null) {
            return; // Already processed
        }
        
        // Check if already being revived
        if (activeResurrections.containsKey(victimId)) {
            String alreadyRevivingMsg = cfg.getString("reviver.already-reviving-message", "&cSomeone is already reviving this player!");
            if (!ColorUtils.isEmpty(alreadyRevivingMsg)) {
                reviver.sendMessage(ColorUtils.color(alreadyRevivingMsg));
            }
            return;
        }
        
        Player victim = Bukkit.getPlayer(victimId);
        if (victim == null || !victim.isOnline()) {
            return;
        }
        
        int resTime = cfg.getInt("resurrection-time", 12);
        boolean cancelOnMove = cfg.getBoolean("cancel-on-move", true);
        
        ResurrectionData resData = new ResurrectionData();
        resData.reviver = reviver;
        resData.victim = victim;
        resData.startTime = System.currentTimeMillis();
        resData.duration = resTime * 1000L;
        resData.startLocation = reviver.getLocation().clone();
        resData.cancelOnMove = cancelOnMove;
        resData.itemStack = resItem.clone();
        resData.isMainHand = isMainHand;
        
        activeResurrections.put(victimId, resData);
        revivers.put(reviver.getUniqueId(), victimId);
        deadData.currentReviver = reviver.getUniqueId();
        deadData.resurrectionStart = System.currentTimeMillis();
        
        // Play start effects
        String startSound = cfg.getString("reviver.start.sound", null);
        String startParticles = cfg.getString("reviver.start.particles", null);
        if (startSound != null && !ColorUtils.isEmpty(startSound)) {
            c.cris.CrisStealCore.effects.EffectsManager.playSound(reviver, startSound);
        }
        if (startParticles != null && !ColorUtils.isEmpty(startParticles)) {
            c.cris.CrisStealCore.effects.EffectsManager.playParticle(reviver, startParticles);
        }
        
        String startTitle = cfg.getString("reviver.start.title", null);
        String startSubtitle = cfg.getString("reviver.start.subtitle", null);
        if ((startTitle != null && !ColorUtils.isEmpty(startTitle)) || (startSubtitle != null && !ColorUtils.isEmpty(startSubtitle))) {
            int fadeIn = cfg.getInt("reviver.start.title.fade-in", 5);
            int stay = cfg.getInt("reviver.start.title.stay", 20);
            int fadeOut = cfg.getInt("reviver.start.title.fade-out", 5);
            reviver.sendTitle(
                ColorUtils.color(startTitle != null ? startTitle.replace("{victim}", victim.getName()) : ""),
                ColorUtils.color(startSubtitle != null ? startSubtitle.replace("{victim}", victim.getName()) : ""),
                fadeIn, stay, fadeOut
            );
        }
        
        // Start resurrection countdown task
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!activeResurrections.containsKey(victimId)) {
                return; // Already cancelled or completed
            }
            
            ResurrectionData data = activeResurrections.get(victimId);
            long elapsed = System.currentTimeMillis() - data.startTime;
            long remaining = data.duration - elapsed;
            
            if (remaining <= 0) {
                // Resurrection complete!
                completeResurrection(data);
                return;
            }
            
            int remainingSeconds = (int) (remaining / 1000);
            
            // Check if reviver moved
            if (data.cancelOnMove) {
                Location currentLoc = data.reviver.getLocation();
                if (currentLoc.distance(data.startLocation) > 0.5) {
                    cancelResurrection(data.reviver, data.victim, true);
                    return;
                }
            }
            
            // Check if reviver still has item (check both hands)
            ItemStack handItem = data.isMainHand ? data.reviver.getInventory().getItemInMainHand() : data.reviver.getInventory().getItemInOffHand();
            boolean hasItem = false;
            if (handItem != null && !handItem.getType().isAir()) {
                ItemMeta meta = handItem.getItemMeta();
                if (meta != null) {
                    String itemId = meta.getPersistentDataContainer().get(
                        new NamespacedKey(plugin, "cris_item_id"),
                        PersistentDataType.STRING
                    );
                    String requiredItemId = cfg.getString("revive-item-id", "item-resurrection");
                    hasItem = itemId != null && itemId.equals(requiredItemId) && handItem.isSimilar(data.itemStack);
                }
            }
            
            if (!hasItem) {
                cancelResurrection(data.reviver, data.victim, true);
                return;
            }
            
            // Send countdown to reviver
            String actionbarMsg = cfg.getString("countdown.actionbar", "&e&lResurrecting {victim}... &7{time}s")
                    .replace("{victim}", data.victim.getName())
                    .replace("{time}", String.valueOf(remainingSeconds));
            
            data.reviver.spigot().sendMessage(
                net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                net.md_5.bungee.api.chat.TextComponent.fromLegacyText(ColorUtils.color(actionbarMsg))
            );
            
            // Send title/subtitle only if content changed
            String titleMsg = cfg.getString("countdown.title.message", "&a&lRESURRECTING...");
            String subtitleMsg = cfg.getString("countdown.subtitle.message", "&7Hold still! &e{time}s")
                    .replace("{time}", String.valueOf(remainingSeconds));
            
            String coloredTitle = ColorUtils.color(titleMsg);
            String coloredSubtitle = ColorUtils.color(subtitleMsg);
            
            // Only send if content changed
            if (!coloredTitle.equals(data.lastTitle) || !coloredSubtitle.equals(data.lastSubtitle)) {
                int fadeIn = cfg.getInt("countdown.title.fade-in", 5);
                int stay = cfg.getInt("countdown.title.stay", 10);
                int fadeOut = cfg.getInt("countdown.title.fade-out", 5);
                data.reviver.sendTitle(coloredTitle, coloredSubtitle, fadeIn, stay, fadeOut);
                data.lastTitle = coloredTitle;
                data.lastSubtitle = coloredSubtitle;
            }
            
            // Send to victim too
            String beingRevivedMsg = cfg.getString("dead-player.being-revived.actionbar", "&a&l{reviver} &7is resurrecting you! &e{time}s")
                    .replace("{reviver}", data.reviver.getName())
                    .replace("{time}", String.valueOf(remainingSeconds));
            
            data.victim.spigot().sendMessage(
                net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                net.md_5.bungee.api.chat.TextComponent.fromLegacyText(ColorUtils.color(beingRevivedMsg))
            );
            
        }, 0L, 10L); // Every half second
        
        resData.task = task;
        
        // Send started message
        String startedMsg = cfg.getString("reviver.started.actionbar", "&eHold right-click to resurrect {victim}! &7{time}s")
                .replace("{victim}", victim.getName())
                .replace("{time}", String.valueOf(resTime));
        reviver.spigot().sendMessage(
            net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
            net.md_5.bungee.api.chat.TextComponent.fromLegacyText(ColorUtils.color(startedMsg))
        );
    }
    
    private void completeResurrection(ResurrectionData data) {
        UUID victimId = data.victim.getUniqueId();
        
        // Consume item if configured
        boolean consumeOnUse = cfg.getBoolean("consume-on-use", true);
        if (consumeOnUse && data.itemStack != null) {
            if (data.isMainHand) {
                ItemStack handItem = data.reviver.getInventory().getItemInMainHand();
                if (handItem != null && handItem.isSimilar(data.itemStack)) {
                    if (handItem.getAmount() > 1) {
                        handItem.setAmount(handItem.getAmount() - 1);
                    } else {
                        data.reviver.getInventory().setItemInMainHand(null);
                    }
                }
            } else {
                ItemStack offHandItem = data.reviver.getInventory().getItemInOffHand();
                if (offHandItem != null && offHandItem.isSimilar(data.itemStack)) {
                    if (offHandItem.getAmount() > 1) {
                        offHandItem.setAmount(offHandItem.getAmount() - 1);
                    } else {
                        data.reviver.getInventory().setItemInOffHand(null);
                    }
                }
            }
        }
        
        // Remove from active resurrections
        activeResurrections.remove(victimId);
        revivers.remove(data.reviver.getUniqueId());
        
        // Clean up dead player data
        DeadPlayerData deadData = deadPlayers.remove(victimId);
        if (deadData != null) {
            if (deadData.countdownTask != null) {
                deadData.countdownTask.cancel();
            }
            if (deadData.corpse != null) {
                deadData.corpse.remove();
            }
            if (deadData.hologram != null) {
                deadData.hologram.remove();
            }
            if (deadData.hologram2 != null) {
                deadData.hologram2.remove();
            }
        }
        
        // Play success effects
        String successSound = cfg.getString("reviver.success.sound", null);
        String successParticles = cfg.getString("reviver.success.particles", null);
        if (successSound != null && !ColorUtils.isEmpty(successSound)) {
            c.cris.CrisStealCore.effects.EffectsManager.playSound(data.reviver, successSound);
            c.cris.CrisStealCore.effects.EffectsManager.playSound(data.victim, successSound);
        }
        if (successParticles != null && !ColorUtils.isEmpty(successParticles)) {
            c.cris.CrisStealCore.effects.EffectsManager.playParticle(data.reviver, successParticles);
            c.cris.CrisStealCore.effects.EffectsManager.playParticle(data.victim, successParticles);
        }
        
        // Revive player
        Location reviveLoc = deadData != null ? deadData.location : data.victim.getLocation();
        // Get player's hearts to restore health
        UUID vId = data.victim.getUniqueId();
        int hearts = plugin.getPlayerDataManager().getHearts(vId);
        
        // Teleport and heal player
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (data.victim.isOnline() && data.victim.isDead()) {
                data.victim.spigot().respawn();
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (data.victim.isOnline()) {
                        data.victim.teleport(reviveLoc);
                        plugin.getLifeStealManager().applyMaxHealth(data.victim, hearts);
                        if (data.victim.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH) != null) {
                            double maxHealth = data.victim.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getBaseValue();
                            data.victim.setHealth(maxHealth);
                        }
                        data.victim.setFoodLevel(20);
                        data.victim.setFireTicks(0);
                    }
                }, 1L);
            }
        });
        
        // Send success messages
        String reviverTitle = cfg.getString("reviver.success.title", "&a&lSUCCESS");
        String reviverSubtitle = cfg.getString("reviver.success.subtitle", "&7You resurrected {victim}!")
                .replace("{victim}", data.victim.getName());
        String reviverActionbar = cfg.getString("reviver.success.actionbar", "&aYou successfully resurrected {victim}!")
                .replace("{victim}", data.victim.getName());
        
        if (!ColorUtils.isEmpty(reviverTitle) || !ColorUtils.isEmpty(reviverSubtitle)) {
            int fadeIn = cfg.getInt("reviver.success.title.fade-in", 10);
            int stay = cfg.getInt("reviver.success.title.stay", 40);
            int fadeOut = cfg.getInt("reviver.success.title.fade-out", 10);
            data.reviver.sendTitle(ColorUtils.color(reviverTitle), ColorUtils.color(reviverSubtitle), fadeIn, stay, fadeOut);
        }
        if (!ColorUtils.isEmpty(reviverActionbar)) {
            data.reviver.spigot().sendMessage(
                net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                net.md_5.bungee.api.chat.TextComponent.fromLegacyText(ColorUtils.color(reviverActionbar))
            );
        }
        
        String victimTitle = cfg.getString("dead-player.revived.title", "&a&lYOU WERE RESURRECTED!");
        String victimSubtitle = cfg.getString("dead-player.revived.subtitle", "&7{reviver} brought you back to life!")
                .replace("{reviver}", data.reviver.getName());
        String victimActionbar = cfg.getString("dead-player.revived.actionbar", "&aWelcome back to life!");
        
        if (!ColorUtils.isEmpty(victimTitle) || !ColorUtils.isEmpty(victimSubtitle)) {
            int fadeIn = cfg.getInt("dead-player.revived.title.fade-in", 10);
            int stay = cfg.getInt("dead-player.revived.title.stay", 40);
            int fadeOut = cfg.getInt("dead-player.revived.title.fade-out", 10);
            data.victim.sendTitle(ColorUtils.color(victimTitle), ColorUtils.color(victimSubtitle), fadeIn, stay, fadeOut);
        }
        if (!ColorUtils.isEmpty(victimActionbar)) {
            data.victim.spigot().sendMessage(
                net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                net.md_5.bungee.api.chat.TextComponent.fromLegacyText(ColorUtils.color(victimActionbar))
            );
        }
    }
    
    private void cancelResurrection(Player reviver, Player victim, boolean sendMessage) {
        UUID victimId = victim.getUniqueId();
        ResurrectionData data = activeResurrections.remove(victimId);
        
        if (data != null) {
            if (data.task != null) {
                data.task.cancel();
            }
            
            revivers.remove(reviver.getUniqueId());
            
            DeadPlayerData deadData = deadPlayers.get(victimId);
            if (deadData != null) {
                deadData.currentReviver = null;
            }
            
            if (sendMessage) {
                String cancelledMsg = cfg.getString("reviver.cancelled.actionbar", "&cYou moved! Resurrection cancelled.");
                reviver.spigot().sendMessage(
                    net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                    net.md_5.bungee.api.chat.TextComponent.fromLegacyText(ColorUtils.color(cancelledMsg))
                );
                
                String titleMsg = cfg.getString("countdown.cancelled.title", "&c&lCANCELLED");
                String subtitleMsg = cfg.getString("countdown.cancelled.subtitle", "&7You moved! Resurrection cancelled.");
                reviver.sendTitle(ColorUtils.color(titleMsg), ColorUtils.color(subtitleMsg), 5, 20, 5);
            }
        }
    }
    
    private void handlePermanentDeath(Player victim) {
        UUID victimId = victim.getUniqueId();
        DeadPlayerData deadData = deadPlayers.remove(victimId);
        
        if (deadData != null) {
            if (deadData.countdownTask != null) {
                deadData.countdownTask.cancel();
            }
            if (deadData.corpse != null) {
                deadData.corpse.remove();
            }
            if (deadData.hologram != null) {
                deadData.hologram.remove();
            }
            if (deadData.hologram2 != null) {
                deadData.hologram2.remove();
            }
        }
        
        // Cancel any active resurrection
        if (activeResurrections.containsKey(victimId)) {
            ResurrectionData data = activeResurrections.remove(victimId);
            if (data != null) {
                if (data.task != null) {
                    data.task.cancel();
                }
                if (data.reviver != null) {
                    revivers.remove(data.reviver.getUniqueId());
                }
            }
        }
        
        // Send permanent death message
        String titleMsg = cfg.getString("dead-player.permanent-death.title", "&c&lPERMANENT DEATH");
        String subtitleMsg = cfg.getString("dead-player.permanent-death.subtitle", "&7Your time ran out...");
        String actionbarMsg = cfg.getString("dead-player.permanent-death.actionbar", "&cYou have permanently died.");
        
        victim.sendTitle(ColorUtils.color(titleMsg), ColorUtils.color(subtitleMsg), 10, 60, 10);
        victim.spigot().sendMessage(
            net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
            net.md_5.bungee.api.chat.TextComponent.fromLegacyText(ColorUtils.color(actionbarMsg))
        );
    }
    
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!plugin.getMainConfig().getBoolean("resurrection.enabled", true) || !cfg.getBoolean("enabled", true)) {
            return;
        }
        if (!cfg.getBoolean("cancel-on-move", true)) {
            return;
        }
        
        Player player = event.getPlayer();
        UUID reviverId = player.getUniqueId();
        
        if (revivers.containsKey(reviverId)) {
            UUID victimId = revivers.get(reviverId);
            ResurrectionData data = activeResurrections.get(victimId);
            
            if (data != null) {
                Location from = event.getFrom();
                Location to = event.getTo();
                if (to == null) return;
                // Ignore pure rotation; only cancel on meaningful translation
                boolean movedBlock = (from.getBlockX() != to.getBlockX()) || (from.getBlockY() != to.getBlockY()) || (from.getBlockZ() != to.getBlockZ());
                double dx = to.getX() - from.getX();
                double dy = to.getY() - from.getY();
                double dz = to.getZ() - from.getZ();
                double distSq = dx*dx + dy*dy + dz*dz;
                if (movedBlock || distSq > 0.25) { // ~0.5 blocks threshold
                    cancelResurrection(player, Bukkit.getPlayer(victimId), true);
                }
            }
        }
    }
    
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        
        // Cancel resurrection if player leaves while reviving
        if (revivers.containsKey(playerId)) {
            UUID victimId = revivers.remove(playerId);
            if (victimId != null) {
                ResurrectionData data = activeResurrections.remove(victimId);
                if (data != null && data.task != null) {
                    data.task.cancel();
                }
                DeadPlayerData deadData = deadPlayers.get(victimId);
                if (deadData != null) {
                    deadData.currentReviver = null;
                }
            }
        }
        
        // Clean up if player leaves while dead
        DeadPlayerData deadData = deadPlayers.remove(playerId);
        if (deadData != null) {
            if (deadData.countdownTask != null) {
                deadData.countdownTask.cancel();
            }
            if (deadData.corpse != null) {
                deadData.corpse.remove();
            }
            if (deadData.hologram != null) {
                deadData.hologram.remove();
            }
            if (deadData.hologram2 != null) {
                deadData.hologram2.remove();
            }
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        
        // Only clean up if player is NOT being revived and NOT waiting for resurrection
        // The player respawns automatically on death, but we keep them in deadPlayers
        // until they are actually revived or timeout expires
        if (deadPlayers.containsKey(playerId)) {
            DeadPlayerData deadData = deadPlayers.get(playerId);
            boolean isBeingRevived = activeResurrections.containsKey(playerId);
            if (!isBeingRevived) {
                // If player is no longer considered dead by game logic, remove corpse/hologram
                if (deadData.countdownTask != null) deadData.countdownTask.cancel();
                if (deadData.corpse != null) deadData.corpse.remove();
                if (deadData.hologram != null) deadData.hologram.remove();
                if (deadData.hologram2 != null) deadData.hologram2.remove();
                deadPlayers.remove(playerId);
            }
        }
    }
    
    /**
     * Cleanup method to remove all hologram and corpse entities
     * Should be called on plugin shutdown or server restart
     */
    public void shutdown() {
        
        
        int cleanedCorpses = 0;
        int cleanedHolograms = 0;
        
        // Clean up all dead player data
        for (DeadPlayerData deadData : deadPlayers.values()) {
            if (deadData.countdownTask != null) {
                deadData.countdownTask.cancel();
            }
            
            // Remove corpse
            if (deadData.corpse != null) {
                try {
                    if (!deadData.corpse.isDead() && deadData.corpse.isValid()) {
                        deadData.corpse.remove();
                        cleanedCorpses++;
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("[Resurrection] Error removing corpse: " + e.getMessage());
                }
            }
            
            // Remove hologram
            if (deadData.hologram != null) {
                try {
                    if (!deadData.hologram.isDead() && deadData.hologram.isValid()) {
                        deadData.hologram.remove();
                        cleanedHolograms++;
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("[Resurrection] Error removing hologram: " + e.getMessage());
                }
            }
            
            // Remove hologram2
            if (deadData.hologram2 != null) {
                try {
                    if (!deadData.hologram2.isDead() && deadData.hologram2.isValid()) {
                        deadData.hologram2.remove();
                        cleanedHolograms++;
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("[Resurrection] Error removing hologram2: " + e.getMessage());
                }
            }
        }
        
        // Cancel all active resurrections
        for (ResurrectionData data : activeResurrections.values()) {
            if (data.task != null) {
                data.task.cancel();
            }
        }
        
        // Also scan all worlds for orphaned ArmorStands that might be our holograms/corpses
        // This catches any entities that weren't properly tracked
        for (org.bukkit.World world : Bukkit.getWorlds()) {
            for (org.bukkit.entity.Entity entity : world.getEntities()) {
                if (entity instanceof ArmorStand) {
                    ArmorStand armorStand = (ArmorStand) entity;
                    // Check if it's likely one of our holograms/corpses
                    // They should be invisible, invulnerable, marker, and have a custom name
                    if (armorStand.isInvisible() && 
                        armorStand.isInvulnerable() && 
                        armorStand.isMarker() && 
                        armorStand.isCustomNameVisible() &&
                        armorStand.getCustomName() != null &&
                        !armorStand.isVisible()) {
                        try {
                            String name = armorStand.getCustomName();
                            // Check if name matches our pattern (contains common resurrection text)
                            if (name.contains("✟") || name.contains("DEAD") || name.contains("dead")) {
                                armorStand.remove();
                                cleanedHolograms++; // Could be either, but count as hologram
                                
                            }
                        } catch (Exception e) {
                            plugin.getLogger().warning("[Resurrection] Error removing orphaned ArmorStand: " + e.getMessage());
                        }
                    }
                }
            }
        }
        
        // Clear all maps
        deadPlayers.clear();
        activeResurrections.clear();
        revivers.clear();
        
        
    }
    
    // Data classes
    private static class ResurrectionData {
        Player reviver;
        Player victim;
        long startTime;
        long duration;
        Location startLocation;
        boolean cancelOnMove;
        BukkitTask task;
        ItemStack itemStack; // Item used for resurrection
        boolean isMainHand; // Whether item was in main hand or off hand
        String lastTitle = ""; // Cache last title sent
        String lastSubtitle = ""; // Cache last subtitle sent
    }
    
    private static class DeadPlayerData {
        Location location;
        long deathTime;
        long timeout;
        ArmorStand corpse;
        ArmorStand hologram; // Separate hologram if configured
        ArmorStand hologram2; // Second line of hologram if configured
        BukkitTask countdownTask;
        UUID currentReviver;
        long resurrectionStart;
        String lastTitle = ""; // Cache last title sent
        String lastSubtitle = ""; // Cache last subtitle sent
    }
}

