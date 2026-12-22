package dev.nfitems;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class NfItemsPlugin extends JavaPlugin {

    private FrigidListener frigidListener;
    private KaboomListener kaboomListener;

    @Override
    public void onEnable() {
        ItemManager items = new ItemManager(this);
        frigidListener = new FrigidListener(this, items);
        kaboomListener = new KaboomListener(this, items);

        getServer().getPluginManager().registerEvents(new SequenceListener(items), this);
        getServer().getPluginManager().registerEvents(frigidListener, this);
        getServer().getPluginManager().registerEvents(new CorruptionListener(this, items), this);
        getServer().getPluginManager().registerEvents(kaboomListener, this);
        getServer().getPluginManager().registerEvents(new TpRodListener(items), this);
        kaboomListener.start();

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
        if (kaboomListener != null) {
            kaboomListener.shutdown();
        }
    }
}
