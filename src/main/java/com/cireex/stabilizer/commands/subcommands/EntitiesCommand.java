package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer entities
public class EntitiesCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public EntitiesCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        MessageUtil.sendHeader(sender, "Entity Breakdown");

        int totalEntities = 0;

        for (World world : Bukkit.getWorlds()) {
            int count = plugin.getPerformanceMonitor().getEntityCount(world);
            totalEntities += count;

            MessageUtil.send(sender, "&b" + world.getName() + "&7: &e" +
                    MessageUtil.formatNumber(count) + " entities");
        }

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&7Total: &e" + MessageUtil.formatNumber(totalEntities));
        MessageUtil.sendDivider(sender);
    }

    @Override
    public String getName() {
        return "entities";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("ent", "mobs");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
