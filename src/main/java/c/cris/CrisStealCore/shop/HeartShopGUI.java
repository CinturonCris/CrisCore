package c.cris.CrisStealCore.shop;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class HeartShopGUI implements Listener {

    private final Main plugin;
    private File shopFile;
    private FileConfiguration cfg;
    private String title;

    public HeartShopGUI(Main plugin) {
        this.plugin = plugin;
        this.shopFile = new File(plugin.getDataFolder(), "shop/shop.yml");
        if (!shopFile.getParentFile().exists()) shopFile.getParentFile().mkdirs();
        if (!shopFile.exists()) plugin.saveResource("shop/shop.yml", false);
        this.cfg = YamlConfiguration.loadConfiguration(shopFile);
        this.title = ColorUtils.color(cfg.getString("title", "&8Heart Shop"));
    }

    public void reload() { this.cfg = YamlConfiguration.loadConfiguration(shopFile); }
    
    private String formatPrice(double price) {
        try {
            java.io.File f = new java.io.File(plugin.getDataFolder(), "shop-configuration.yml");
            if (f.exists()) {
                org.bukkit.configuration.file.FileConfiguration config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(f);
                String format = config.getString("price-format", "%,.0f");
                return String.format(format, price);
            }
        } catch (Throwable ignored) {}
        
        boolean useVault = plugin.getConfig().getBoolean("settings.economy.use-vault", true);
        boolean useCoins = plugin.getConfig().getBoolean("settings.economy.use-coins", true);
        
        if (plugin.getEconomy() != null && useVault) {
            return String.valueOf(price);
        } else if (useCoins && plugin.getCurrencyManager() != null && plugin.getCurrencyManager().isEnabledForShop()) {
            return plugin.getCurrencyManager().formatAmount(price);
        }
        return String.valueOf(price);
    }

    public void open(Player player, String shopYamlName) {
        if (shopYamlName == null || shopYamlName.isEmpty()) {
            open(player);
            return;
        }
        if (!shopYamlName.endsWith(".yml")) shopYamlName = shopYamlName + ".yml";
        File file = new File(plugin.getDataFolder(), "shop/" + shopYamlName);
        if (!file.exists()) {
            player.sendMessage(ColorUtils.color("&cShop page not found: " + shopYamlName));
            return;
        }
        this.shopFile = file;
        this.cfg = YamlConfiguration.loadConfiguration(shopFile);
        this.title = ColorUtils.color(cfg.getString("title", "&8Heart Shop"));
        open(player);
    }

    public void open(Player player) {
        // Refresh title per current page config
        this.title = ColorUtils.color(cfg.getString("title", "&8Heart Shop"));
        // Get GUI size from config
        int size = cfg.getInt("gui.size", 27);
        // Ensure size is valid (multiple of 9, between 9-54)
        if (size < 9) size = 9;
        if (size > 54) size = 54;
        if (size % 9 != 0) size = 27; // fallback to 3 rows
        
        Inventory inv = Bukkit.createInventory(player, size, title);
        
        // Background decoration
        String materialName = cfg.getString("gui.background.material", "BLACK_STAINED_GLASS_PANE");
        String decorationRange = cfg.getString("gui.background.decoration-range", "all");
        
        Material backgroundMaterial = Material.matchMaterial(materialName);
        if (backgroundMaterial == null) backgroundMaterial = Material.BLACK_STAINED_GLASS_PANE;
        
        ItemStack pane = new ItemStack(backgroundMaterial);
        ItemMeta meta = pane.getItemMeta();
        meta.setDisplayName(" ");
        pane.setItemMeta(meta);
        
        // Apply decoration based on range setting
        switch (decorationRange.toLowerCase()) {
            case "all" -> {
                // Fill all slots
                for (int i = 0; i < inv.getSize(); i++) {
                    inv.setItem(i, pane);
                }
            }
            case "border" -> {
                // Fill only border slots
                int rows = size / 9;
                for (int i = 0; i < inv.getSize(); i++) {
                    int row = i / 9;
                    int col = i % 9;
                    // First row, last row, first column, last column
                    if (row == 0 || row == rows - 1 || col == 0 || col == 8) {
                        inv.setItem(i, pane);
                    }
                }
            }
            case "corners" -> {
                // Fill only corner slots
                int rows = size / 9;
                int[] corners = {0, 8, (rows - 1) * 9, (rows - 1) * 9 + 8};
                for (int corner : corners) {
                    if (corner < inv.getSize()) {
                        inv.setItem(corner, pane);
                    }
                }
            }
            case "none" -> {
                // No background decoration
            }
        }

        ConfigurationSection items = cfg.getConfigurationSection("items");
        if (items != null) {
            for (String key : items.getKeys(false)) {
                ConfigurationSection s = items.getConfigurationSection(key);
                if (s == null) continue;
                int slot = s.getInt("slot", 13);
                String itemId = s.getString("item-id", null);
                double price = s.getDouble("price", 0.0);
                String action = s.getString("action", null);
                int stackSize = Math.max(1, s.getInt("stack-size", 1));
                boolean glowFlag = s.getBoolean("glow", false);
                java.util.List<String> hiders = s.getStringList("Hiders");
                String itemSound = s.getString("sound", null);
                
                ItemStack display;
                
                if (action != null) {
                    // This is an action button, not a purchasable item
                    String material = s.getString("material", "STONE");
                    String name = s.getString("name", "Button");
                    List<String> lore = s.getStringList("lore");
                    
                    display = new ItemStack(org.bukkit.Material.matchMaterial(material) != null ? 
                                          org.bukkit.Material.matchMaterial(material) : org.bukkit.Material.STONE);
                    display.setAmount(Math.min(stackSize, 64));
                    ItemMeta im = display.getItemMeta();
                    im.setDisplayName(ColorUtils.color(name));
                    
                    List<String> coloredLore = new ArrayList<>();
                    for (String line : lore) {
                        coloredLore.add(ColorUtils.color(line));
                    }
                    im.setLore(coloredLore);
                    if (glowFlag) {
                        try { im.addEnchant(org.bukkit.enchantments.Enchantment.PROTECTION, 1, true); } catch (Throwable ignored) {}
                    }
                    for (String f : hiders) {
                        try { im.addItemFlags(org.bukkit.inventory.ItemFlag.valueOf(f)); } catch (Exception ignored) {}
                    }
                    if (itemSound != null) {
                        im.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(plugin, "shop_item_sound"), org.bukkit.persistence.PersistentDataType.STRING, itemSound);
                    }
                    display.setItemMeta(im);
                } else if (itemId != null || s.isSet("material")) {
                    // This is a purchasable item
                    if (itemId != null) {
                        display = plugin.getItemsManager().buildItem(itemId);
                        if (display == null) continue;
                    } else {
                        String material = s.getString("material", "STONE");
                        org.bukkit.Material mat = org.bukkit.Material.matchMaterial(material);
                        if (mat == null) mat = org.bukkit.Material.STONE;
                        display = new ItemStack(mat);
                    }
                    display.setAmount(Math.min(stackSize, 64));
                    ItemMeta im = display.getItemMeta();
                    
                    // Get custom lore or use global lore
                    List<String> lore = new ArrayList<>();
                    if (s.isSet("lore")) {
                        // Use custom lore for this item
                        for (String line : s.getStringList("lore")) {
                            lore.add(ColorUtils.color(line));
                        }
                    } else {
                        // Use item's original lore
                        if (im.getLore() != null) {
                            lore.addAll(im.getLore());
                        }
                    }
                    
                    // Add global lore
                    for (String line : cfg.getStringList("global-lore")) {
                        lore.add(ColorUtils.color(line.replace("${price}", formatPrice(price))));
                    }
                    
                    im.setLore(lore);
                    if (glowFlag) {
                        try { im.addEnchant(org.bukkit.enchantments.Enchantment.PROTECTION, 1, true); } catch (Throwable ignored) {}
                    }
                    for (String f : hiders) {
                        try { im.addItemFlags(org.bukkit.inventory.ItemFlag.valueOf(f)); } catch (Exception ignored) {}
                    }
                    // Mark vanilla material purchase
                    if (itemId == null) {
                        im.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(plugin, "shop_vanilla_material"), org.bukkit.persistence.PersistentDataType.STRING, s.getString("material", "STONE"));
                    }
                    if (itemSound != null) {
                        im.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(plugin, "shop_item_sound"), org.bukkit.persistence.PersistentDataType.STRING, itemSound);
                    }
                    display.setItemMeta(im);
                } else {
                    continue;
                }
                
                inv.setItem(slot, display);
            }
        }

        // Mark inventory via GUISecurityManager
        plugin.getServer().getPluginManager().callEvent(new org.bukkit.event.inventory.InventoryOpenEvent(player.getOpenInventory()));
        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        HumanEntity he = event.getWhoClicked();
        if (!(he instanceof Player player)) return;
        if (event.getView().getTitle() == null) return;
        if (!ColorUtils.color(event.getView().getTitle()).equalsIgnoreCase(title)) return;

        // Cancel clicks only in top inventory
        if (event.getRawSlot() < event.getView().getTopInventory().getSize()) {
            event.setCancelled(true);
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType() == Material.AIR) return;

            // Check if this is an action button
            String action = getActionForItem(clicked);
            if (action != null) {
                // Per-item sound for action buttons if present
                try {
                    String itemSound = clicked.getItemMeta() != null ? clicked.getItemMeta().getPersistentDataContainer()
                            .get(new org.bukkit.NamespacedKey(plugin, "shop_item_sound"), org.bukkit.persistence.PersistentDataType.STRING) : null;
                    if (itemSound != null) {
                        c.cris.CrisStealCore.effects.EffectsManager.playSound(player, itemSound);
                    }
                } catch (Throwable ignored) {}
                handleAction(player, action, clicked);
                return;
            }

            // Check if this is a purchasable item
            String itemId = clicked.getItemMeta() != null ? clicked.getItemMeta().getPersistentDataContainer()
                    .get(new org.bukkit.NamespacedKey(plugin, "cris_item_id"), org.bukkit.persistence.PersistentDataType.STRING) : null;
            String vanillaMat = clicked.getItemMeta() != null ? clicked.getItemMeta().getPersistentDataContainer()
                    .get(new org.bukkit.NamespacedKey(plugin, "shop_vanilla_material"), org.bukkit.persistence.PersistentDataType.STRING) : null;
            if (itemId == null && vanillaMat == null) return;

            // Find price
            double price = 0.0;
            int quantityBuy = 1;
            ConfigurationSection items = cfg.getConfigurationSection("items");
            if (items != null) {
                for (String key : items.getKeys(false)) {
                    ConfigurationSection s = items.getConfigurationSection(key);
                    if (s == null) continue;
                    boolean match = false;
                    if (itemId != null && itemId.equalsIgnoreCase(s.getString("item-id"))) match = true;
                    if (vanillaMat != null && vanillaMat.equalsIgnoreCase(s.getString("material"))) match = true;
                    if (match) {
                        price = s.getDouble("price", 0.0);
                        quantityBuy = Math.max(1, s.getInt("quantity-buy", 1));
                        break;
                    }
                }
            }

            if (plugin.getEconomy() != null && plugin.getConfig().getBoolean("settings.economy.use-vault", true)) {
                if (!plugin.getEconomy().withdrawPlayer(player, price).transactionSuccess()) {
                    player.sendMessage(plugin.getLang().msg("shop.not-enough"));
                    String s = cfg.getString("sounds.not-enough", null);
                    if (s == null) s = getGlobalShopSound("not-enough");
                    if (s != null) {
                        c.cris.CrisStealCore.effects.EffectsManager.playSound(player, s);
                    }
                    return;
                }
            } else if (plugin.getCurrencyManager().isEnabledForShop()) {
                if (!plugin.getCurrencyManager().withdraw(player.getUniqueId(), price)) {
                    player.sendMessage(plugin.getLang().msg("shop.not-enough"));
                    String s = cfg.getString("sounds.not-enough", null);
                    if (s == null) s = getGlobalShopSound("not-enough");
                    if (s != null) {
                        c.cris.CrisStealCore.effects.EffectsManager.playSound(player, s);
                    }
                    return;
                }
            } else {
                player.sendMessage(plugin.getLang().msg("shop.vault-error"));
                return;
            }

            // Give items
            if (itemId != null) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "criscoreadmin give " + itemId + " " + player.getName() + " " + quantityBuy);
            } else if (vanillaMat != null) {
                org.bukkit.Material mat = org.bukkit.Material.matchMaterial(vanillaMat);
                if (mat == null) mat = org.bukkit.Material.STONE;
                ItemStack give = new ItemStack(mat, quantityBuy);
                player.getInventory().addItem(give);
            }
            String paid = formatPrice(price);
            String itemName = itemId != null ? itemId : vanillaMat;
            player.sendMessage(plugin.getLang().msg("shop.purchased").replace("%item%", itemName).replace("%price%", paid));
            String itemSound = null;
            if (clicked.getItemMeta() != null) {
                itemSound = clicked.getItemMeta().getPersistentDataContainer()
                        .get(new org.bukkit.NamespacedKey(plugin, "shop_item_sound"), org.bukkit.persistence.PersistentDataType.STRING);
            }
            if (itemSound == null) {
                itemSound = cfg.getString("sounds.purchased", null);
            }
            if (itemSound == null) {
                itemSound = getGlobalShopSound("purchased");
            }
            if (itemSound != null) {
                c.cris.CrisStealCore.effects.EffectsManager.playSound(player, itemSound);
            }
        }
    }

    private String getActionForItem(ItemStack item) {
        if (item == null || item.getItemMeta() == null) return null;
        
        // Find the action for this item by comparing display name and material
        ConfigurationSection items = cfg.getConfigurationSection("items");
        if (items != null) {
            for (String key : items.getKeys(false)) {
                ConfigurationSection s = items.getConfigurationSection(key);
                if (s == null) continue;
                
                String action = s.getString("action", null);
                if (action == null) continue;
                
                String material = s.getString("material", "STONE");
                String name = s.getString("name", "Button");
                
                if (item.getType() == org.bukkit.Material.matchMaterial(material) && 
                    item.getItemMeta().getDisplayName() != null &&
                    item.getItemMeta().getDisplayName().equals(ColorUtils.color(name))) {
                    return action;
                }
            }
        }
        return null;
    }

    private void handleAction(Player player, String action, ItemStack clicked) {
        String upper = action.toUpperCase();
        if (upper.startsWith("PAGE")) {
            String[] parts = action.split(",", 2);
            if (parts.length == 2) {
                String target = parts[1].trim();
                if (!target.endsWith(".yml")) target = target + ".yml";
                File page = new File(plugin.getDataFolder(), "shop/" + target);
                if (!page.exists()) {
                    player.sendMessage(ColorUtils.color("&cShop page not found: " + target));
                    return;
                }
                this.cfg = YamlConfiguration.loadConfiguration(page);
                player.closeInventory();
                open(player);
                return;
            }
        }
        switch (upper) {
            case "CLOSE" -> {
                player.closeInventory();
            }
            case "COMMAND" -> {
                // Find the command for this action
                ConfigurationSection items = cfg.getConfigurationSection("items");
                if (items != null) {
                    for (String key : items.getKeys(false)) {
                        ConfigurationSection s = items.getConfigurationSection(key);
                        if (s == null) continue;
                        
                        String itemAction = s.getString("action", null);
                        if (!"COMMAND".equals(itemAction)) continue;
                        
                        String material = s.getString("material", "STONE");
                        String name = s.getString("name", "Button");
                        
                        if (clicked.getType() == org.bukkit.Material.matchMaterial(material) && 
                            clicked.getItemMeta().getDisplayName() != null &&
                            clicked.getItemMeta().getDisplayName().equals(ColorUtils.color(name))) {
                            
                            String command = s.getString("command", "");
                            if (!command.isEmpty()) {
                                String parsed = command.replace("%player_name%", player.getName());
                                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
                            }
                            break;
                        }
                    }
                }
            }
            default -> {
                player.sendMessage(ColorUtils.color("&cUnknown action: " + action));
            }
        }
    }

    private String getGlobalShopSound(String key) {
        try {
            java.io.File f = new java.io.File(plugin.getDataFolder(), "shop-configuration.yml");
            if (!f.exists()) return null;
            org.bukkit.configuration.file.FileConfiguration c = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(f);
            return c.getString(key, null);
        } catch (Throwable ignored) { return null; }
    }
}


