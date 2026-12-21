package dev.nfitems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Builds and identifies the custom items. Items are identified by a hidden tag, not by their name. */
public final class ItemManager {

    public static final String SEQUENCE = "sequence";
    public static final String FRIGID = "frigid";
    public static final String COOLDOWN = "frigid_cooldown";

    private final NamespacedKey idKey;

    public ItemManager(JavaPlugin plugin) {
        this.idKey = new NamespacedKey(plugin, "item_id");
    }

    public ItemStack createSequence() {
        ItemStack item = new ItemStack(Material.LIME_DYE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Sequence", NamedTextColor.GREEN, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, SEQUENCE);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createFrigid() {
        ItemStack item = new ItemStack(Material.SNOWBALL);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Frigid", NamedTextColor.AQUA, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.addEnchant(Enchantment.FROST_WALKER, 1, true);
        meta.setMaxStackSize(1); // one Frigid per slot, so each slot has its own cooldown
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, FRIGID);
        item.setItemMeta(meta);
        return item;
    }

    /** Stands in for Frigid while it recharges. It fills the slot so nothing else can go there. */
    public ItemStack createCooldownPlaceholder() {
        ItemStack item = new ItemStack(Material.CLOCK);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Frigid (recharging...)", NamedTextColor.GRAY, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.setMaxStackSize(1);
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, COOLDOWN);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isItem(ItemStack item, String id) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        String stored = item.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
        return id.equals(stored);
    }
}
