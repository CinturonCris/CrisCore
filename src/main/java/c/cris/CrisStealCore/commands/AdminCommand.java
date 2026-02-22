package c.cris.CrisStealCore.commands;

import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;

import java.io.File;
import java.util.Set;
import java.util.UUID;

public class AdminCommand implements CommandExecutor {
    private final Main plugin;
    public AdminCommand(Main plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("criscore.admin")) {
            String msg = plugin.getLang().msg("general.no-permission");
            if (!ColorUtils.isEmpty(msg)) sender.sendMessage(msg);
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            sender.sendMessage(ColorUtils.color("&c&lCrisStealCore Admin &7- &fCommand List"));
            sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            sender.sendMessage(ColorUtils.color("&c&lHeart Management:"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin set healt <player> <amount> &7- Set exact hearts"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin add healt <player> <amount> &7- Add hearts"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin remove healt <player> <amount> &7- Remove hearts"));
            sender.sendMessage(ColorUtils.color("&c&lItem Management:"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin give <item> <player> <amount> &7- Give custom item"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin take <item> <player> <amount> &7- Take custom item"));
            sender.sendMessage(ColorUtils.color("&c&lPlayer Management:"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin stats <player> &7- View player statistics"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin kill <player> &7- Kill player instantly"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin reset <player> &7- Reset player data"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin normalize stats <player> &7- Normalize all stats to default"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin revive <player> &7- Unban player"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin unban <player> &7- Unban player"));
            sender.sendMessage(ColorUtils.color("&c&lUtility Commands:"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin transfer <player> <amount> &7- Transfer hearts"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin broadcast <message> &7- Send global message"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin reload <all|items|lang|shop|deaths|drops|chat|placeholders|config> &7- Reload resources"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin save &7- Save all data"));
            sender.sendMessage(ColorUtils.color("&c&lEvent Management:"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin event start <event-name> &7- Start an event"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin event stop <event-name> &7- Stop an event"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin event pause <event-name> &7- Pause an event"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin event resume <event-name> &7- Resume an event"));
            sender.sendMessage(ColorUtils.color("&7  &c/criscoreadmin event list &7- List all events"));
            sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "currency" -> handleCurrency(sender, args);
            case "set" -> handleSet(sender, args);
            case "add" -> handleAdd(sender, args);
            case "remove" -> handleRemove(sender, args);
            case "give" -> handleGive(sender, args);
            case "take" -> handleTake(sender, args);
            case "reload" -> handleReload(sender, args);
            case "revive" -> handleRevive(sender, args);
            case "unban" -> handleUnban(sender, args);
            case "ban" -> handleBan(sender, args);
            case "broadcast" -> handleBroadcast(sender, args);
            case "stats" -> handleStats(sender, args);
            case "transfer" -> handleTransfer(sender, args);
            case "save" -> { 
                plugin.getPlayerDataManager().flushAll(); 
                String savedMsg = plugin.getLang().msg("general.saved");
                if (!ColorUtils.isEmpty(savedMsg)) sender.sendMessage(savedMsg);
            }
            case "kill" -> handleKill(sender, args);
            case "reset" -> handleReset(sender, args);
            case "normalize" -> handleNormalize(sender, args);
            case "bancheck" -> handleBanCheck(sender, args);
            case "backup", "export", "heartsbar", "drop", "reviveall" -> sender.sendMessage(ColorUtils.color("&eSubcommand '" + args[0] + "' is not implemented yet."));
            case "list" -> handleList(sender, args);
            case "debug" -> handleDebug(sender, args);
            case "event" -> handleEvent(sender, args);
            default -> sender.sendMessage(ColorUtils.color("&cUnknown subcommand."));
        }
        return true;
    }

    private void handleReload(CommandSender sender, String[] args) {
        if (args.length == 1) {
            // Default reload: config + lang + items
            plugin.reloadMainConfig();
            plugin.reloadConfig();
            plugin.getLang().reload();
            plugin.getItemsManager().reload();
            if (plugin.getHeartShopGUI() != null) plugin.getHeartShopGUI().reload();
            if (plugin.getShopCommandRegistry() != null) plugin.getShopCommandRegistry().reload();
            if (plugin.getDeathMessageManager() != null) plugin.getDeathMessageManager().loadConfig();
            if (plugin.getMobDropsManager() != null) plugin.getMobDropsManager().reload();
            if (plugin.getChatManager() != null) plugin.getChatManager().reload();
            if (plugin.getPlaceholderHook() != null) plugin.getPlaceholderHook().reload();
            if (plugin.getCurrencyManager() != null) plugin.getCurrencyManager().reload();
            if (plugin.getResurrectionManager() != null) plugin.getResurrectionManager().reload();
            if (plugin.getEventsManager() != null) plugin.getEventsManager().reload();
            sender.sendMessage(ColorUtils.color("&aReloaded: &fconfiguration, language, items, shop, death-messages, custom-drops, chat, placeholders, coins, resurrection, events"));
            return;
        }

        String target = args[1].toLowerCase();
        switch (target) {
            case "all" -> {
                long t0 = System.currentTimeMillis();
                plugin.reloadMainConfig(); // configuration.yml
                plugin.reloadConfig(); // config.yml
                plugin.getLang().reload(); // lang files
                plugin.getItemsManager().reload(); // items folder
                if (plugin.getHeartShopGUI() != null) plugin.getHeartShopGUI().reload(); // shop.yml
                if (plugin.getShopCommandRegistry() != null) plugin.getShopCommandRegistry().reload(); // shop-configuration.yml
                if (plugin.getDeathMessageManager() != null) plugin.getDeathMessageManager().loadConfig(); // deaths-messages.yml
                if (plugin.getMobDropsManager() != null) plugin.getMobDropsManager().reload(); // custom-drops.yml
                if (plugin.getChatManager() != null) plugin.getChatManager().reload(); // chat.yml
                if (plugin.getPlaceholderHook() != null) plugin.getPlaceholderHook().reload(); // placeholders.yml
                if (plugin.getCurrencyManager() != null) plugin.getCurrencyManager().reload(); // coins.yml
                if (plugin.getResurrectionManager() != null) plugin.getResurrectionManager().reload(); // resurrection-logic.yml
                if (plugin.getEventsManager() != null) plugin.getEventsManager().reload(); // events/
                long dt = System.currentTimeMillis() - t0;
                sender.sendMessage(ColorUtils.color("&aReloaded ALL in &f" + dt + "ms&7: configuration, config, lang, items, shop, deaths, custom-drops, chat, placeholders, coins, resurrection, events"));
            }
            case "items" -> {
                plugin.getItemsManager().reload();
                sender.sendMessage(ColorUtils.color("&aReloaded: &fitems"));
            }
            case "lang" -> {
                plugin.reloadMainConfig(); // language/prefix live in configuration.yml
                plugin.reloadConfig(); // Also reload config.yml
                plugin.getLang().reload();
                sender.sendMessage(ColorUtils.color("&aReloaded: &flanguage &7(and configuration for language/prefix)"));
            }
            case "shop" -> {
                if (plugin.getHeartShopGUI() != null) plugin.getHeartShopGUI().reload();
                if (plugin.getShopCommandRegistry() != null) plugin.getShopCommandRegistry().reload();
                sender.sendMessage(ColorUtils.color("&aReloaded: &fshop &7(shop pages + shop-configuration.yml)"));
            }
            case "deaths" -> {
                if (plugin.getDeathMessageManager() != null) plugin.getDeathMessageManager().loadConfig();
                sender.sendMessage(ColorUtils.color("&aReloaded: &fdeaths-messages"));
            }
            case "drops", "custom-drops" -> {
                if (plugin.getMobDropsManager() != null) {
                    plugin.getMobDropsManager().reload();
                    sender.sendMessage(ColorUtils.color("&aReloaded: &fcustom-drops"));
                } else {
                    sender.sendMessage(ColorUtils.color("&cCustom drops manager not available."));
                }
            }
            case "chat" -> {
                if (plugin.getChatManager() != null) {
                    plugin.getChatManager().reload();
                    sender.sendMessage(ColorUtils.color("&aReloaded: &fchat"));
                } else {
                    sender.sendMessage(ColorUtils.color("&cChat manager not available."));
                }
            }
            case "placeholders", "papi" -> {
                if (plugin.getPlaceholderHook() != null) {
                    plugin.getPlaceholderHook().reload();
                    sender.sendMessage(ColorUtils.color("&aReloaded: &fplaceholders"));
                } else {
                    sender.sendMessage(ColorUtils.color("&cPlaceholderAPI expansion not available."));
                }
            }
            case "config", "configuration" -> {
                plugin.reloadMainConfig();
                plugin.reloadConfig();
                sender.sendMessage(ColorUtils.color("&aReloaded: &fconfiguration.yml &7and &fconfig.yml"));
            }
            case "coins", "currency" -> {
                if (plugin.getCurrencyManager() != null) {
                    plugin.getCurrencyManager().reload();
                    sender.sendMessage(ColorUtils.color("&aReloaded: &fcoins"));
                } else {
                    sender.sendMessage(ColorUtils.color("&cCurrency manager not available."));
                }
            }
            case "resurrection", "revive" -> {
                if (plugin.getResurrectionManager() != null) {
                    plugin.getResurrectionManager().reload();
                    sender.sendMessage(ColorUtils.color("&aReloaded: &fresurrection"));
                } else {
                    sender.sendMessage(ColorUtils.color("&cResurrection manager not available."));
                }
            }
            default -> {
                sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin reload &7<&fall|items|lang|shop|deaths|drops|chat|placeholders|config|coins|resurrection&7>"));
            }
        }
    }

    private void handleSet(CommandSender sender, String[] args) {
        if (args.length < 4) { sender.sendMessage("/criscoreadmin set healt <player> <amount>"); return; }
        if (!args[1].equalsIgnoreCase("healt")) { sender.sendMessage("/criscoreadmin set healt <player> <amount>"); return; }
        OfflinePlayer t = Bukkit.getOfflinePlayer(args[2]);
        int amount = Integer.parseInt(args[3]);
        plugin.getPlayerDataManager().setHearts(t.getUniqueId(), amount);
        Player online = t.getPlayer();
        if (online != null) plugin.getLifeStealManager().applyMaxHealth(online, amount);
        String msg = plugin.getLang().msg("admin.set").replace("%player%", String.valueOf(t.getName())).replace("%amount%", String.valueOf(amount));
        if (!ColorUtils.isEmpty(msg)) sender.sendMessage(msg);
    }

    private void handleAdd(CommandSender sender, String[] args) {
        if (args.length < 4) { sender.sendMessage("/criscoreadmin add healt <player> <amount>"); return; }
        if (!args[1].equalsIgnoreCase("healt")) { sender.sendMessage("/criscoreadmin add healt <player> <amount>"); return; }
        OfflinePlayer t = Bukkit.getOfflinePlayer(args[2]);
        int amount = Integer.parseInt(args[3]);
        // Add extra hearts (permanent until stolen or manually removed)
        plugin.getPlayerDataManager().addExtraHearts(t.getUniqueId(), amount);
        int total = plugin.getPlayerDataManager().getHearts(t.getUniqueId());
        Player online = t.getPlayer();
        if (online != null) plugin.getLifeStealManager().applyMaxHealth(online, total);
        String addMsg = plugin.getLang().msg("admin.add").replace("%player%", String.valueOf(t.getName())).replace("%amount%", String.valueOf(amount)) + " &7(Extra hearts)";
        if (!ColorUtils.isEmpty(addMsg)) sender.sendMessage(addMsg);
    }

    private void handleRemove(CommandSender sender, String[] args) {
        if (args.length < 4) { sender.sendMessage("/criscoreadmin remove healt <player> <amount>"); return; }
        if (!args[1].equalsIgnoreCase("healt")) { sender.sendMessage("/criscoreadmin remove healt <player> <amount>"); return; }
        OfflinePlayer t = Bukkit.getOfflinePlayer(args[2]);
        int amount = Integer.parseInt(args[3]);
        
        // Remove from extra hearts first, then base hearts
        int extraHearts = plugin.getPlayerDataManager().getExtraHearts(t.getUniqueId());
        int baseHearts = plugin.getPlayerDataManager().getBaseHearts(t.getUniqueId());
        
        int remainingToRemove = amount;
        
        // Remove from extra hearts first
        if (remainingToRemove > 0 && extraHearts > 0) {
            int removeFromExtra = Math.min(remainingToRemove, extraHearts);
            plugin.getPlayerDataManager().setExtraHearts(t.getUniqueId(), extraHearts - removeFromExtra);
            remainingToRemove -= removeFromExtra;
        }
        
        // Remove from base hearts if needed
        if (remainingToRemove > 0) {
            int newBase = Math.max(0, baseHearts - remainingToRemove);
            plugin.getPlayerDataManager().setBaseHearts(t.getUniqueId(), newBase);
        }
        
        int total = plugin.getPlayerDataManager().getHearts(t.getUniqueId());
        Player online = t.getPlayer();
        if (online != null) plugin.getLifeStealManager().applyMaxHealth(online, total);
        String removeMsg = plugin.getLang().msg("admin.remove").replace("%player%", String.valueOf(t.getName())).replace("%amount%", String.valueOf(amount));
        if (!ColorUtils.isEmpty(removeMsg)) sender.sendMessage(removeMsg);
    }

    private void handleGive(CommandSender sender, String[] args) {
        if (args.length < 4) { sender.sendMessage("/criscoreadmin give <item> <player> <amount>"); return; }
        String item = args[1];
        Player t = Bukkit.getPlayer(args[2]);
        int amount = Integer.parseInt(args[3]);
        if (t == null) { sender.sendMessage("Player offline"); return; }
        
        // Check if item exists
        if (!plugin.getItemsManager().itemExists(item)) {
            sender.sendMessage(ColorUtils.color("&cItem '&f" + item + "&c' does not exist!"));
            sender.sendMessage(ColorUtils.color("&7Available items: &f" + String.join(", ", plugin.getItemsManager().getItemIds())));
            return;
        }
        
        plugin.getItemsManager().give(t, item, amount);
        String giveMsg = plugin.getLang().msg("admin.give").replace("%amount%", String.valueOf(amount)).replace("%item%", item).replace("%player%", t.getName());
        if (!ColorUtils.isEmpty(giveMsg)) sender.sendMessage(giveMsg);
    }

    private void handleTake(CommandSender sender, String[] args) {
        if (args.length < 4) { sender.sendMessage("/criscoreadmin take <item> <player> <amount>"); return; }
        String item = args[1];
        Player t = Bukkit.getPlayer(args[2]);
        int amount = Integer.parseInt(args[3]);
        if (t == null) { sender.sendMessage("Player offline"); return; }
        
        // Check if item exists
        if (!plugin.getItemsManager().itemExists(item)) {
            sender.sendMessage(ColorUtils.color("&cItem '&f" + item + "&c' does not exist!"));
            sender.sendMessage(ColorUtils.color("&7Available items: &f" + String.join(", ", plugin.getItemsManager().getItemIds())));
            return;
        }
        
        // Remove items from player's inventory
        int removed = 0;
        for (int i = 0; i < t.getInventory().getSize() && removed < amount; i++) {
            ItemStack stack = t.getInventory().getItem(i);
            if (stack != null && stack.hasItemMeta()) {
                String itemId = stack.getItemMeta().getPersistentDataContainer().get(
                    new NamespacedKey(plugin, "cris_item_id"), 
                    org.bukkit.persistence.PersistentDataType.STRING
                );
                if (item.equals(itemId)) {
                    int stackAmount = stack.getAmount();
                    int toRemove = Math.min(amount - removed, stackAmount);
                    if (toRemove >= stackAmount) {
                        t.getInventory().setItem(i, null);
                    } else {
                        stack.setAmount(stackAmount - toRemove);
                    }
                    removed += toRemove;
                }
            }
        }
        
        if (removed > 0) {
            sender.sendMessage(ColorUtils.color("&aRemoved &f" + removed + " &aof &f" + item + " &afrom &f" + t.getName()));
        } else {
            sender.sendMessage(ColorUtils.color("&cPlayer &f" + t.getName() + " &cdoesn't have any &f" + item));
        }
    }

    private void handleRevive(CommandSender sender, String[] args) {
        if (args.length < 2) { sender.sendMessage("/criscoreadmin revive <player>"); return; }
        String name = args[1];
        OfflinePlayer player = Bukkit.getOfflinePlayer(name);
        
        // Unban from both systems
        Bukkit.getBanList(BanList.Type.NAME).pardon(name);
        plugin.getPlayerDataManager().unban(player.getUniqueId());
        
        String unbannedMsg = plugin.getLang().msg("admin.unbanned").replace("%player%", name);
        if (!ColorUtils.isEmpty(unbannedMsg)) sender.sendMessage(unbannedMsg);
    }

    private void handleUnban(CommandSender sender, String[] args) {
        handleRevive(sender, args);
    }

    private void handleBan(CommandSender sender, String[] args) {
        if (args.length < 2) { 
            sender.sendMessage("/criscoreadmin ban <player> [duration]");
            sender.sendMessage("Duration format: 1d, 2h, 30m, 60s, or 'permanent'");
            return; 
        }
        
        String name = args[1];
        OfflinePlayer player = Bukkit.getOfflinePlayer(name);
        long durationMillis = -1L; // permanent by default
        
        if (args.length > 2) {
            String durationStr = args[2].toLowerCase();
            if (!durationStr.equals("permanent")) {
                try {
                    durationMillis = parseDuration(durationStr);
                    if (durationMillis <= 0) {
                        sender.sendMessage(ColorUtils.color("&cInvalid duration format. Use: 1d, 2h, 30m, 60s, or 'permanent'"));
                        return;
                    }
                } catch (Exception e) {
                    sender.sendMessage(ColorUtils.color("&cInvalid duration format. Use: 1d, 2h, 30m, 60s, or 'permanent'"));
                    return;
                }
            }
        }
        
        // Ban using custom system
        plugin.getPlayerDataManager().ban(player.getUniqueId(), durationMillis);
        
        String timeStr = durationMillis == -1L ? "permanent" : formatDuration(durationMillis);
        sender.sendMessage(ColorUtils.color("&aBanned &f" + name + " &afor &f" + timeStr));
        
        // Kick if online
        Player onlinePlayer = player.getPlayer();
        if (onlinePlayer != null) {
            String timeLeft = plugin.getPlayerDataManager().getBanTimeLeftFormatted(player.getUniqueId());
            String kickMsg = ColorUtils.color(String.join("\n", plugin.getMainConfig().getStringList("settings.lives.ban.kickMessage").stream().map(s->s.replace("{TIME}", timeLeft)).toList()));
            onlinePlayer.kickPlayer(kickMsg);
        }
    }

    private long parseDuration(String duration) {
        if (duration.endsWith("d")) {
            return Long.parseLong(duration.substring(0, duration.length() - 1)) * 24 * 60 * 60 * 1000L;
        } else if (duration.endsWith("h")) {
            return Long.parseLong(duration.substring(0, duration.length() - 1)) * 60 * 60 * 1000L;
        } else if (duration.endsWith("m")) {
            return Long.parseLong(duration.substring(0, duration.length() - 1)) * 60 * 1000L;
        } else if (duration.endsWith("s")) {
            return Long.parseLong(duration.substring(0, duration.length() - 1)) * 1000L;
        } else {
            // Assume minutes if no suffix
            return Long.parseLong(duration) * 60 * 1000L;
        }
    }

    private String formatDuration(long millis) {
        long seconds = millis / 1000L;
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

    private void handleBanCheck(CommandSender sender, String[] args) {
        sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        sender.sendMessage(ColorUtils.color("&c&lBanned Players"));
        sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        
        // Check custom bans
        int customBans = 0;
        for (OfflinePlayer player : Bukkit.getOfflinePlayers()) {
            if (plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
                String name = player.getName() != null ? player.getName() : player.getUniqueId().toString();
                String timeLeft = plugin.getPlayerDataManager().getBanTimeLeftFormatted(player.getUniqueId());
                sender.sendMessage(ColorUtils.color("&c• &f" + name + " &7- &f" + timeLeft));
                customBans++;
            }
        }
        
        if (customBans == 0) {
            sender.sendMessage(ColorUtils.color("&aNo players are currently banned."));
        } else {
            sender.sendMessage(ColorUtils.color("&7Total banned: &c" + customBans));
        }
        
        sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }

    private void handleBroadcast(CommandSender sender, String[] args) {
        if (args.length < 2) { sender.sendMessage("/criscoreadmin broadcast <message>"); return; }
        String msg = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
        Bukkit.broadcastMessage(ColorUtils.color(msg));
    }

    private void handleTransfer(CommandSender sender, String[] args) {
        if (args.length < 3) { 
            String usageMsg = plugin.getLang().msg("usage.transfer");
            if (!ColorUtils.isEmpty(usageMsg)) sender.sendMessage(usageMsg);
            return; 
        }
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) { 
            String offlineMsg = plugin.getLang().msg("general.player-offline");
            if (!ColorUtils.isEmpty(offlineMsg)) sender.sendMessage(offlineMsg);
            return; 
        }
        int amount = Integer.parseInt(args[2]);
        if (!(sender instanceof Player p)) { 
            String playersOnlyMsg = plugin.getLang().msg("general.players-only");
            if (!ColorUtils.isEmpty(playersOnlyMsg)) sender.sendMessage(playersOnlyMsg);
            return; 
        }
        int senderHearts = plugin.getPlayerDataManager().getHearts(p.getUniqueId());
        if (amount <= 0 || senderHearts - amount < plugin.getMainConfig().getInt("lifesteal.min-hearts", 2)) {
            String notEnoughMsg = plugin.getLang().msg("transfer.not-enough-hearts");
            if (!ColorUtils.isEmpty(notEnoughMsg)) sender.sendMessage(notEnoughMsg);
            return;
        }
        plugin.getPlayerDataManager().setHearts(p.getUniqueId(), senderHearts - amount);
        plugin.getLifeStealManager().applyMaxHealth(p, senderHearts - amount);
        int to = plugin.getPlayerDataManager().getHearts(target.getUniqueId()) + amount;
        plugin.getPlayerDataManager().setHearts(target.getUniqueId(), to);
        plugin.getLifeStealManager().applyMaxHealth(target, to);
        String transferSentMsg = plugin.getLang().msg("admin.transfer-sent").replace("%amount%", String.valueOf(amount)).replace("%player%", target.getName());
        if (!ColorUtils.isEmpty(transferSentMsg)) sender.sendMessage(transferSentMsg);
        String transferReceivedMsg = plugin.getLang().msg("admin.transfer-received").replace("%amount%", String.valueOf(amount)).replace("%player%", (sender instanceof Player sp ? sp.getName() : "Console"));
        if (!ColorUtils.isEmpty(transferReceivedMsg)) target.sendMessage(transferReceivedMsg);
    }

    private void handleStats(CommandSender sender, String[] args) {
        if (args.length < 2) { sender.sendMessage("/criscoreadmin stats <player>"); return; }
        OfflinePlayer t = Bukkit.getOfflinePlayer(args[1]);
        int hearts = plugin.getPlayerDataManager().getHearts(t.getUniqueId());
        String headerMsg = plugin.getLang().msg("stats.header");
        if (!ColorUtils.isEmpty(headerMsg)) sender.sendMessage(headerMsg);
        String heartsMsg = plugin.getLang().msg("stats.hearts").replace("%amount%", String.valueOf(hearts));
        if (!ColorUtils.isEmpty(heartsMsg)) sender.sendMessage(heartsMsg);
        String killsMsg = plugin.getLang().msg("stats.kills").replace("%amount%", String.valueOf(plugin.getPlayerDataManager().getInt(t.getUniqueId(), "stats.kills")));
        if (!ColorUtils.isEmpty(killsMsg)) sender.sendMessage(killsMsg);
        String deathsMsg = plugin.getLang().msg("stats.deaths").replace("%amount%", String.valueOf(plugin.getPlayerDataManager().getInt(t.getUniqueId(), "stats.deaths")));
        if (!ColorUtils.isEmpty(deathsMsg)) sender.sendMessage(deathsMsg);
        String stolenMsg = plugin.getLang().msg("stats.stolen").replace("%amount%", String.valueOf(plugin.getPlayerDataManager().getInt(t.getUniqueId(), "stats.stolen")));
        if (!ColorUtils.isEmpty(stolenMsg)) sender.sendMessage(stolenMsg);
        String lostMsg = plugin.getLang().msg("stats.lost").replace("%amount%", String.valueOf(plugin.getPlayerDataManager().getInt(t.getUniqueId(), "stats.lost")));
        if (!ColorUtils.isEmpty(lostMsg)) sender.sendMessage(lostMsg);
    }

    private void handleCurrency(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin currency <give|take|set|view> <player> [amount]"));
            return;
        }
        
        String action = args[1].toLowerCase();
        if (!action.equals("give") && !action.equals("take") && !action.equals("set") && !action.equals("view")) {
            sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin currency <give|take|set|view> <player> [amount]"));
            return;
        }
        
        if (args.length < 3) {
            sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin currency " + action + " <player> [amount]"));
            return;
        }
        
        OfflinePlayer t = Bukkit.getOfflinePlayer(args[2]);
        String playerName = t.getName() != null ? t.getName() : args[2];
        var cm = plugin.getCurrencyManager();
        
        if (action.equals("view")) {
            double balance = cm.getBalance(t.getUniqueId());
            sender.sendMessage(ColorUtils.color("&7Balance of &f" + playerName + "&7: &6" + cm.formatAmount(balance)));
            return;
        }
        
        if (args.length < 4) {
            sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin currency " + action + " <player> <amount>"));
            return;
        }
        
        double amount;
        try { 
            amount = Double.parseDouble(args[3]); 
        } catch (NumberFormatException e) { 
            sender.sendMessage(ColorUtils.color("&cInvalid amount.")); 
            return; 
        }

        switch (action) {
            case "give" -> { 
                cm.add(t.getUniqueId(), amount); 
                sender.sendMessage(ColorUtils.color("&aGave &f" + cm.formatAmount(amount) + " &ato &f" + playerName)); 
            }
            case "take" -> { 
                if (cm.withdraw(t.getUniqueId(), amount)) {
                    sender.sendMessage(ColorUtils.color("&aTook &f" + cm.formatAmount(amount) + " &afrom &f" + playerName));
                } else {
                    sender.sendMessage(ColorUtils.color("&cInsufficient balance. Player only has &f" + cm.formatAmount(cm.getBalance(t.getUniqueId()))));
                }
            }
            case "set" -> { 
                cm.setBalance(t.getUniqueId(), amount); 
                sender.sendMessage(ColorUtils.color("&aSet balance of &f" + playerName + " &ato &f" + cm.formatAmount(amount))); 
            }
        }
    }

    private void handleKill(CommandSender sender, String[] args) {
        if (args.length < 2) { sender.sendMessage("/criscoreadmin kill <player>"); return; }
        Player t = Bukkit.getPlayer(args[1]);
        if (t == null) { sender.sendMessage("Player offline"); return; }
        t.setHealth(0.0);
        String killedMsg = plugin.getLang().msg("admin.killed").replace("%player%", t.getName());
        if (!ColorUtils.isEmpty(killedMsg)) sender.sendMessage(killedMsg);
    }

    private void handleReset(CommandSender sender, String[] args) {
        if (args.length < 2) { sender.sendMessage("/criscoreadmin reset <player>"); return; }
        OfflinePlayer t = Bukkit.getOfflinePlayer(args[1]);
        int def = plugin.getConfig().getInt("settings.default-hearts", 20);
        plugin.getPlayerDataManager().setHearts(t.getUniqueId(), def);
        // Reset stats
        plugin.getPlayerDataManager().addInt(t.getUniqueId(), "stats.kills", -plugin.getPlayerDataManager().getInt(t.getUniqueId(), "stats.kills"));
        plugin.getPlayerDataManager().addInt(t.getUniqueId(), "stats.deaths", -plugin.getPlayerDataManager().getInt(t.getUniqueId(), "stats.deaths"));
        plugin.getPlayerDataManager().addInt(t.getUniqueId(), "stats.stolen", -plugin.getPlayerDataManager().getInt(t.getUniqueId(), "stats.stolen"));
        plugin.getPlayerDataManager().addInt(t.getUniqueId(), "stats.lost", -plugin.getPlayerDataManager().getInt(t.getUniqueId(), "stats.lost"));
        if (t.getPlayer() != null) plugin.getLifeStealManager().applyMaxHealth(t.getPlayer(), def);
        String resetMsg = plugin.getLang().msg("admin.reset").replace("%player%", t.getName());
        if (!ColorUtils.isEmpty(resetMsg)) sender.sendMessage(resetMsg);
    }

    private void handleEvent(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin event <start|stop|pause|resume|list> [event-name]"));
            return;
        }
        
        String action = args[1].toLowerCase();
        
        switch (action) {
            case "start" -> {
                if (args.length < 3) {
                    sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin event start <event-name>"));
                    return;
                }
                String eventName = args[2];
                if (plugin.getEventsManager().startEvent(eventName)) {
                    sender.sendMessage(ColorUtils.color("&aStarted event: &f" + eventName));
                } else {
                    sender.sendMessage(ColorUtils.color("&cFailed to start event: &f" + eventName));
                }
            }
            case "stop" -> {
                if (args.length < 3) {
                    sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin event stop <event-name>"));
                    return;
                }
                String eventName = args[2];
                if (plugin.getEventsManager().stopEvent(eventName)) {
                    sender.sendMessage(ColorUtils.color("&aStopped event: &f" + eventName));
                } else {
                    sender.sendMessage(ColorUtils.color("&cFailed to stop event: &f" + eventName));
                }
            }
            case "pause" -> {
                if (args.length < 3) {
                    sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin event pause <event-name>"));
                    return;
                }
                String eventName = args[2];
                if (plugin.getEventsManager().pauseEvent(eventName)) {
                    sender.sendMessage(ColorUtils.color("&aPaused event: &f" + eventName));
                } else {
                    sender.sendMessage(ColorUtils.color("&cFailed to pause event: &f" + eventName));
                }
            }
            case "resume" -> {
                if (args.length < 3) {
                    sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin event resume <event-name>"));
                    return;
                }
                String eventName = args[2];
                if (plugin.getEventsManager().resumeEvent(eventName)) {
                    sender.sendMessage(ColorUtils.color("&aResumed event: &f" + eventName));
                } else {
                    sender.sendMessage(ColorUtils.color("&cFailed to resume event: &f" + eventName));
                }
            }
            case "list" -> {
                sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
                sender.sendMessage(ColorUtils.color("&c&lCrisStealCore Events"));
                sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
                
                Set<String> loadedEvents = plugin.getEventsManager().getLoadedEventNames();
                Set<String> activeEvents = plugin.getEventsManager().getActiveEventNames();
                
                sender.sendMessage(ColorUtils.color("&7Loaded Events: &f" + loadedEvents.size()));
                for (String eventName : loadedEvents) {
                    if (activeEvents.contains(eventName)) {
                        String timeLeft = plugin.getEventsManager().getEventTimeLeftFormatted(eventName);
                        sender.sendMessage(ColorUtils.color("&a• &f" + eventName + " &7- &aACTIVE &7(&f" + timeLeft + "&7)"));
                    } else {
                        sender.sendMessage(ColorUtils.color("&7• &f" + eventName + " &7- &cinactive"));
                    }
                }
                sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
            }
            default -> {
                sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin event <start|stop|pause|resume|list> [event-name]"));
            }
        }
    }

    private void handleList(CommandSender sender, String[] args) {
        sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        sender.sendMessage(ColorUtils.color("&c&lCrisStealCore &7- &fAvailable Items"));
        sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        
        var items = plugin.getItemsManager().getItemIds();
        if (items.isEmpty()) {
            sender.sendMessage(ColorUtils.color("&cNo items found! Check the items/ folder."));
        } else {
            String listHeaderMsg = plugin.getLang().msg("admin.list-header").replace("%items%", String.join(", ", items));
            if (!ColorUtils.isEmpty(listHeaderMsg)) sender.sendMessage(listHeaderMsg);
            sender.sendMessage(ColorUtils.color("&7Total items loaded: &f" + items.size()));
        }
        sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }

    private void handleDebug(CommandSender sender, String[] args) {
        sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        sender.sendMessage(ColorUtils.color("&c&lCrisStealCore &7- &fDebug Information"));
        sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
        
        File itemsFolder = new File(plugin.getDataFolder(), "items");
        sender.sendMessage(ColorUtils.color("&7Items folder: &f" + itemsFolder.getAbsolutePath()));
        sender.sendMessage(ColorUtils.color("&7Folder exists: &f" + itemsFolder.exists()));
        sender.sendMessage(ColorUtils.color("&7Folder is directory: &f" + itemsFolder.isDirectory()));
        
        if (itemsFolder.exists()) {
            File[] files = itemsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
            sender.sendMessage(ColorUtils.color("&7YML files found: &f" + (files != null ? files.length : 0)));
            if (files != null) {
                for (File file : files) {
                    sender.sendMessage(ColorUtils.color("&7  - &f" + file.getName()));
                }
            }
        }
        
        sender.sendMessage(ColorUtils.color("&7Items loaded in memory: &f" + plugin.getItemsManager().getItemIds().size()));
        sender.sendMessage(ColorUtils.color("&8&m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }

    private void handleNormalize(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin normalize stats <player>"));
            return;
        }
        
        if (!args[1].equalsIgnoreCase("stats")) {
            sender.sendMessage(ColorUtils.color("&cUsage: /criscoreadmin normalize stats <player>"));
            return;
        }
        
        String playerName = args[2];
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerName);
        UUID uuid = offlinePlayer.getUniqueId();
        
        // Get default hearts from config
        int defaultHearts = plugin.getMainConfig().getInt("settings.default-hearts", 20);
        
        // Reset hearts to default (both base and extra)
        plugin.getPlayerDataManager().setBaseHearts(uuid, defaultHearts);
        plugin.getPlayerDataManager().setExtraHearts(uuid, 0);
        
        // Reset all stats to 0
        plugin.getPlayerDataManager().getConfig(uuid).set("stats.kills", 0);
        plugin.getPlayerDataManager().getConfig(uuid).set("stats.deaths", 0);
        plugin.getPlayerDataManager().getConfig(uuid).set("stats.stolen", 0);
        plugin.getPlayerDataManager().getConfig(uuid).set("stats.lost", 0);
        plugin.getPlayerDataManager().saveConfig(uuid, plugin.getPlayerDataManager().getConfig(uuid));
        
        // If player is online, remove all passive effects and update max health
        Player onlinePlayer = offlinePlayer.getPlayer();
        if (onlinePlayer != null) {
            // Remove all passive effects (attribute modifiers and potion effects)
            if (plugin.getItemsManager() != null && plugin.getItemsManager().getPassiveActionsManager() != null) {
                plugin.getItemsManager().getPassiveActionsManager().normalizePlayerStats(onlinePlayer);
            }
            
            // Remove all potion effects that could be from passive actions
            for (org.bukkit.potion.PotionEffectType effectType : org.bukkit.potion.PotionEffectType.values()) {
                if (effectType != null && onlinePlayer.hasPotionEffect(effectType)) {
                    org.bukkit.potion.PotionEffect effect = onlinePlayer.getPotionEffect(effectType);
                    if (effect != null && effect.getDuration() == Integer.MAX_VALUE) {
                        // Likely from passive action, remove it
                        onlinePlayer.removePotionEffect(effectType);
                    }
                }
            }
            
            // Reset all attributes to default by removing all modifiers that look like passive effects
            for (org.bukkit.attribute.Attribute attr : org.bukkit.attribute.Attribute.values()) {
                var instance = onlinePlayer.getAttribute(attr);
                if (instance != null) {
                    // Get all modifiers and remove those with passive_ prefix
                    Set<org.bukkit.attribute.AttributeModifier> toRemove = new java.util.HashSet<>();
                    for (org.bukkit.attribute.AttributeModifier modifier : instance.getModifiers()) {
                        if (modifier.getName().startsWith("passive_")) {
                            toRemove.add(modifier);
                        }
                    }
                    for (org.bukkit.attribute.AttributeModifier modifier : toRemove) {
                        instance.removeModifier(modifier);
                    }
                }
            }
            
            // Reset specific attributes to their default Minecraft values
            var attackDamageInstance = onlinePlayer.getAttribute(org.bukkit.attribute.Attribute.ATTACK_DAMAGE);
            if (attackDamageInstance != null) {
                // Default attack damage is 1.0 for players
                attackDamageInstance.setBaseValue(1.0);
            }
            
            var movementSpeedInstance = onlinePlayer.getAttribute(org.bukkit.attribute.Attribute.MOVEMENT_SPEED);
            if (movementSpeedInstance != null) {
                // Default movement speed is 0.1 for players
                movementSpeedInstance.setBaseValue(0.1);
            }
            
            var armorInstance = onlinePlayer.getAttribute(org.bukkit.attribute.Attribute.ARMOR);
            if (armorInstance != null) {
                // Default armor is 0.0
                armorInstance.setBaseValue(0.0);
            }
            
            var luckInstance = onlinePlayer.getAttribute(org.bukkit.attribute.Attribute.LUCK);
            if (luckInstance != null) {
                // Default luck is 0.0
                luckInstance.setBaseValue(0.0);
            }
            
            // Apply default max health
            plugin.getLifeStealManager().applyMaxHealth(onlinePlayer, defaultHearts);
        }
        
        sender.sendMessage(ColorUtils.color("&aNormalized all stats for &f" + playerName + "&a to default values"));
        sender.sendMessage(ColorUtils.color("&7- Hearts reset to: &f" + defaultHearts));
        sender.sendMessage(ColorUtils.color("&7- Stats reset to: &f0"));
        if (onlinePlayer != null) {
            sender.sendMessage(ColorUtils.color("&7- Removed all passive effects"));
        }
    }
}


