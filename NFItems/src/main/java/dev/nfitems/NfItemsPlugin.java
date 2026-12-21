package dev.nfitems;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class NfItemsPlugin extends JavaPlugin {

    private FrigidListener frigidListener;

    @Override
    public void onEnable() {
        ItemManager items = new ItemManager(this);
        frigidListener = new FrigidListener(this, items);

        getServer().getPluginManager().registerEvents(new SequenceListener(items), this);
        getServer().getPluginManager().registerEvents(frigidListener, this);

        NfItemsCommand executor = new NfItemsCommand(items);
        PluginCommand command = getCommand("nfitems");
        if (command != null) {
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
    }

    @Override
    public void onDisable() {
        if (frigidListener != null) {
            frigidListener.shutdown();
        }
    }
}
