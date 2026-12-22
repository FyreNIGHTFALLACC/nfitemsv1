package dev.nfitems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;

/** Builds and identifies the custom items. Items are identified by a hidden tag, not by their name. */
public final class ItemManager {

    public static final String SEQUENCE = "sequence";
    public static final String FRIGID = "frigid";
    public static final String COOLDOWN = "frigid_cooldown";
    public static final String CORRUPTION = "corruption";
    public static final String KABOOM = "kaboom";
    public static final String KABOOM_TNT = "kaboom_tnt";
    public static final String TP_ROD = "tp_rod";

    /** Names shown in command tab-completion. */
    public static final List<String> COMMAND_NAMES = List.of("Sequence", "Frigid", "Corruption", "Kaboom", "tp_rod");

    private final NamespacedKey idKey;
    private final NamespacedKey refillKey;

    public ItemManager(JavaPlugin plugin) {
        this.idKey = new NamespacedKey(plugin, "item_id");
        this.refillKey = new NamespacedKey(plugin, "refill_at");
    }

    public NamespacedKey refillKey() {
        return refillKey;
    }

    /** Returns the item for a /nfitems name (case-insensitive), or null if unknown. */
    public ItemStack createByName(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case SEQUENCE -> createSequence();
            case FRIGID -> createFrigid();
            case CORRUPTION -> createCorruption();
            case KABOOM -> createKaboom();
            case TP_ROD, "tprod" -> createTpRod();
            default -> null;
        };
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

    public ItemStack createCorruption() {
        ItemStack item = new ItemStack(Material.MACE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Corruption", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.addEnchant(Enchantment.BREACH, 4, true);
        meta.addEnchant(Enchantment.DENSITY, 5, true);
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, CORRUPTION);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createKaboom() {
        ItemStack item = new ItemStack(Material.RED_BUNDLE);
        BundleMeta meta = (BundleMeta) item.getItemMeta();
        meta.displayName(Component.text("Kaboom", NamedTextColor.RED)
                .decoration(TextDecoration.ITALIC, false));
        meta.addEnchant(Enchantment.INFINITY, 1, true);
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, KABOOM);
        meta.setItems(List.of(createKaboomMinecart()));
        item.setItemMeta(meta);
        return item;
    }

    /** The TNT minecart that lives inside the Kaboom bundle. */
    public ItemStack createKaboomMinecart() {
        ItemStack item = new ItemStack(Material.TNT_MINECART);
        ItemMeta meta = item.getItemMeta();
        meta.lore(List.of(Component.text("Right-click to throw", NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false)));
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, KABOOM_TNT);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createTpRod() {
        ItemStack item = new ItemStack(Material.FISHING_ROD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("TP Rod", NamedTextColor.LIGHT_PURPLE)
                .decoration(TextDecoration.ITALIC, false));
        if (meta instanceof Damageable damageable) {
            damageable.setMaxDamage(1); // 1 durability
        }
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, TP_ROD);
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
