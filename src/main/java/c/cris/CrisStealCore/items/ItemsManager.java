package c.cris.CrisStealCore.items;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.attribute.Attribute;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;

import java.io.File;
import java.util.*;

import java.net.URL;
import java.nio.charset.StandardCharsets;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;
import c.cris.CrisStealCore.effects.EffectsManager;

public class ItemsManager implements Listener {

    private final Main plugin;
    private final File itemsFolder;
    private final Map<String, CustomItem> idToItem = new HashMap<>();
    private final NamespacedKey keyId;

    public ItemsManager(Main plugin) {
        this.plugin = plugin;
        this.itemsFolder = new File(plugin.getDataFolder(), "items");
        if (!itemsFolder.exists()) {
            itemsFolder.mkdirs();
            plugin.getLogger().info("Created items folder: " + itemsFolder.getAbsolutePath());
        }
        this.keyId = new NamespacedKey(plugin, "cris_item_id");
        this.passiveActionsManager = new PassiveActionsManager(plugin, this);
        loadAll();
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }


    public void reload() {
        idToItem.clear();
        loadAll();
    }

    private void loadAll() {
        File[] files = itemsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            plugin.getLogger().warning("No .yml files found in items folder: " + itemsFolder.getAbsolutePath());
            return;
        }
        
        plugin.getLogger().info("Found " + files.length + " item files to load...");
        
        for (File file : files) {
            try {
                FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
                String id = file.getName().substring(0, file.getName().length() - 4);
                plugin.getLogger().info("Loading item: " + id + " from " + file.getName());
                
                CustomItem item = CustomItem.fromConfig(id, cfg);
                if (item != null) {
                    idToItem.put(id.toLowerCase(Locale.ROOT), item);
                    plugin.getLogger().info("Successfully loaded item: " + id);
                } else {
                    plugin.getLogger().warning("Failed to create item from config: " + id);
                }
            } catch (Exception ex) {
                plugin.getLogger().severe("Failed loading item " + file.getName() + ": " + ex.getMessage());
                ex.printStackTrace();
            }
        }
        
        plugin.getLogger().info("Items loading complete. Total loaded: " + idToItem.size());
    }

    public CustomItem getItem(String id) {
        return idToItem.get(id.toLowerCase(Locale.ROOT));
    }

    public java.util.Collection<String> getItemIds() {
        return new java.util.ArrayList<>(idToItem.keySet());
    }

    public ItemStack buildItem(String id) {
        CustomItem ci = getItem(id);
        return ci != null ? ci.build(plugin, keyId) : null;
    }

    public void give(Player player, String id, int amount) {
        ItemStack proto = buildItem(id);
        if (proto == null) {
            plugin.getLogger().warning("Failed to build item: " + id);
            return;
        }
        int remaining = Math.max(1, amount);
        while (remaining > 0) {
            ItemStack stack = proto.clone();
            int giveNow = Math.min(remaining, 64);
            stack.setAmount(giveNow);
            player.getInventory().addItem(stack);
            remaining -= giveNow;
        }
    }

    public boolean itemExists(String id) {
        return idToItem.containsKey(id.toLowerCase(Locale.ROOT));
    }

    public void handleFirstJoin(Player player) {
        UUID uuid = player.getUniqueId();
        FileConfiguration playerCfg = plugin.getPlayerDataManager().getConfig(uuid);
        java.util.List<String> givenItems = playerCfg.getStringList("first-join-items");
        
        for (CustomItem ci : idToItem.values()) {
            if (ci.firstJoin && !givenItems.contains(ci.id)) {
                give(player, ci.id, 1);
                givenItems.add(ci.id);
            }
        }
        
        if (!givenItems.isEmpty()) {
            playerCfg.set("first-join-items", givenItems);
            plugin.getPlayerDataManager().saveConfig(uuid, playerCfg);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = false)
    public void onUse(PlayerInteractEvent event) {
        Player p = event.getPlayer();
        // If resurrection logic intentionally cancelled this click, skip once
        if (plugin.getResurrectionManager() != null && plugin.getResurrectionManager().consumeIgnoreNextItemUse(p.getUniqueId())) {
            return;
        }
        ItemStack used = p.getInventory().getItemInMainHand();
        String id = null;
        boolean mainHand = true;
        if (used != null && used.getType() != Material.AIR && used.getItemMeta() != null) {
            id = used.getItemMeta().getPersistentDataContainer().get(keyId, PersistentDataType.STRING);
        }
        if (id == null) {
            used = p.getInventory().getItemInOffHand();
            if (used != null && used.getType() != Material.AIR && used.getItemMeta() != null) {
                id = used.getItemMeta().getPersistentDataContainer().get(keyId, PersistentDataType.STRING);
                mainHand = false;
            }
        }
        if (id == null) return;

        CustomItem ci = getItem(id);
        if (ci == null) return;

        if (!ci.activatorMatches(event)) return;

        // Worlds disable
        if (ci.disabledWorlds.contains(p.getWorld().getName())) {
            event.setCancelled(true);
            return;
        }

        // Permission
        if (ci.needPermission && ci.permissionNode != null && !p.hasPermission(ci.permissionNode)) {
            if (ci.permissionMessage != null && !ColorUtils.isEmpty(ci.permissionMessage)) {
                p.sendMessage(ColorUtils.color(ci.permissionMessage));
            }
            // Play denied effect
            if (ci.deniedSound != null) {
                EffectsManager.playSound(p, ci.deniedSound);
            }
            if (ci.particlesDenied != null) {
                EffectsManager.playParticle(p, ci.particlesDenied);
            }
            // Extras denied visuals
            showExtras(p, ci.extrasDenied);
            event.setCancelled(true);
            return;
        }

        // Requirements
        if (!checkRequirements(p, ci)) {
            // Denied effects/messages already handled in checkRequirements
            event.setCancelled(true);
            return;
        }

        // Cooldown
        long now = System.currentTimeMillis();
        long next = plugin.getPlayerDataManager().getCooldown(p.getUniqueId(), "item_" + id);
        if (ci.cooldownMillis > 0 && next > now) {
            String msg = ci.onCooldownMessage != null ? ci.onCooldownMessage : "This item is on cooldown!";
            if (!ColorUtils.isEmpty(msg)) {
                long remainingMillis = next - now;
                String formattedCooldown = formatCooldown(remainingMillis);
                msg = msg.replace("{cooldown}", formattedCooldown);
                if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                    try {
                        msg = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(p, msg);
                    } catch (Throwable ignored) {}
                }
                p.sendMessage(ColorUtils.color(msg));
            }
            // Play cooldown effect
            EffectsManager.playCooldownEffect(p);
            // Extras denied visuals (cooldown is a denial case)
            showExtras(p, ci.extrasDenied);
            event.setCancelled(true);
            return;
        }

        // Mana requirement check
        if (ci.needMana > 0) {
            try {
                if (org.bukkit.Bukkit.getPluginManager().getPlugin("AuraSkills") != null) {
                    Class<?> apiClass = Class.forName("dev.aurelium.auraskills.api.AuraSkillsApi");
                    java.lang.reflect.Method getMethod = apiClass.getMethod("get");
                    Object api = getMethod.invoke(null);
                    java.lang.reflect.Method getUserMethod = apiClass.getMethod("getUser", java.util.UUID.class);
                    Object asUser = getUserMethod.invoke(api, p.getUniqueId());
                    if (asUser != null) {
                        java.lang.reflect.Method getManaMethod = asUser.getClass().getMethod("getMana");
                        double currentMana = (Double) getManaMethod.invoke(asUser);
                        if (currentMana < ci.needMana) {
                            if (ci.deniedSound != null) EffectsManager.playSound(p, ci.deniedSound);
                            if (ci.particlesDenied != null) EffectsManager.playParticle(p, ci.particlesDenied);
                            showExtras(p, ci.extrasDenied);
                            event.setCancelled(true);
                            return;
                        }
                        java.lang.reflect.Method setManaMethod = asUser.getClass().getMethod("setMana", double.class);
                        setManaMethod.invoke(asUser, currentMana - ci.needMana);
                    }
                }
            } catch (Throwable ignored) {}
        }

        // Execute commands
        for (String cmd : ci.commands) {
            String parsed = cmd.replace("%player_name%", p.getName());
            // Apply PlaceholderAPI if present
            if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                try {
                    parsed = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(p, parsed);
                } catch (Throwable ignored) {}
            }
            boolean asPlayer = ci.executeAs != null && ci.executeAs.equalsIgnoreCase("PLAYER");
            if (asPlayer) {
                p.performCommand(parsed);
            } else {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
            }
        }

        if (ci.whenUsingMessage != null && !ColorUtils.isEmpty(ci.whenUsingMessage)) {
            String msg = ci.whenUsingMessage;
            if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                try { msg = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(p, msg); } catch (Throwable ignored) {}
            }
            p.sendMessage(ColorUtils.color(msg));
        }

        // Play success effects
        if (ci.sound != null) {
            EffectsManager.playSound(p, ci.sound);
        }
        if (ci.particlesSuccess != null) {
            EffectsManager.playParticle(p, ci.particlesSuccess);
        }

        // Extras success visuals
        showExtras(p, ci.extrasSuccess);

        if (ci.consumeUse && used != null) {
            used.setAmount(used.getAmount() - 1);
        }

        if (ci.cooldownMillis > 0) {
            plugin.getPlayerDataManager().setCooldown(p.getUniqueId(), "item_" + id, now + ci.cooldownMillis);
        }

        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (event.getItemInHand() == null) return;
        ItemMeta meta = event.getItemInHand().getItemMeta();
        if (meta == null) return;
        String id = meta.getPersistentDataContainer().get(keyId, PersistentDataType.STRING);
        if (id == null) return;

        CustomItem ci = getItem(id);
        if (ci == null) return;

        if (ci.cancelPlace) {
            event.setCancelled(true);
            // Message is hardcoded, so we keep it
            event.getPlayer().sendMessage(ColorUtils.color("&cYou cannot place this item!"));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrop(PlayerDropItemEvent event) {
        if (event.getItemDrop() == null || event.getItemDrop().getItemStack() == null) return;
        ItemMeta meta = event.getItemDrop().getItemStack().getItemMeta();
        if (meta == null) return;
        String id = meta.getPersistentDataContainer().get(keyId, PersistentDataType.STRING);
        if (id == null) return;

        CustomItem ci = getItem(id);
        if (ci == null) return;

        if (ci.disableDrop) {
            event.setCancelled(true);
            if (ci.disableDropMessage != null && !ColorUtils.isEmpty(ci.disableDropMessage)) {
                event.getPlayer().sendMessage(ColorUtils.color(ci.disableDropMessage));
            }
            return;
        }

        // Handle DROP_ACTIVATE
        if ("DROP_ACTIVATE".equals(ci.activatorOption)) {
            event.setCancelled(true); // Cancel the drop
            handleItemActivation(event.getPlayer(), ci, id);
        }
    }

    public String getItemId(ItemStack item) {
        if (item == null || item.getType().isAir()) return null;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return null;
        return meta.getPersistentDataContainer().get(keyId, PersistentDataType.STRING);
    }
    
    private final PassiveActionsManager passiveActionsManager;
    
    public PassiveActionsManager getPassiveActionsManager() {
        return passiveActionsManager;
    }
    
    public void shutdown() {
        if (passiveActionsManager != null) {
            passiveActionsManager.shutdown();
        }
    }
    
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (passiveActionsManager != null) {
            passiveActionsManager.onPlayerQuit(event.getPlayer());
        }
    }

    private void handleItemActivation(Player player, CustomItem ci, String id) {
        // Worlds disable
        if (ci.disabledWorlds.contains(player.getWorld().getName())) {
            return;
        }

        // Permission
        if (ci.needPermission && ci.permissionNode != null && !player.hasPermission(ci.permissionNode)) {
            if (ci.permissionMessage != null && !ColorUtils.isEmpty(ci.permissionMessage)) {
                player.sendMessage(ColorUtils.color(ci.permissionMessage));
            }
            // Play denied effect
            if (ci.deniedSound != null) {
                EffectsManager.playSound(player, ci.deniedSound);
            }
            if (ci.particlesDenied != null) {
                EffectsManager.playParticle(player, ci.particlesDenied);
            }
            // Extras denied visuals
            showExtras(player, ci.extrasDenied);
            return;
        }

        // Requirements
        if (!checkRequirements(player, ci)) {
            return;
        }

        // Cooldown
        long now = System.currentTimeMillis();
        long next = plugin.getPlayerDataManager().getCooldown(player.getUniqueId(), "item_" + id);
        if (ci.cooldownMillis > 0 && next > now) {
            String msg = ci.onCooldownMessage != null ? ci.onCooldownMessage : "This item is on cooldown!";
            if (!ColorUtils.isEmpty(msg)) {
                // Replace internal variables first ({cooldown})
                long remainingMillis = next - now;
                String formattedCooldown = formatCooldown(remainingMillis);
                msg = msg.replace("{cooldown}", formattedCooldown);
                // Apply PlaceholderAPI if present
                if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                    try {
                        msg = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, msg);
                    } catch (Throwable ignored) {}
                }
                player.sendMessage(ColorUtils.color(msg));
            }
            // Play cooldown effect
            EffectsManager.playCooldownEffect(player);
            // Extras denied visuals (cooldown)
            showExtras(player, ci.extrasDenied);
            return;
        }

        // Mana requirement check
        if (ci.needMana > 0) {
            try {
                if (org.bukkit.Bukkit.getPluginManager().getPlugin("AuraSkills") != null) {
                    Class<?> apiClass = Class.forName("dev.aurelium.auraskills.api.AuraSkillsApi");
                    java.lang.reflect.Method getMethod = apiClass.getMethod("get");
                    Object api = getMethod.invoke(null);
                    java.lang.reflect.Method getUserMethod = apiClass.getMethod("getUser", java.util.UUID.class);
                    Object asUser = getUserMethod.invoke(api, player.getUniqueId());
                    if (asUser != null) {
                        java.lang.reflect.Method getManaMethod = asUser.getClass().getMethod("getMana");
                        double currentMana = (Double) getManaMethod.invoke(asUser);
                        if (currentMana < ci.needMana) {
                            if (ci.deniedSound != null) EffectsManager.playSound(player, ci.deniedSound);
                            if (ci.particlesDenied != null) EffectsManager.playParticle(player, ci.particlesDenied);
                            showExtras(player, ci.extrasDenied);
                            return;
                        }
                        java.lang.reflect.Method setManaMethod = asUser.getClass().getMethod("setMana", double.class);
                        setManaMethod.invoke(asUser, currentMana - ci.needMana);
                    }
                }
            } catch (Throwable ignored) {}
        }

        // Execute commands
        for (String cmd : ci.commands) {
            String parsed = cmd.replace("%player_name%", player.getName());
            // Apply PlaceholderAPI if present
            if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                try {
                    parsed = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, parsed);
                } catch (Throwable ignored) {}
            }
            boolean asPlayer = ci.executeAs != null && ci.executeAs.equalsIgnoreCase("PLAYER");
            if (asPlayer) {
                player.performCommand(parsed);
            } else {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
            }
        }

        if (ci.whenUsingMessage != null && !ColorUtils.isEmpty(ci.whenUsingMessage)) {
            String msg = ci.whenUsingMessage;
            if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                try { msg = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, msg); } catch (Throwable ignored) {}
            }
            player.sendMessage(ColorUtils.color(msg));
        }

        // Play success effects
        if (ci.sound != null) {
            EffectsManager.playSound(player, ci.sound);
        }
        if (ci.particlesSuccess != null) {
            EffectsManager.playParticle(player, ci.particlesSuccess);
        }

        // Extras success visuals
        showExtras(player, ci.extrasSuccess);

        // Show title/subtitle/actionbar messages
        if ((ci.titleMessage != null && !ColorUtils.isEmpty(ci.titleMessage)) || (ci.subtitleMessage != null && !ColorUtils.isEmpty(ci.subtitleMessage))) {
            String title = (ci.titleMessage != null && !ColorUtils.isEmpty(ci.titleMessage)) ? ci.titleMessage : "";
            String subtitle = (ci.subtitleMessage != null && !ColorUtils.isEmpty(ci.subtitleMessage)) ? ci.subtitleMessage : "";
            
            // Apply PlaceholderAPI if present
            if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                try {
                    if (!ColorUtils.isEmpty(title)) title = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, title);
                    if (!ColorUtils.isEmpty(subtitle)) subtitle = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, subtitle);
                } catch (Throwable ignored) {}
            }
            
            if (!ColorUtils.isEmpty(title) || !ColorUtils.isEmpty(subtitle)) {
                player.sendTitle(ColorUtils.color(title), ColorUtils.color(subtitle), ci.titleFadeIn, ci.titleStay, ci.titleFadeOut);
            }
        }
        
        if (ci.actionBarMessage != null && !ColorUtils.isEmpty(ci.actionBarMessage)) {
            String actionBar = ci.actionBarMessage;
            
            // Apply PlaceholderAPI if present
            if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                try {
                    actionBar = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, actionBar);
                } catch (Throwable ignored) {}
            }
            
            player.sendActionBar(ColorUtils.color(actionBar));
        }

        if (ci.consumeUse) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand != null && hand.getType() != Material.AIR) {
                int amt = hand.getAmount();
                if (amt > 1) hand.setAmount(amt - 1);
                else player.getInventory().setItemInMainHand(null);
            }
        }

        if (ci.cooldownMillis > 0) {
            plugin.getPlayerDataManager().setCooldown(player.getUniqueId(), "item_" + id, now + ci.cooldownMillis);
        }
    }

    private boolean checkRequirements(Player player, CustomItem ci) {
        // Evaluate logical requirements (need-to-activate)
        if (ci.requirements != null && !ci.requirements.isEmpty()) {
            for (Requirement req : ci.requirements) {
                if (!req.meets(player, plugin)) {
                    // send messages
                    if (req.messages != null) {
                        for (String line : req.messages) {
                            if (ColorUtils.isEmpty(line)) continue;
                            String msg = line.replace("%player_name%", player.getName());
                            if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                                try { msg = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, msg); } catch (Throwable ignored) {}
                            }
                            player.sendMessage(ColorUtils.color(msg));
                        }
                    }
                    // denied sfx
                    if (ci.deniedSound != null) EffectsManager.playSound(player, ci.deniedSound);
                    if (ci.particlesDenied != null) EffectsManager.playParticle(player, ci.particlesDenied);
                    // extras denied
                    showExtras(player, ci.extrasDenied);
                    return false;
                }
            }
        }

        // Money requires
        if (ci.moneyRequirements != null && !ci.moneyRequirements.isEmpty()) {
            for (MoneyRequirement mr : ci.moneyRequirements) {
                if (!mr.meets(player, plugin)) {
                    if (mr.messages != null) {
                        for (String line : mr.messages) {
                            if (ColorUtils.isEmpty(line)) continue;
                            String msg = line.replace("%player_name%", player.getName());
                            if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                                try { msg = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, msg); } catch (Throwable ignored) {}
                            }
                            player.sendMessage(ColorUtils.color(msg));
                        }
                    }
                    if (ci.deniedSound != null) EffectsManager.playSound(player, ci.deniedSound);
                    if (ci.particlesDenied != null) EffectsManager.playParticle(player, ci.particlesDenied);
                    showExtras(player, ci.extrasDenied);
                    return false;
                }
            }
        }
        return true;
    }

    private void showExtras(Player player, DisplayExtras extras) {
        if (extras == null) return;
        String title = (extras.title != null && !ColorUtils.isEmpty(extras.title)) ? extras.title : "";
        String subtitle = (extras.subtitle != null && !ColorUtils.isEmpty(extras.subtitle)) ? extras.subtitle : "";
        String actionBar = (extras.actionBar != null && !ColorUtils.isEmpty(extras.actionBar)) ? extras.actionBar : null;

        if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                if (!ColorUtils.isEmpty(title)) title = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, title);
                if (!ColorUtils.isEmpty(subtitle)) subtitle = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, subtitle);
                if (actionBar != null) actionBar = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, actionBar);
            } catch (Throwable ignored) {}
        }

        if (!ColorUtils.isEmpty(title) || !ColorUtils.isEmpty(subtitle)) {
            player.sendTitle(ColorUtils.color(title), ColorUtils.color(subtitle), extras.fadeIn, extras.stay, extras.fadeOut);
        }
        if (actionBar != null && !ColorUtils.isEmpty(actionBar)) {
            player.sendActionBar(ColorUtils.color(actionBar));
        }
    }

    public static class CustomItem {
        public final String id;
        public String name;
        public String material;
        public List<String> lore = new ArrayList<>();
        public boolean glow;
        public boolean unbreakable;
        public boolean consumeUse;
        public boolean firstJoin;
        public boolean needPermission;
        public String permissionNode;
        public String permissionMessage;
        public List<ItemFlag> flags = new ArrayList<>();
        public Set<String> disabledWorlds = new HashSet<>();
        public long cooldownMillis;
        public String activatorOption; // ALL_CLICK, RIGHT_CLICK, LEFT_CLICK, SHIFT_RIGHT_CLICK, SHIFT_LEFT_CLICK
        public List<String> commands = new ArrayList<>();
        public String onCooldownMessage;
        public String whenUsingMessage;
        public boolean cancelPlace;
        public String sound;
        public String particlesSuccess;
        public String particlesDenied;
        public String deniedSound;
        public boolean disableDrop;
        public String disableDropMessage;
        public int customModelData;
        public String executeAs;
        public String titleMessage;
        public String subtitleMessage;
        public String actionBarMessage;
        public int titleFadeIn;
        public int titleStay;
        public int titleFadeOut;
        public DisplayExtras extrasSuccess;
        public DisplayExtras extrasDenied;
        public java.util.List<Requirement> requirements;
        public java.util.List<MoneyRequirement> moneyRequirements;
        public double needMana;
        public PassiveConfig passiveActions;
        public Map<Enchantment, Integer> enchants = new HashMap<>();

        private CustomItem(String id) { this.id = id; }
        
        public static class PassiveConfig {
            public String when; // INVENTORY, HAND, OFF_HAND, ALL_HANDS
            public List<PassiveEffect> effects = new ArrayList<>();
        }
        
        public static class PassiveEffect {
            public String type; // INCREASE_STRENGTH, INCREASE_HEARTS, BOOST_SPEED, etc.
            public double value;
            
            public static PassiveEffect fromString(String str) {
                if (str == null || str.trim().isEmpty()) return null;
                String[] parts = str.split(",");
                if (parts.length < 2) return null;
                
                PassiveEffect effect = new PassiveEffect();
                effect.type = parts[0].trim();
                try {
                    effect.value = Double.parseDouble(parts[1].trim());
                } catch (NumberFormatException e) {
                    return null;
                }
                return effect;
            }
        }

        public static CustomItem fromConfig(String id, FileConfiguration cfg) {
            CustomItem ci = new CustomItem(id);
            ci.name = cfg.getString("name", id);
            ci.material = cfg.getString("material", "STONE");
            ci.lore = cfg.getStringList("lore");
            ci.glow = cfg.getBoolean("glow", false);
            ci.unbreakable = cfg.getBoolean("unbreakable", false);
            ci.consumeUse = false;
            ci.firstJoin = cfg.getBoolean("first-join", false);
            ci.needPermission = cfg.getBoolean("need-permission", false);
            ci.permissionNode = cfg.getString("need-permission.node", null);
            ci.permissionMessage = cfg.getString("need-permission.message", null);
            ci.needMana = cfg.getDouble("need-mana", 0.0);
            for (String f : cfg.getStringList("Hiders")) {
                try { ci.flags.add(ItemFlag.valueOf(f)); } catch (Exception ignored) {}
            }
            ci.disabledWorlds.addAll(cfg.getStringList("disable-world"));
            long ticks = cfg.getLong("cooldown", 0L);
            ci.cooldownMillis = ticks <= 0 ? 0L : (ticks * 1000L);
            ci.cancelPlace = cfg.getBoolean("cancel_place", false);
            ci.disableDrop = cfg.getBoolean("disable_drop", false);
            ci.disableDropMessage = cfg.getString("disable_drop_message", "&cYou cannot drop this item!");
            ci.customModelData = cfg.getInt("custom-model-data", 0);
            
            // Parse enchants
            List<String> enchantList = cfg.getStringList("Enchants");
            if (enchantList != null && !enchantList.isEmpty()) {
                for (String enchantStr : enchantList) {
                    if (enchantStr == null || enchantStr.trim().isEmpty()) continue;
                    String[] parts = enchantStr.split(",");
                    if (parts.length < 2) continue;
                    try {
                        String enchantName = parts[0].trim().toUpperCase(Locale.ROOT);
                        int level = Integer.parseInt(parts[1].trim());
                        Enchantment enchant = null;
                        // Try modern method first (1.13+)
                        try {
                            org.bukkit.NamespacedKey key = org.bukkit.NamespacedKey.minecraft(enchantName.toLowerCase(Locale.ROOT));
                            enchant = Enchantment.getByKey(key);
                        } catch (Exception ignored) {}
                        // Fallback to old method for compatibility
                        if (enchant == null) {
                            enchant = Enchantment.getByName(enchantName);
                        }
                        if (enchant != null) {
                            ci.enchants.put(enchant, level);
                        }
                    } catch (Exception ignored) {}
                }
            }
            
            ConfigurationSection activators = cfg.getConfigurationSection("activators");
            if (activators != null) {
                // Check if consume-use is set at root level (for backwards compatibility)
                if (cfg.isSet("consume-use")) {
                    ci.consumeUse = cfg.getBoolean("consume-use", false);
                }
                
                for (String key : activators.getKeys(false)) {
                    ConfigurationSection a = activators.getConfigurationSection(key);
                    if (a == null) continue;
                    ci.activatorOption = a.getString("option", "ALL_CLICK");
                    ci.commands = a.getStringList("commands");
                    ci.executeAs = a.getString("execute-as", "CONSOLE");
                    ci.sound = a.getString("sound", null);
                    ci.particlesSuccess = a.getString("particles-success", null);
                    ci.particlesDenied = a.getString("particles-denied", null);
                    ci.onCooldownMessage = a.getString("messages.on-cooldown", null);
                    ci.whenUsingMessage = a.getString("messages.when-using", null);
                    ci.deniedSound = a.getString("messages.denied_sound", null);
                    
                    // Check if consume-use is set in this activator section
                    if (a.isSet("consume-use")) {
                        ci.consumeUse = a.getBoolean("consume-use", false);
                    }

                    // Parse extras-success
                    ConfigurationSection xs = a.getConfigurationSection("extras-success");
                    if (xs != null) {
                        DisplayExtras ex = new DisplayExtras();
                        ex.title = xs.getString("title.message", null);
                        ex.subtitle = xs.getString("subtitle.message", null);
                        ex.actionBar = xs.getString("actionbar.message", null);
                        ex.fadeIn = xs.getInt("title.fade-in", 10);
                        ex.stay = xs.getInt("title.stay", 70);
                        ex.fadeOut = xs.getInt("title.fade-out", 20);
                        ci.extrasSuccess = ex;
                    }

                    // Parse extras-denied
                    ConfigurationSection xd = a.getConfigurationSection("extras-denied");
                    if (xd != null) {
                        DisplayExtras ex = new DisplayExtras();
                        ex.title = xd.getString("title.message", null);
                        ex.subtitle = xd.getString("subtitle.message", null);
                        ex.actionBar = xd.getString("actionbar.message", null);
                        ex.fadeIn = xd.getInt("title.fade-in", 10);
                        ex.stay = xd.getInt("title.stay", 70);
                        ex.fadeOut = xd.getInt("title.fade-out", 20);
                        ci.extrasDenied = ex;
                    }
                    break; // first activator for now
                }
            } else {
                ci.activatorOption = "ALL_CLICK";
            }
            
            // Title/Subtitle/ActionBar messages (read after activators to avoid conflicts)
            ci.titleMessage = cfg.getString("title.message", null);
            ci.subtitleMessage = cfg.getString("subtitle.message", null);
            ci.actionBarMessage = cfg.getString("actionbar.message", null);
            ci.titleFadeIn = cfg.getInt("title.fade-in", 10);
            ci.titleStay = cfg.getInt("title.stay", 70);
            ci.titleFadeOut = cfg.getInt("title.fade-out", 20);
            
            // Debug log for loaded messages
            if (ci.titleMessage != null || ci.subtitleMessage != null || ci.actionBarMessage != null) {
                // Debug log removed to avoid static context issue
            }

            // Requirements parsing
            ci.requirements = new ArrayList<>();
            ConfigurationSection reqSec = cfg.getConfigurationSection("need-to-activate");
            if (reqSec != null) {
                for (String key : reqSec.getKeys(false)) {
                    if (key.equalsIgnoreCase("money_requires") || key.equalsIgnoreCase("money-requires")) continue;
                    ConfigurationSection one = reqSec.getConfigurationSection(key);
                    if (one != null) {
                        List<String> conds = one.getStringList("conditions");
                        List<String> msgs = one.getStringList("messages");
                        if (!conds.isEmpty()) {
                            Requirement r = new Requirement(conds, msgs);
                            ci.requirements.add(r);
                        }
                    } else {
                        // Legacy forgiving format: list at need-to-activate.<key>
                        List<String> conds = reqSec.getStringList(key);
                        if (!conds.isEmpty()) {
                            List<String> msgs = reqSec.getStringList(key + ".messages");
                            Requirement r = new Requirement(conds, msgs);
                            ci.requirements.add(r);
                        }
                    }
                }
            }

            // Money requirements parsing
            ci.moneyRequirements = new ArrayList<>();
            List<String> mreq = cfg.getStringList("money_requires");
            if (mreq == null || mreq.isEmpty()) {
                // also support nested under need-to-activate.money_requires
                mreq = reqSec != null ? reqSec.getStringList("money_requires") : java.util.Collections.emptyList();
            }
            if (mreq != null && !mreq.isEmpty()) {
                List<String> msgs = cfg.getStringList("money_requires_messages");
                if (msgs == null || msgs.isEmpty()) msgs = reqSec != null ? reqSec.getStringList("money_requires_messages") : java.util.Collections.emptyList();
                for (String s : mreq) {
                    MoneyRequirement mr = MoneyRequirement.fromString(s, msgs);
                    if (mr != null) ci.moneyRequirements.add(mr);
                }
            }
            
            // Passive actions parsing
            ConfigurationSection passiveActionsSec = cfg.getConfigurationSection("passive-actions");
            if (passiveActionsSec != null) {
                PassiveConfig passiveConfig = new PassiveConfig();
                passiveConfig.when = passiveActionsSec.getString("when", "INVENTORY").toUpperCase();
                
                // Parse all passive groups
                for (String passiveKey : passiveActionsSec.getKeys(false)) {
                    if (passiveKey.equalsIgnoreCase("when")) continue;
                    
                    List<String> effects = passiveActionsSec.getStringList(passiveKey);
                    for (String effectStr : effects) {
                        PassiveEffect effect = PassiveEffect.fromString(effectStr);
                        if (effect != null) {
                            passiveConfig.effects.add(effect);
                        }
                    }
                }
                
                if (!passiveConfig.effects.isEmpty()) {
                    ci.passiveActions = passiveConfig;
                }
            }
            
            return ci;
        }
        public ItemStack build(Main plugin, NamespacedKey idKey) {
            ItemStack stack = buildMaterial(this.material, plugin);
            ItemMeta meta = stack.getItemMeta();
            if (meta == null) return stack;
            
            // Preserve skull profile if it's a player head
            org.bukkit.profile.PlayerProfile preservedProfile = null;
            if (meta instanceof org.bukkit.inventory.meta.SkullMeta skullMeta && skullMeta.getOwnerProfile() != null) {
                preservedProfile = skullMeta.getOwnerProfile();
            }
            
            if (name != null) meta.setDisplayName(ColorUtils.color(name));
            if (!lore.isEmpty()) {
                List<String> colored = new ArrayList<>();
                for (String s : lore) colored.add(ColorUtils.color(s));
                meta.setLore(colored);
            }
            if (unbreakable) meta.setUnbreakable(true);
            if (glow) meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            // Apply custom enchants
            for (Map.Entry<Enchantment, Integer> enchantEntry : enchants.entrySet()) {
                meta.addEnchant(enchantEntry.getKey(), enchantEntry.getValue(), true);
            }
            if (!flags.isEmpty()) meta.addItemFlags(flags.toArray(new ItemFlag[0]));
            if (customModelData > 0) meta.setCustomModelData(customModelData);
            meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
            
            // Restore skull profile if it was preserved
            if (preservedProfile != null && meta instanceof org.bukkit.inventory.meta.SkullMeta skullMeta) {
                skullMeta.setOwnerProfile(preservedProfile);
            }
            
            stack.setItemMeta(meta);
            
            return stack;
        }

        private ItemStack buildMaterial(String mat, Main plugin) {
            if (mat != null && mat.startsWith("head-")) {
                String textureValue = mat.substring("head-".length());
                return createCustomHead(textureValue, plugin);
            }
            Material m = Material.matchMaterial(mat == null ? "STONE" : mat);
            if (m == null) m = Material.STONE;
            return new ItemStack(m);
        }
        
        private ItemStack createCustomHead(String value, JavaPlugin plugin) {
            ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) skull.getItemMeta();
            if (meta == null || value == null || value.isEmpty()) return skull;
        
            try {
                String trimmed = value.trim();
        
                PlayerProfile profile = Bukkit.createProfile(UUID.randomUUID());
                String skinUrl = null;
        
                // 1) Intentar detectar Base64 probándolo: caracteres válidos + intento de decodificación
                boolean maybeBase64 = false;
                String base64Candidate = trimmed.replaceAll("\\s+", ""); // quitar espacios por si acaso
        
                // patrón básico: sólo caracteres base64 y longitud múltiplo de 4
                if (base64Candidate.matches("^[A-Za-z0-9+/=\\r\\n]+$") && (base64Candidate.length() >= 16)) {
                    // intentar decodificar de forma segura
                    try {
                        byte[] decoded = Base64.getDecoder().decode(base64Candidate);
                        String decodedStr = new String(decoded, StandardCharsets.UTF_8);
        
                        // si el decodedStr contiene pistas (textures o http) lo asumimos como JSON válido
                        if (decodedStr.contains("textures") || decodedStr.contains("http")) {
                            maybeBase64 = true;
                            // extraer URL del JSON decodificado
                            int idx = decodedStr.indexOf("\"url\":\"");
                            if (idx != -1) {
                                int start = idx + "\"url\":\"".length();
                                int end = decodedStr.indexOf("\"", start);
                                if (end != -1) {
                                    skinUrl = decodedStr.substring(start, end);
                                }
                            } else {
                                // fallback buscar "http"
                                int httpIdx = decodedStr.indexOf("http");
                                if (httpIdx != -1) {
                                    int end = decodedStr.indexOf("\"", httpIdx);
                                    if (end == -1) end = decodedStr.length();
                                    skinUrl = decodedStr.substring(httpIdx, end);
                                }
                            }
        
                            if (plugin != null) {
                                plugin.getLogger().finer("Decoded Base64 head payload preview: " +
                                    decodedStr.substring(0, Math.min(120, decodedStr.length())));
                            }
                        }
                    } catch (IllegalArgumentException ignored) {
                        // no era Base64 válido, will handle later
                    }
                }
        
                // 2) Si no se obtuvo URL desde Base64, tratar como URL o texture hash
                if (skinUrl == null) {
                    boolean looksUrl = trimmed.startsWith("http://") || trimmed.startsWith("https://");
                    if (maybeBase64 && skinUrl == null) {
                        // fue base64 pero no contuvo URL, no forzar; tratar como hash si es plausible
                        // fallthrough: try as hash or as URL
                    }
        
                    if (looksUrl) {
                        skinUrl = trimmed;
                    } else {
                        // asumir texture hash o id corto
                        // si la cadena contiene solamente hex/caracteres típicos de hash, la tratamos así
                        if (trimmed.matches("^[A-Za-z0-9_\\-]+$")) {
                            skinUrl = "https://textures.minecraft.net/texture/" + trimmed;
                        } else {
                            // por seguridad, intentar poner https:// delante si parece dominio/URL parcial
                            if (trimmed.contains(".minecraft") || trimmed.contains("textures.minecraft.net") || trimmed.contains("http")) {
                                skinUrl = trimmed.startsWith("http") ? trimmed : "https://" + trimmed;
                            } else {
                                // último recurso: tratar como hash
                                skinUrl = "https://textures.minecraft.net/texture/" + trimmed;
                            }
                        }
                    }
                }
        
                // 3) Aplicar URL al perfil (Paper moderno)
                if (skinUrl != null && !skinUrl.isEmpty()) {
                    if (!skinUrl.startsWith("http://") && !skinUrl.startsWith("https://")) {
                        skinUrl = "https://" + skinUrl;
                    }
        
                    try {
                        URL urlObj = new URL(skinUrl);
                        PlayerTextures textures = profile.getTextures();
                        textures.setSkin(urlObj);
                        profile.setTextures(textures);
                        meta.setOwnerProfile(profile);
                        skull.setItemMeta(meta);
        
                        if (plugin != null) {
                        }
                    } catch (Exception ex) {
                        if (plugin != null) plugin.getLogger().warning("Malformed skin URL: " + skinUrl);
                        ex.printStackTrace();
                    }
                } else {
                    if (plugin != null) plugin.getLogger().warning("Could not determine skin URL from value: " + trimmed);
                }
        
            } catch (Exception e) {
                if (plugin != null) plugin.getLogger().warning("Failed to create custom head: " + e.getMessage());
                e.printStackTrace();
            }
        
            return skull;
        }
        

        public boolean activatorMatches(PlayerInteractEvent e) {
            boolean right = e.getAction().toString().contains("RIGHT");
            boolean left = e.getAction().toString().contains("LEFT");
            boolean shift = e.getPlayer().isSneaking();
            String opt = activatorOption == null ? "ALL_CLICK" : activatorOption.toUpperCase(Locale.ROOT);
            return switch (opt) {
                case "RIGHT_CLICK" -> right && !shift;
                case "LEFT_CLICK" -> left && !shift;
                case "SHIFT_RIGHT_CLICK", "SHIFT_RIGHT/LEFT_CLICK" -> right && shift;
                case "SHIFT_LEFT_CLICK" -> left && shift;
                case "DROP_ACTIVATE" -> false; // This will be handled by drop event
                default -> true;
            };
        }
    }

    public static class DisplayExtras {
        public String title;
        public String subtitle;
        public String actionBar;
        public int fadeIn = 10;
        public int stay = 70;
        public int fadeOut = 20;
    }

    // ===== Requirements =====
    static class Requirement {
        final List<Cond> conditions = new ArrayList<>();
        final List<String> messages;
        Requirement(List<String> rawConds, List<String> messages) {
            if (rawConds != null) for (String rc : rawConds) { Cond c = Cond.parse(rc); if (c != null) conditions.add(c);} 
            this.messages = messages;
        }
        boolean meets(Player p, Main plugin) {
            for (Cond c : conditions) {
                if (!c.meets(p, plugin)) return false;
            }
            return true;
        }
    }

    static class MoneyRequirement {
        enum Kind { BALANCE_VAULT, BALANCE_COINS, BALANCE_COINSENGINE }
        final Kind kind; final double amount; final List<String> messages;
        MoneyRequirement(Kind k, double a, List<String> messages){ this.kind=k; this.amount=a; this.messages=messages; }
        static MoneyRequirement fromString(String s, List<String> messages) {
            if (s == null) return null; String[] parts = s.split(","); if (parts.length < 2) return null;
            String key = parts[0].trim().toUpperCase(java.util.Locale.ROOT); double amt;
            try { amt = Double.parseDouble(parts[1].trim()); } catch (Exception e) { return null; }
            Kind k = switch (key) { case "BALANCE_VAULT" -> Kind.BALANCE_VAULT; case "BALANCE_COINS" -> Kind.BALANCE_COINS; case "BALANCE_COINSENGINE" -> Kind.BALANCE_COINSENGINE; default -> null; };
            if (k == null) return null; return new MoneyRequirement(k, amt, messages);
        }
        boolean meets(Player p, Main plugin) {
            switch (kind) {
                case BALANCE_VAULT -> {
                    var eco = plugin.getEconomy();
                    if (eco == null) return false;
                    return eco.getBalance(p) >= amount;
                }
                case BALANCE_COINS -> {
                    var cm = plugin.getCurrencyManager();
                    if (cm == null) return false;
                    return cm.getBalance(p.getUniqueId()) >= amount;
                }
                case BALANCE_COINSENGINE -> {
                    try {
                        if (org.bukkit.Bukkit.getPluginManager().getPlugin("CoinsEngine") != null) {
                            Class<?> apiClass = Class.forName("su.nightexpress.coinsengine.api.CoinsEngineAPI");
                            java.lang.reflect.Method getMethod = apiClass.getMethod("getPlugin");
                            Object coinsPlugin = getMethod.invoke(null);
                            Class<?> cmClass = Class.forName("su.nightexpress.coinsengine.currency.CurrencyManager");
                            java.lang.reflect.Method getCMethod = coinsPlugin.getClass().getMethod("getCurrencyManager");
                            Object cm = getCMethod.invoke(coinsPlugin);
                            java.lang.reflect.Method getCurrencyMethod = cmClass.getMethod("getCurrency", String.class);
                            Object currency = getCurrencyMethod.invoke(cm, "main");
                            if (currency != null) {
                                java.lang.reflect.Method getBalanceMethod = apiClass.getMethod("getBalance", org.bukkit.entity.Player.class, currency.getClass());
                                double balance = (Double) getBalanceMethod.invoke(null, p, currency);
                                return balance >= amount;
                            }
                        }
                    } catch (Throwable ignored) {}
                    return false;
                }
            }
            return false;
        }
    }

    static class Cond {
        final String type; final String rawValue;
        Cond(String t, String v){ this.type=t; this.rawValue=v; }
        static Cond parse(String s){ if (s==null) return null; String[] p=s.split(","); String t=p[0].trim().toUpperCase(java.util.Locale.ROOT); String v=p.length>1?p[1].trim():""; return new Cond(t,v);}        
        boolean meets(Player p, Main plugin) {
            switch (type) {
                case "KILLS" -> { return plugin.getPlayerDataManager().getInt(p.getUniqueId(), "stats.kills") >= parseInt(rawValue, 1); }
                case "DEATHS" -> { return plugin.getPlayerDataManager().getInt(p.getUniqueId(), "stats.deaths") >= parseInt(rawValue, 1); }
                case "OFFHAND_ITEM" -> { return p.getInventory().getItemInOffHand() != null && p.getInventory().getItemInOffHand().getType() != Material.AIR; }
                case "HAS_POTION_EFFECT" -> { return !p.getActivePotionEffects().isEmpty(); }
                case "HAS_EFFECT_SPEED" -> { return p.hasPotionEffect(PotionEffectType.SPEED); }
                case "HAS_EFFECT_STRENGTH" -> { return p.hasPotionEffect(PotionEffectType.STRENGTH); }
                case "HAS_EFFECT_REGEN" -> { return p.hasPotionEffect(PotionEffectType.REGENERATION); }
                case "HAS_EFFECT_FIRE_RESISTANCE" -> { return p.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE); }
                case "HAS_EFFECT_JUMP_BOOST" -> { return p.hasPotionEffect(PotionEffectType.JUMP_BOOST); }
                case "IS_ON_FIRE" -> { return p.getFireTicks() > 0; }
                case "IS_FROZEN" -> { return p.getFreezeTicks() > 0; }
                case "IS_INVISIBLE" -> { return p.hasPotionEffect(PotionEffectType.INVISIBILITY); }
                case "WORLD_NAME" -> { return p.getWorld().getName().equalsIgnoreCase(rawValue); }
                case "BIOME" -> { return p.getLocation().getBlock().getBiome().name().equalsIgnoreCase(rawValue); }
                case "REGION" -> { return isInRegion(p, rawValue); }
                case "IS_UNDERWATER" -> { return p.getEyeLocation().getBlock().getType() == Material.WATER; }
                case "IS_IN_LAVA" -> { var t=p.getLocation().getBlock().getType(); return t==Material.LAVA; }
                case "IS_ON_GROUND" -> { return p.isOnGround(); }
                case "Y_LEVEL" -> { return p.getLocation().getY() >= parseDouble(rawValue, 0); }
                case "TIME_OF_DAY" -> { long t=p.getWorld().getTime(); return t >= parseLong(rawValue, 0); }
                case "IS_RAINING" -> { return p.getWorld().hasStorm(); }
                case "IS_NIGHT" -> { long t=p.getWorld().getTime(); return t >= 13000 && t <= 23000; }
                case "HEALTH" -> { return p.getHealth() >= parseDouble(rawValue, 1); }
                case "MAX_HEALTH" -> { return getAttr(p, Attribute.MAX_HEALTH) >= parseDouble(rawValue, 1); }
                case "ARMOR_POINTS" -> { return getAttr(p, Attribute.ARMOR) >= parseDouble(rawValue, 0); }
                case "ATTACK_DAMAGE" -> { return getAttr(p, Attribute.ATTACK_DAMAGE) >= parseDouble(rawValue, 0); }
                case "ATTACK_SPEED" -> { return getAttr(p, Attribute.ATTACK_SPEED) >= parseDouble(rawValue, 0); }
                case "MOVEMENT_SPEED" -> { return getAttr(p, Attribute.MOVEMENT_SPEED) >= parseDouble(rawValue, 0); }
                case "LUCK" -> { return getAttr(p, Attribute.LUCK) >= parseDouble(rawValue, 0); }
                case "KNOCKBACK_RESISTANCE" -> { return getAttr(p, Attribute.KNOCKBACK_RESISTANCE) >= parseDouble(rawValue, 0); }
                case "SATURATION" -> { return p.getSaturation() >= parseFloat(rawValue, 0); }
                case "FOOD_LEVEL" -> { return p.getFoodLevel() >= parseInt(rawValue, 0); }
                case "LEVEL" -> { return p.getLevel() >= parseInt(rawValue, 0); }
                case "EXPERIENCE" -> { return p.getTotalExperience() >= parseInt(rawValue, 0); }
            }
            return true;
        }
        private double getAttr(Player p, Attribute a){ var inst=p.getAttribute(a); return inst!=null?inst.getValue():0.0; }
        private int parseInt(String s, int d){ try { return Integer.parseInt(s); } catch(Exception e){ return d; } }
        private long parseLong(String s, long d){ try { return Long.parseLong(s); } catch(Exception e){ return d; } }
        private double parseDouble(String s, double d){ try { return Double.parseDouble(s); } catch(Exception e){ return d; } }
        private float parseFloat(String s, float d){ try { return Float.parseFloat(s); } catch(Exception e){ return d; } }
        private boolean isInRegion(Player p, String regionName){
            if (regionName==null || regionName.isEmpty()) return true;
            if (Bukkit.getPluginManager().getPlugin("WorldGuard") == null) return false;
            try {
                Class<?> wg = Class.forName("com.sk89q.worldguard.WorldGuard");
                Object inst = wg.getMethod("getInstance").invoke(null);
                Object platform = wg.getMethod("getPlatform").invoke(inst);
                Object rm = Class.forName("com.sk89q.worldguard.internal.platform.Platform").getMethod("getRegionContainer").invoke(platform);
                Object adapted = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter").getMethod("adapt", org.bukkit.World.class).invoke(null, p.getWorld());
                Object regions = Class.forName("com.sk89q.worldguard.protection.managers.RegionContainer").getMethod("get", Class.forName("com.sk89q.worldguard.protection.ApplicableRegionSet").getDeclaringClass()).invoke(rm, adapted);
            } catch (Throwable ignored) {}
            return false; // fallback if WG check failed
        }
    }

    private String formatCooldown(long millis) {
        // Load format from placeholders.yml
        java.io.File phFile = new java.io.File(plugin.getDataFolder(), "placeholders.yml");
        if (!phFile.exists()) {
            plugin.saveResource("placeholders.yml", false);
        }
        org.bukkit.configuration.file.YamlConfiguration phCfg = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(phFile);
        String format = phCfg.getString("cooldown.format", "%hours%h:%minutes%m:%seconds%s");
        
        long totalSeconds = millis / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        
        String result = format;
        result = result.replace("%hours%", String.valueOf(hours));
        result = result.replace("%minutes%", String.valueOf(minutes));
        result = result.replace("%seconds%", String.valueOf(seconds));
        
        // Clean up: remove leading zeros (0h:, 0m:) but keep structure
        if (hours == 0 && minutes == 0) {
            // Only seconds: show "Xs" or just "X" if format requires it
            result = result.replaceAll("0h:", "").replaceAll("0m:", "");
        } else if (hours == 0) {
            // Minutes and seconds: remove "0h:"
            result = result.replaceAll("0h:", "");
        }
        
        return result;
    }
}


