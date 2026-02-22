package c.cris.CrisStealCore.economy;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import c.cris.CrisStealCore.Main;

import java.io.File;
import java.io.IOException;
import java.sql.*;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.UUID;

public class CurrencyManager {

    private final Main plugin;
    private Connection connection;
    private FileConfiguration coinsCfg;

    public CurrencyManager(Main plugin) {
        this.plugin = plugin;
        loadCoinsConfig();
        initDb();
    }

    private void loadCoinsConfig() {
        File file = new File(plugin.getDataFolder(), "coins.yml");
        if (!file.exists()) plugin.saveResource("coins.yml", false);
        coinsCfg = YamlConfiguration.loadConfiguration(file);
    }

    public void reload() { loadCoinsConfig(); }

    private void initDb() {
        try {
            File dbFile = new File(plugin.getDataFolder(), "currency.db");
            String jdbc = "jdbc:sqlite:" + dbFile.getAbsolutePath();
            connection = DriverManager.getConnection(jdbc);
            try (Statement st = connection.createStatement()) {
                st.executeUpdate("CREATE TABLE IF NOT EXISTS coins (uuid TEXT PRIMARY KEY, balance REAL NOT NULL DEFAULT 0)");
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to initialize currency database: " + e.getMessage());
        }
    }

    public double getBalance(UUID uuid) {
        // Prefer YAML player data storage
        try {
            org.bukkit.configuration.file.FileConfiguration p = plugin.getPlayerDataManager().getConfig(uuid);
            return p.getDouble("coins.balance", 0.0);
        } catch (Throwable ignored) {}
        // Fallback to DB
        try (PreparedStatement ps = connection.prepareStatement("SELECT balance FROM coins WHERE uuid=?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getDouble(1);
            }
        } catch (SQLException ignored) {}
        return 0.0;
    }

    public void setBalance(UUID uuid, double amount) {
        double val = Math.max(0.0, amount);
        // Write to YAML
        try {
            org.bukkit.configuration.file.FileConfiguration p = plugin.getPlayerDataManager().getConfig(uuid);
            p.set("coins.balance", val);
            plugin.getPlayerDataManager().saveConfig(uuid, p);
        } catch (Throwable ignored) {}
        // Mirror to DB (optional)
        try (PreparedStatement ps = connection.prepareStatement("INSERT INTO coins(uuid,balance) VALUES(?,?) ON CONFLICT(uuid) DO UPDATE SET balance=excluded.balance")) {
            ps.setString(1, uuid.toString());
            ps.setDouble(2, val);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    public void add(UUID uuid, double amount) {
        setBalance(uuid, getBalance(uuid) + amount);
    }

    public void take(UUID uuid, double amount) {
        setBalance(uuid, Math.max(0.0, getBalance(uuid) - amount));
    }

    public boolean withdraw(UUID uuid, double amount) {
        double bal = getBalance(uuid);
        if (bal + 1e-9 < amount) return false;
        setBalance(uuid, bal - amount);
        return true;
    }

    public boolean isEnabledForShop() {
        return plugin.getConfig().getBoolean("settings.economy.use-coins", true);
    }

    public String formatAmount(double amount) {
        // Read formatting options
        boolean useShort = coinsCfg.getBoolean("format.short-scale.enabled", true);
        int decimals = coinsCfg.getInt("format.decimals", 2);
        boolean commas = coinsCfg.getBoolean("format.use-thousands-separator", true);
        String k = coinsCfg.getString("format.short-scale.k", "K");
        String m = coinsCfg.getString("format.short-scale.m", "M");
        String b = coinsCfg.getString("format.short-scale.b", "B");

        double val = amount;
        String suffix = "";
        if (useShort) {
            if (Math.abs(val) >= 1_000_000_000) { val /= 1_000_000_000d; suffix = b; }
            else if (Math.abs(val) >= 1_000_000) { val /= 1_000_000d; suffix = m; }
            else if (Math.abs(val) >= 1_000) { val /= 1_000d; suffix = k; }
        }

        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.US);
        if (!commas) sym.setGroupingSeparator('\0');
        StringBuilder pattern = new StringBuilder("#");
        if (commas) pattern.append(",###");
        if (decimals > 0) {
            pattern.append(".");
            pattern.append("0".repeat(Math.max(0, decimals)));
        }
        DecimalFormat df = new DecimalFormat(pattern.toString(), sym);
        return df.format(val) + suffix;
    }
}


