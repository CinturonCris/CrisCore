package c.cris.CrisStealCore;

import java.io.File;

import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import c.cris.CrisStealCore.commands.*;
import c.cris.CrisStealCore.economy.CurrencyManager;
import c.cris.CrisStealCore.items.ItemsManager;
import c.cris.CrisStealCore.lang.LangManager;
import c.cris.CrisStealCore.lifesteal.LifeStealManager;
import c.cris.CrisStealCore.messages.DeathMessageManager;
import c.cris.CrisStealCore.messages.WelcomeMessageManager;
import c.cris.CrisStealCore.mobdrops.MobDropsManager;
import c.cris.CrisStealCore.chat.ChatManager;
import c.cris.CrisStealCore.placeholders.CrisPlaceholders;
import c.cris.CrisStealCore.resurrection.ResurrectionManager;
import c.cris.CrisStealCore.player.PlayerDataManager;
import c.cris.CrisStealCore.security.GUISecurityManager;
import c.cris.CrisStealCore.shop.HeartShopGUI;
import c.cris.CrisStealCore.shop.ShopCommandRegistry;
import c.cris.CrisStealCore.events.EventsManager;
import net.milkbowl.vault.economy.Economy;

public class Main extends JavaPlugin {

    private static Main instance;
    private PlayerDataManager playerDataManager;
    private LifeStealManager lifeStealManager;
    private ItemsManager itemsManager;
    private GUISecurityManager guiSecurityManager;
    private HeartShopGUI heartShopGUI;
    private ShopCommandRegistry shopCommandRegistry;
    private Economy economy;
    private CurrencyManager currencyManager;
    private CrisPlaceholders placeholderHook;
    private LangManager langManager;
    private DeathMessageManager deathMessageManager;
    private WelcomeMessageManager welcomeMessageManager;
    private ChatManager chatManager;
    private MobDropsManager mobDropsManager;
    private ResurrectionManager resurrectionManager;
    private EventsManager eventsManager;
    private FileConfiguration mainCfg;
    private java.io.File mainCfgFile;

    public static Main getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        long startTime = System.currentTimeMillis();
        instance = this;

        getLogger().info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        getLogger().info("CrisStealCore - Lifesteal CORE v" + getDescription().getVersion());
        getLogger().info("Author: " + getDescription().getAuthors().toString());
        getLogger().info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");

        // Initialize core systems
        getLogger().info("Initializing core systems...");
        saveDefaultConfigFiles();
        reloadMainConfig();
        // Optional Vault economy
        boolean useVault = getConfig().getBoolean("settings.economy.use-vault", true);
        if (useVault) {
            setupVault();
        }

        // Initialize managers
        getLogger().info("Loading player data manager...");
        this.playerDataManager = new PlayerDataManager(this);
        
        getLogger().info("Loading language manager...");
        this.langManager = new LangManager(this);
        
        getLogger().info("Loading custom items...");
        this.itemsManager = new ItemsManager(this);
        int itemsLoaded = this.itemsManager.getItemIds().size();
        getLogger().info("Loaded " + itemsLoaded + " custom items from items/ folder");
        
        getLogger().info("Loading lifesteal system...");
        this.lifeStealManager = new LifeStealManager(this);

        // Our currency manager (Coins)
        this.currencyManager = new CurrencyManager(this);
        
        getLogger().info("Loading GUI security manager...");
        this.guiSecurityManager = new GUISecurityManager(this);
        
        getLogger().info("Loading heart shop...");
        this.heartShopGUI = new HeartShopGUI(this);
        this.shopCommandRegistry = new ShopCommandRegistry(this);
        
        getLogger().info("Loading message systems...");
        this.deathMessageManager = new DeathMessageManager(this);
        this.welcomeMessageManager = new WelcomeMessageManager(this);
        
        getLogger().info("Loading chat system...");
        this.chatManager = new ChatManager(this);
        
        getLogger().info("Loading mob drops system...");
        this.mobDropsManager = new MobDropsManager(this);
        
        getLogger().info("Loading resurrection system...");
        this.resurrectionManager = new ResurrectionManager(this);
        
        getLogger().info("Loading events system...");
        this.eventsManager = new EventsManager(this);

        // Register events
        getLogger().info("Registering event listeners...");
        Bukkit.getPluginManager().registerEvents(lifeStealManager, this);
        Bukkit.getPluginManager().registerEvents(heartShopGUI, this);
        // ChatManager registers its own events

        // Register commands
        getLogger().info("Registering commands...");
        org.bukkit.command.PluginCommand cmdHearts = getCommand("hearts");
        if (cmdHearts != null) {
            cmdHearts.setExecutor(new HeartsCommand(this));
            cmdHearts.setTabCompleter(new HeartsTabCompleter(this));
        }
        org.bukkit.command.PluginCommand cmdHeart = getCommand("heart");
        if (cmdHeart != null) {
            cmdHeart.setExecutor(new HeartsCommand(this));
            cmdHeart.setTabCompleter(new HeartsTabCompleter(this));
        }
        // Dynamic shop commands
        this.shopCommandRegistry.registerAll();
        org.bukkit.command.PluginCommand cmdCore = getCommand("criscore");
        if (cmdCore != null) {
            cmdCore.setExecutor(new CoreCommand(this));
            cmdCore.setTabCompleter(new CoreTabCompleter(this));
        }
        org.bukkit.command.PluginCommand cmdCoreAdmin = getCommand("criscoreadmin");
        if (cmdCoreAdmin != null) {
            cmdCoreAdmin.setExecutor(new AdminCommand(this));
            cmdCoreAdmin.setTabCompleter(new AdminTabCompleter(this));
        }
        org.bukkit.command.PluginCommand cmdWithdraw = getCommand("withdrawheart");
        if (cmdWithdraw != null) {
            cmdWithdraw.setExecutor(new WithdrawRedeemCommands(this));
            cmdWithdraw.setTabCompleter(new WithdrawTabCompleter(this));
        }
        org.bukkit.command.PluginCommand cmdRedeem = getCommand("redeemheart");
        if (cmdRedeem != null) {
            cmdRedeem.setExecutor(new WithdrawRedeemCommands(this));
        }
        org.bukkit.command.PluginCommand cmdStats = getCommand("stats");
        if (cmdStats != null) {
            cmdStats.setExecutor(new StatsCommand(this));
        }
        org.bukkit.command.PluginCommand cmdCoins = getCommand("coins");
        if (cmdCoins != null) {
            cmdCoins.setExecutor(new CoinsCommand(this));
        }
        
        // Register chat commands
        if (chatManager != null) {
            org.bukkit.command.PluginCommand cmdMsg = getCommand("msg");
            if (cmdMsg != null) cmdMsg.setExecutor(chatManager);
            org.bukkit.command.PluginCommand cmdTell = getCommand("tell");
            if (cmdTell != null) cmdTell.setExecutor(chatManager);
            org.bukkit.command.PluginCommand cmdR = getCommand("r");
            if (cmdR != null) cmdR.setExecutor(new c.cris.CrisStealCore.chat.ChatManager.ReplyCommand(chatManager));
        }

        // Register PlaceholderAPI expansion if available
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                this.placeholderHook = new CrisPlaceholders(this);
                this.placeholderHook.register();
            } catch (Throwable ignored) {}
        }

        long loadTime = System.currentTimeMillis() - startTime;
        getLogger().info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        getLogger().info("CrisStealCore enabled successfully!");
        getLogger().info("Load time: " + loadTime + "ms");
        getLogger().info("Items loaded: " + itemsLoaded);
        getLogger().info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
    }

    @Override
    public void onDisable() {
        getLogger().info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        getLogger().info("CrisStealCore - Shutting down...");
        
        if (playerDataManager != null) {
            getLogger().info("Saving player data...");
            playerDataManager.flushAll();
        }
        
        if (guiSecurityManager != null) {
            getLogger().info("Shutting down GUI security...");
            guiSecurityManager.shutdown();
        }
        
        if (resurrectionManager != null) {
            getLogger().info("Shutting down resurrection system...");
            resurrectionManager.shutdown();
        }
        
        if (eventsManager != null) {
            getLogger().info("Shutting down events system...");
            eventsManager.shutdown();
        }
        
        getLogger().info("CrisStealCore disabled successfully!");
        getLogger().info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
    }

    private void saveDefaultConfigFiles() {
        saveResource("configuration.yml", false);
        saveResource("deaths-messages.yml", false);
        saveResource("chat.yml", false);
        saveResource("shop-configuration.yml", false);
        // Shop pages directory
        saveResource("shop/shop.yml", false);
        saveResource("shop/shop_page_2.yml", false);
        saveResource("shop/vanilla_farm.yml", false);
        saveResource("custom-drops.yml", false);
        saveResource("resurrection-logic.yml", false);
        
        File eventsFolder = new File(getDataFolder(), "events");
        if (!eventsFolder.exists()) {
            eventsFolder.mkdirs();
            getLogger().info("Created events folder: " + eventsFolder.getAbsolutePath());
        }
        
        String[] defaultEvents = {"blood-moon.yml", "peace-time.yml", "double-drops.yml", "darkness-night.yml", "chaos-mode.yml", "rainbow-blessing.yml", "void-storm.yml"};
        for (String eventFile : defaultEvents) {
            File targetFile = new File(eventsFolder, eventFile);
            if (!targetFile.exists()) {
                saveResource("events/" + eventFile, false);
                getLogger().info("Created default event: " + eventFile);
            }
        }
        
        // Create items folder and save all default items
        File itemsFolder = new File(getDataFolder(), "items");
        if (!itemsFolder.exists()) {
            itemsFolder.mkdirs();
            getLogger().info("Created items folder: " + itemsFolder.getAbsolutePath());
        }
        
        // Save all default items (.yml files)
        String[] defaultItems = {"heart_1.yml", "heart_2.yml", "heart_3.yml", "scroll_heal.yml", "scroll_strength.yml", "magic_scroll.yml", "item-resurrection.yml", "scroll_shadow.yml", "EFFECTS_REFERENCE.yml", "PASSIVE_ACTIONS_REFERENCE.yml", "example_passive_item.yml"};
        for (String itemFile : defaultItems) {
            if (getResource("items/" + itemFile) != null) {
                File targetFile = new File(itemsFolder, itemFile);
                if (!targetFile.exists()) {
                    saveResource("items/" + itemFile, false);
                    getLogger().info("Created default item: " + itemFile);
                }
            }
        }
        
        // Save all default guide files (.txt files)
        String[] defaultGuides = {"PASSIVE_ACTIONS_GUIDE.txt", "HOW_TO_CONFIGURE_ITEMS.txt", "EFFECTS_REFERENCE.txt"};
        for (String guideFile : defaultGuides) {
            if (getResource("items/" + guideFile) != null) {
                File targetFile = new File(itemsFolder, guideFile);
                if (!targetFile.exists()) {
                    saveResource("items/" + guideFile, false);
                    getLogger().info("Created default guide: " + guideFile);
                }
            }
        }
    }

    public void reloadMainConfig() {
        if (mainCfgFile == null) {
            mainCfgFile = new java.io.File(getDataFolder(), "configuration.yml");
        }
        if (!mainCfgFile.exists()) {
            saveResource("configuration.yml", false);
        }
        mainCfg = YamlConfiguration.loadConfiguration(mainCfgFile);
    }

    public FileConfiguration getMainConfig() {
        if (mainCfg == null) reloadMainConfig();
        return mainCfg;
    }

    private void setupVault() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            getLogger().warning("Vault not found. Economy features disabled.");
            return;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp != null) {
            economy = rsp.getProvider();
        }
    }

    public Economy getEconomy() { return economy; }
    public CurrencyManager getCurrencyManager() { return currencyManager; }
    public PlayerDataManager getPlayerDataManager() { return playerDataManager; }
    public LifeStealManager getLifeStealManager() { return lifeStealManager; }
    public ItemsManager getItemsManager() { return itemsManager; }
    public HeartShopGUI getHeartShopGUI() { return heartShopGUI; }
    public LangManager getLang() { return langManager; }
    public DeathMessageManager getDeathMessageManager() { return deathMessageManager; }
    public WelcomeMessageManager getWelcomeMessageManager() { return welcomeMessageManager; }
    public ChatManager getChatManager() { return chatManager; }
    public MobDropsManager getMobDropsManager() { return mobDropsManager; }
    public ResurrectionManager getResurrectionManager() { return resurrectionManager; }
    public EventsManager getEventsManager() { return eventsManager; }
    public CrisPlaceholders getPlaceholderHook() { return placeholderHook; }
    public ShopCommandRegistry getShopCommandRegistry() { return shopCommandRegistry; }
}


