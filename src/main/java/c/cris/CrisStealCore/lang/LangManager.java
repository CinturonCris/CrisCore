package c.cris.CrisStealCore.lang;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class LangManager {
    private final Main plugin;
    private final Map<String, FileConfiguration> langs = new HashMap<>();
    private String active;
    private String prefix;

    public LangManager(Main plugin) {
        this.plugin = plugin;
        // ensure default EN file exists
        if (plugin.getResource("lang/EN-lang.yml") != null) {
            plugin.saveResource("lang/EN-lang.yml", false);
        }
        reload();
    }

    public void reload() {
        langs.clear();
        File langFolder = new File(plugin.getDataFolder(), "lang");
        if (!langFolder.exists()) langFolder.mkdirs();
        for (File f : langFolder.listFiles((d,n) -> n.endsWith("-lang.yml"))) {
            langs.put(f.getName(), YamlConfiguration.loadConfiguration(f));
        }
        this.active = plugin.getConfig().getString("settings.language", "EN-lang.yml");
        this.prefix = ColorUtils.color(plugin.getConfig().getString("settings.prefix", "&8[&cCrisSMPCore&8]&7 "));
    }

    private FileConfiguration getActive() {
        return langs.getOrDefault(active, langs.get("EN-lang.yml"));
    }

    public String msg(String path) {
        String base = getActive() != null ? getActive().getString(path, "") : "";
        // If base is empty after trimming, return empty string (will be checked before sending)
        if (ColorUtils.isEmpty(base)) {
            return "";
        }
        return ColorUtils.color(prefix + base);
    }
}


