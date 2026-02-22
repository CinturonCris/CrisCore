package c.cris.CrisStealCore.chat;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import c.cris.CrisStealCore.Main;
import c.cris.CrisStealCore.Utils.ColorUtils;
import net.md_5.bungee.api.chat.*;
import net.md_5.bungee.api.chat.hover.content.Text;

import java.io.File;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatManager implements Listener, CommandExecutor {
    private final Main plugin;
    private final File chatFile;
    private FileConfiguration chatCfg;
    private final Pattern hexPattern = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private final Map<UUID, UUID> lastMessaged = new HashMap<>(); // sender -> receiver

    public ChatManager(Main plugin) {
        this.plugin = plugin;
        this.chatFile = new File(plugin.getDataFolder(), "chat.yml");
        loadConfig();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        // Commands are registered via plugin.yml, this class implements CommandExecutor
    }

    public void loadConfig() {
        if (!chatFile.exists()) {
            plugin.saveResource("chat.yml", false);
        }
        chatCfg = YamlConfiguration.loadConfiguration(chatFile);
    }

    public void reload() {
        loadConfig();
    }
    
    public FileConfiguration getChatConfig() {
        return chatCfg;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!plugin.getMainConfig().getBoolean("chat.enabled", true)) {
            return;
        }

        Player player = event.getPlayer();
        String message = event.getMessage();
        String format = chatCfg.getString("chat.format", "&7[{displayname}] &f{message}");
        
        // Process colors and RGB based on permissions
        boolean canColor = player.hasPermission(chatCfg.getString("chat.permissions.colors", "criscore.chat.color"));
        boolean canRGB = player.hasPermission(chatCfg.getString("chat.permissions.rgb", "criscore.chat.rgb"));
        
        String processedMessage = message;
        if (canRGB) {
            processedMessage = translateRGB(processedMessage);
        } else if (canColor) {
            processedMessage = ColorUtils.color(processedMessage);
        }
        
        // Replace placeholders in format
        format = format.replace("{displayname}", player.getDisplayName())
                .replace("{username}", player.getName())
                .replace("{world}", player.getWorld().getName())
                .replace("{message}", processedMessage);
        
        // PlaceholderAPI support
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                format = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, format);
            } catch (Throwable ignored) {}
        }
        
        // Build hover messages
        List<String> hoverLines = chatCfg.getStringList("chat.hover-messages");
        if (!hoverLines.isEmpty()) {
            BaseComponent[] hoverText = buildHoverText(player, hoverLines);
            
            // Parse format into components (split by player name if needed)
            String formatColorized = ColorUtils.color(format);
            TextComponent chatComponent = new TextComponent(formatColorized);
            
            // Only set hover/click on the player name part if possible
            chatComponent.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(hoverText)));
            
            // Add click event for private message
            String clickCommand = chatCfg.getString("chat.click-command", "msg {player} ");
            if (!clickCommand.isEmpty() && !clickCommand.equalsIgnoreCase("none")) {
                clickCommand = clickCommand.replace("{player}", player.getName());
                chatComponent.setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, clickCommand));
            }
            
            // Cancel and send custom message
            event.setCancelled(true);
            
            BaseComponent[] finalComponent = new BaseComponent[]{chatComponent};
            for (Player recipient : event.getRecipients()) {
                recipient.spigot().sendMessage(finalComponent);
            }
            
            // Log to console
            Bukkit.getConsoleSender().sendMessage(ColorUtils.color(format));
        } else {
            // No hover, just send formatted message
            event.setFormat(ColorUtils.color(format));
        }
    }

    private BaseComponent[] buildHoverText(Player player, List<String> hoverLines) {
        List<BaseComponent> components = new ArrayList<>();
        
        for (int i = 0; i < hoverLines.size(); i++) {
            String line = hoverLines.get(i);
            
            // Replace placeholders
            int hearts = plugin.getPlayerDataManager().getHearts(player.getUniqueId());
            int kills = plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.kills");
            int deaths = plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.deaths");
            int stolen = plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.stolen");
            int lost = plugin.getPlayerDataManager().getInt(player.getUniqueId(), "stats.lost");
            
            double kdRatio = deaths > 0 ? (double) kills / deaths : kills;
            
            line = line.replace("{player}", player.getName())
                    .replace("{displayname}", player.getDisplayName())
                    .replace("{hearts}", String.valueOf(hearts))
                    .replace("{hearts_symbol}", "❤")
                    .replace("{kills}", String.valueOf(kills))
                    .replace("{deaths}", String.valueOf(deaths))
                    .replace("{stolen}", String.valueOf(stolen))
                    .replace("{lost}", String.valueOf(lost))
                    .replace("{kd_ratio}", String.format("%.2f", kdRatio))
                    .replace("{world}", player.getWorld().getName())
                    .replace("{level}", String.valueOf(player.getLevel()))
                    .replace("{health}", String.format("%.1f", player.getHealth()));
            
            // PlaceholderAPI
            if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                try {
                    line = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, line);
                } catch (Throwable ignored) {}
            }
            
            TextComponent component = new TextComponent(ColorUtils.color(line));
            if (i < hoverLines.size() - 1) {
                component.addExtra("\n");
            }
            components.add(component);
        }
        
        return components.toArray(new BaseComponent[0]);
    }

    public String translateRGB(String text) {
        // Translate &#RRGGBB format
        Matcher hexMatcher = hexPattern.matcher(text);
        StringBuffer result = new StringBuffer();
        while (hexMatcher.find()) {
            String hex = hexMatcher.group(1);
            String replacement = "&x&" + hex.charAt(0) + "&x&" + hex.charAt(1) + 
                               "&x&" + hex.charAt(2) + "&x&" + hex.charAt(3) + 
                               "&x&" + hex.charAt(4) + "&x&" + hex.charAt(5);
            hexMatcher.appendReplacement(result, replacement);
        }
        hexMatcher.appendTail(result);
        
        // Convert &x format to legacy color code
        String finalText = result.toString();
        finalText = ColorUtils.color(finalText); // This handles both & codes and RGB
        
        return finalText;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ColorUtils.color("&cOnly players can use this command."));
            return true;
        }
        
        if (!plugin.getMainConfig().getBoolean("chat.enabled", true)) {
            sender.sendMessage(ColorUtils.color("&cChat features are disabled."));
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length < 2) {
            String usage = chatCfg.getString("commands.msg.usage", "&cUsage: /msg <player> <message>");
            sender.sendMessage(ColorUtils.color(usage));
            return true;
        }
        
        String targetName = args[0];
        Player target = Bukkit.getPlayer(targetName);
        
        if (target == null || !target.isOnline()) {
            String notFound = chatCfg.getString("commands.msg.player-not-found", "&cPlayer not found: {player}");
            sender.sendMessage(ColorUtils.color(notFound.replace("{player}", targetName)));
            return true;
        }
        
        if (target == player) {
            String selfMsg = chatCfg.getString("commands.msg.cannot-message-self", "&cYou cannot message yourself.");
            sender.sendMessage(ColorUtils.color(selfMsg));
            return true;
        }
        
        String[] messageParts = Arrays.copyOfRange(args, 1, args.length);
        String message = String.join(" ", messageParts);
        
        // Process colors
        boolean canColor = player.hasPermission(chatCfg.getString("chat.permissions.colors", "criscore.chat.color"));
        boolean canRGB = player.hasPermission(chatCfg.getString("chat.permissions.rgb", "criscore.chat.rgb"));
        
        if (canRGB) {
            message = translateRGB(message);
        } else if (canColor) {
            message = ColorUtils.color(message);
        }
        
        // Get formats
        String senderFormat = chatCfg.getString("commands.msg.sender-format", "&7[&eYou &7-> &e{receiver}&7] &f{message}");
        String receiverFormat = chatCfg.getString("commands.msg.receiver-format", "&7[&e{sender} &7-> &eYou&7] &f{message}");
        
        senderFormat = senderFormat.replace("{receiver}", target.getName()).replace("{message}", message);
        receiverFormat = receiverFormat.replace("{sender}", player.getName()).replace("{message}", message);
        
        // PlaceholderAPI
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                senderFormat = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, senderFormat);
                receiverFormat = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(target, receiverFormat);
            } catch (Throwable ignored) {}
        }
        
        player.sendMessage(ColorUtils.color(senderFormat));
        target.sendMessage(ColorUtils.color(receiverFormat));
        
        // Store last messaged
        lastMessaged.put(player.getUniqueId(), target.getUniqueId());
        lastMessaged.put(target.getUniqueId(), player.getUniqueId());
        
        return true;
    }

    public UUID getLastMessaged(UUID player) {
        return lastMessaged.get(player);
    }

    public void setLastMessaged(UUID player, UUID target) {
        lastMessaged.put(player, target);
    }

    public static class ReplyCommand implements CommandExecutor {
        private final ChatManager chatManager;
        
        public ReplyCommand(ChatManager chatManager) {
            this.chatManager = chatManager;
        }
        
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(ColorUtils.color("&cOnly players can use this command."));
                return true;
            }
            
            Player player = (Player) sender;
            UUID lastMsgUUID = chatManager.getLastMessaged(player.getUniqueId());
            
            FileConfiguration cfg = chatManager.getChatConfig();
            
            if (lastMsgUUID == null) {
                String noReply = cfg.getString("commands.reply.no-one-to-reply", "&cYou have no one to reply to.");
                player.sendMessage(ColorUtils.color(noReply));
                return true;
            }
            
            Player target = Bukkit.getPlayer(lastMsgUUID);
            if (target == null || !target.isOnline()) {
                String notFound = cfg.getString("commands.reply.player-offline", "&cThat player is offline.");
                player.sendMessage(ColorUtils.color(notFound));
                return true;
            }
            
            if (args.length < 1) {
                String usage = cfg.getString("commands.reply.usage", "&cUsage: /r <message>");
                player.sendMessage(ColorUtils.color(usage));
                return true;
            }
            
            String message = String.join(" ", args);
            
            // Process colors
            boolean canColor = player.hasPermission(cfg.getString("chat.permissions.colors", "criscore.chat.color"));
            boolean canRGB = player.hasPermission(cfg.getString("chat.permissions.rgb", "criscore.chat.rgb"));
            
            if (canRGB) {
                message = chatManager.translateRGB(message);
            } else if (canColor) {
                message = ColorUtils.color(message);
            }
            
            // Get formats
            String senderFormat = cfg.getString("commands.msg.sender-format", "&7[&eYou &7-> &e{receiver}&7] &f{message}");
            String receiverFormat = cfg.getString("commands.msg.receiver-format", "&7[&e{sender} &7-> &eYou&7] &f{message}");
            
            senderFormat = senderFormat.replace("{receiver}", target.getName()).replace("{message}", message);
            receiverFormat = receiverFormat.replace("{sender}", player.getName()).replace("{message}", message);
            
            // PlaceholderAPI
            if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                try {
                    senderFormat = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, senderFormat);
                    receiverFormat = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(target, receiverFormat);
                } catch (Throwable ignored) {}
            }
            
            player.sendMessage(ColorUtils.color(senderFormat));
            target.sendMessage(ColorUtils.color(receiverFormat));
            
            // Update last messaged
            chatManager.setLastMessaged(player.getUniqueId(), target.getUniqueId());
            chatManager.setLastMessaged(target.getUniqueId(), player.getUniqueId());
            
            return true;
        }
    }
}

