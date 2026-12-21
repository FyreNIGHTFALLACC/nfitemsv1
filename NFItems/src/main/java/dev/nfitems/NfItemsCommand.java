package dev.nfitems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /nfitems give <player|@selector> <Sequence|Frigid> */
public final class NfItemsCommand implements CommandExecutor, TabCompleter {

    private static final List<String> ITEM_NAMES = List.of("Sequence", "Frigid");
    private static final List<String> SELECTORS = List.of("@p", "@s", "@a", "@r");

    private final ItemManager items;

    public NfItemsCommand(ItemManager items) {
        this.items = items;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 3 || !args[0].equalsIgnoreCase("give")) {
            sender.sendMessage(Component.text("Usage: /" + label + " give <player|selector> <Sequence|Frigid>",
                    NamedTextColor.RED));
            return true;
        }

        String itemName = args[2].toLowerCase(Locale.ROOT);
        if (!itemName.equals(ItemManager.SEQUENCE) && !itemName.equals(ItemManager.FRIGID)) {
            sender.sendMessage(Component.text("Unknown item '" + args[2] + "'. Available: Sequence, Frigid",
                    NamedTextColor.RED));
            return true;
        }

        List<Player> targets = resolveTargets(sender, args[1]);
        if (targets.isEmpty()) {
            sender.sendMessage(Component.text("No matching player found.", NamedTextColor.RED));
            return true;
        }

        for (Player target : targets) {
            ItemStack item = itemName.equals(ItemManager.SEQUENCE) ? items.createSequence() : items.createFrigid();
            item.getItemMeta(); // make sure meta is initialised
            target.getInventory().addItem(item).values()
                    .forEach(left -> target.getWorld().dropItemNaturally(target.getLocation(), left));
            sender.sendMessage(Component.text("Gave " + (itemName.equals(ItemManager.SEQUENCE) ? "Sequence" : "Frigid")
                    + " to " + target.getName() + ".", NamedTextColor.GREEN));
        }
        return true;
    }

    private List<Player> resolveTargets(CommandSender sender, String input) {
        List<Player> result = new ArrayList<>();
        if (input.startsWith("@")) {
            try {
                for (Entity entity : Bukkit.selectEntities(sender, input)) {
                    if (entity instanceof Player player) {
                        result.add(player);
                    }
                }
            } catch (IllegalArgumentException ignored) {
                // invalid selector -> empty result
            }
        } else {
            Player player = Bukkit.getPlayerExact(input);
            if (player != null) {
                result.add(player);
            }
        }
        return result;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        switch (args.length) {
            case 1 -> options.add("give");
            case 2 -> {
                options.addAll(SELECTORS);
                Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
            }
            case 3 -> options.addAll(ITEM_NAMES);
            default -> { }
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(typed));
        return options;
    }
}
