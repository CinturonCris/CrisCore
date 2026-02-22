package c.cris.CrisStealCore.commands;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import c.cris.CrisStealCore.Main;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AdminTabCompleter implements TabCompleter {

    private final Main plugin;

    public AdminTabCompleter(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            List<String> subcommands = Arrays.asList("set", "add", "remove", "give", "take", "stats", "kill", "reset", 
                "revive", "unban", "transfer", "broadcast", "reload", "save", "backup", "export", "heartsbar", 
                "drop", "bancheck", "reviveall", "list", "currency", "event", "normalize");
            for (String subcommand : subcommands) {
                if (subcommand.toLowerCase().startsWith(args[0].toLowerCase())) {
                    completions.add(subcommand);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("event")) {
            completions.addAll(Arrays.asList("start", "stop", "pause", "resume", "list"));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("event") && 
                   (args[1].equalsIgnoreCase("start") || args[1].equalsIgnoreCase("stop") || 
                    args[1].equalsIgnoreCase("pause") || args[1].equalsIgnoreCase("resume"))) {
            completions.addAll(plugin.getEventsManager().getLoadedEventNames());
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove")) {
                if (args[1].equalsIgnoreCase("healt")) {
                    completions.add("healt");
                } else if (args[1].toLowerCase().startsWith("healt")) {
                    completions.add("healt");
                }
            } else if (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("take")) {
                // Complete with custom item IDs
                completions.addAll(plugin.getItemsManager().getItemIds());
            } else if (args[0].equalsIgnoreCase("currency")) {
                completions.addAll(Arrays.asList("give", "take", "set", "view"));
            } else if (args[0].equalsIgnoreCase("stats") || args[0].equalsIgnoreCase("kill") || 
                      args[0].equalsIgnoreCase("reset") || args[0].equalsIgnoreCase("revive") || 
                      args[0].equalsIgnoreCase("unban") || args[0].equalsIgnoreCase("transfer")) {
                // Complete with online player names
                Bukkit.getOnlinePlayers().forEach(p -> {
                    if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                        completions.add(p.getName());
                    }
                });
            } else if (args[0].equalsIgnoreCase("normalize")) {
                completions.addAll(Arrays.asList("stats"));
            }
        } else if (args.length == 3) {
            if (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove")) {
                if (args[1].equalsIgnoreCase("healt")) {
                    // Complete with online player names
                    Bukkit.getOnlinePlayers().forEach(p -> {
                        if (p.getName().toLowerCase().startsWith(args[2].toLowerCase())) {
                            completions.add(p.getName());
                        }
                    });
                }
            } else if (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("take")) {
                // Complete with online player names
                Bukkit.getOnlinePlayers().forEach(p -> {
                    if (p.getName().toLowerCase().startsWith(args[2].toLowerCase())) {
                        completions.add(p.getName());
                    }
                });
            } else if (args[0].equalsIgnoreCase("currency")) {
                Bukkit.getOnlinePlayers().forEach(p -> {
                    if (p.getName().toLowerCase().startsWith(args[2].toLowerCase())) {
                        completions.add(p.getName());
                    }
                });
            } else if (args[0].equalsIgnoreCase("normalize") && args[1].equalsIgnoreCase("stats")) {
                // Complete with online player names
                Bukkit.getOnlinePlayers().forEach(p -> {
                    if (p.getName().toLowerCase().startsWith(args[2].toLowerCase())) {
                        completions.add(p.getName());
                    }
                });
            }
        } else if (args.length == 4) {
            if (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove")) {
                if (args[1].equalsIgnoreCase("healt")) {
                    // Complete with numbers
                    completions.addAll(Arrays.asList("1", "5", "10", "20", "50", "100"));
                }
            } else if (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("take")) {
                // Complete with numbers
                completions.addAll(Arrays.asList("1", "5", "10", "20", "50", "100"));
            } else if (args[0].equalsIgnoreCase("currency")) {
                completions.addAll(Arrays.asList("10", "100", "1000", "5000"));
            }
        }

        return completions;
    }
}
