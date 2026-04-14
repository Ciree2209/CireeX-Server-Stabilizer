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

// /stabilizer chunks
public class ChunksCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public ChunksCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        MessageUtil.sendHeader(sender, "Loaded Chunks");

        int totalChunks = 0;

        for (World world : Bukkit.getWorlds()) {
            int count = plugin.getPerformanceMonitor().getChunkCount(world);
            totalChunks += count;

            MessageUtil.send(sender, "&b" + world.getName() + "&7: &e" +
                    MessageUtil.formatNumber(count) + " chunks");
        }

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&7Total: &e" + MessageUtil.formatNumber(totalChunks));
        MessageUtil.sendDivider(sender);
    }

    @Override
    public String getName() {
        return "chunks";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("chunk");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
