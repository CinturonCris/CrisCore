package c.cris.CrisStealCore.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import c.cris.CrisStealCore.Main;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class HeartsTabCompleter implements TabCompleter {

    private final Main plugin;

    public HeartsTabCompleter(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            if (alias.equalsIgnoreCase("heart")) {
                List<String> subcommands = Arrays.asList("shop");
                for (String subcommand : subcommands) {
                    if (subcommand.toLowerCase().startsWith(args[0].toLowerCase())) {
                        completions.add(subcommand);
                    }
                }
            }
        }

        return completions;
    }
}
