package c.cris.CrisStealCore.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import c.cris.CrisStealCore.Main;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class WithdrawTabCompleter implements TabCompleter {

    private final Main plugin;

    public WithdrawTabCompleter(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            if (alias.equalsIgnoreCase("withdrawheart")) {
                // Complete with common amounts
                List<String> amounts = Arrays.asList("1", "2", "3", "5", "10", "20", "50");
                for (String amount : amounts) {
                    if (amount.startsWith(args[0])) {
                        completions.add(amount);
                    }
                }
            }
        }

        return completions;
    }
}
