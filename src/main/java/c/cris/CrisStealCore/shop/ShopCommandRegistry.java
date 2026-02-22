package c.cris.CrisStealCore.shop;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.lang.reflect.Field;
import java.util.*;

public class ShopCommandRegistry implements CommandExecutor, TabCompleter {

    private static class Entry {
        String base;
        String sub;
        String file;
        String permission;
        List<String> aliases;
    }

    private final Main plugin;
    private FileConfiguration cfg;
    private final Map<String, List<Entry>> byBase = new HashMap<>();
    private List<String> disabledWorlds = new ArrayList<>();

    public ShopCommandRegistry(Main plugin) {
        this.plugin = plugin;
        loadConfig();
    }

    public void reload() {
        loadConfig();
        registerAll();
    }

    private void loadConfig() {
        File file = new File(plugin.getDataFolder(), "shop-configuration.yml");
        if (!file.exists()) {
            plugin.saveResource("shop-configuration.yml", false);
        }
        this.cfg = YamlConfiguration.loadConfiguration(file);
        this.byBase.clear();
        this.disabledWorlds = cfg.getStringList("disable-world");

        ConfigurationSection sec = cfg.getConfigurationSection("shop-commands");
        if (sec == null) sec = cfg.getConfigurationSection("open-shop-commands");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection s = sec.getConfigurationSection(key);
                if (s == null) continue;
                String command = s.getString("command", "").trim();
                if (command.isEmpty()) continue;
                if (command.startsWith("/")) command = command.substring(1);
                String[] parts = command.split("\\s+", 2);
                String base = parts[0];
                String sub = parts.length > 1 ? parts[1] : "";
                Entry e = new Entry();
                e.base = base.toLowerCase(Locale.ROOT);
                e.sub = sub;
                e.file = key + ".yml";
                e.permission = s.getString("permission", null);
                e.aliases = s.getStringList("aliases");
                byBase.computeIfAbsent(e.base, k -> new ArrayList<>()).add(e);
            }
        }
    }

    public void registerAll() {
        for (Map.Entry<String, List<Entry>> en : byBase.entrySet()) {
            String base = en.getKey();
            PluginCommand existing = plugin.getCommand(base);
            if (existing != null) {
                existing.setExecutor(this);
                existing.setTabCompleter(this);
                continue;
            }
            try {
                CommandMap map = getCommandMap();
                if (map == null) continue;
                Command dynamic = new Command(base) {
                    @Override
                    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
                        return onCommand(sender, this, commandLabel, args);
                    }
                };
                dynamic.setDescription("CrisCore dynamic shop command");
                Set<String> aliasSet = new HashSet<>();
                for (Entry e : en.getValue()) {
                    if (e.aliases != null) aliasSet.addAll(e.aliases);
                }
                if (!aliasSet.isEmpty()) dynamic.setAliases(new ArrayList<>(aliasSet));
                map.register(plugin.getDescription().getName(), dynamic);
            } catch (Throwable ignored) {}
        }
    }

    private CommandMap getCommandMap() {
        try {
            Field f = Bukkit.getServer().getClass().getDeclaredField("commandMap");
            f.setAccessible(true);
            return (CommandMap) f.get(Bukkit.getServer());
        } catch (Throwable ignored) {}
        return null;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        List<Entry> list = byBase.get(label.toLowerCase(Locale.ROOT));
        if (list == null || list.isEmpty()) return false;
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Only players.");
            return true;
        }
        if (disabledWorlds != null && disabledWorlds.contains(p.getWorld().getName())) {
            p.sendMessage(plugin.getLang().msg("shop.disabled-world"));
            return true;
        }
        String provided = String.join(" ", args).trim();
        for (Entry e : list) {
            if (Objects.equals(e.sub, provided)) {
                if (e.permission != null && !e.permission.isEmpty() && !p.hasPermission(e.permission)) {
                    p.sendMessage(ColorUtils.color("&cNo permission."));
                    return true;
                }
                plugin.getHeartShopGUI().open(p, e.file);
                return true;
            }
        }
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<Entry> list = byBase.get(alias.toLowerCase(Locale.ROOT));
        if (list == null) return Collections.emptyList();
        List<String> suggestions = new ArrayList<>();
        String provided = String.join(" ", args).trim().toLowerCase(Locale.ROOT);
        for (Entry e : list) {
            if (e.sub.toLowerCase(Locale.ROOT).startsWith(provided)) suggestions.add(e.sub);
        }
        return suggestions;
    }
}


