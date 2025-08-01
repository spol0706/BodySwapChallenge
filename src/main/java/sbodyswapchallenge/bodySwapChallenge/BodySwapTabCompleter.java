package sbodyswapchallenge.bodySwapChallenge;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class BodySwapTabCompleter implements TabCompleter {
    private final BodySwapChallenge plugin;

    public BodySwapTabCompleter(BodySwapChallenge plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.add("start");
            completions.add("stop");
            completions.add("reload");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("start")) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (plugin.getPlayers().size() < plugin.getMaxPlayers() &&
                        !plugin.getPlayers().contains(player)) {
                    completions.add(player.getName());
                }
            }
        }

        return completions;
    }
}