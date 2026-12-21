package dev.nfitems;

import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Frigid: a thrown snowball that applies Slowness 10 + freezing for 5 seconds.
 * After a throw, the slot holds a recharging placeholder for 20 seconds, then Frigid returns to that slot.
 */
public final class FrigidListener implements Listener {

    private static final int COOLDOWN_TICKS = 20 * 20; // 20 seconds
    private static final int EFFECT_TICKS = 5 * 20;    // 5 seconds
    private static final int SLOWNESS_AMPLIFIER = 9;   // amplifier 9 = Slowness 10
    private static final int OFFHAND_SLOT = 40;

    private final JavaPlugin plugin;
    private final ItemManager items;

    /** player -> (inventory slot -> pending task). Every entry is one Frigid that is currently recharging. */
    private final Map<UUID, Map<Integer, BukkitTask>> cooldowns = new HashMap<>();

    public FrigidListener(JavaPlugin plugin, ItemManager items) {
        this.plugin = plugin;
        this.items = items;
    }

    // ------------------------------------------------------------------ throwing / hitting

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof Snowball snowball)) {
            return;
        }
        if (!(snowball.getShooter() instanceof Player player)) {
            return;
        }
        if (!items.isItem(snowball.getItem(), ItemManager.FRIGID)) {
            return;
        }

        PlayerInventory inv = player.getInventory();
        int slot;
        if (items.isItem(inv.getItemInMainHand(), ItemManager.FRIGID)) {
            slot = inv.getHeldItemSlot();
        } else if (items.isItem(inv.getItemInOffHand(), ItemManager.FRIGID)) {
            slot = OFFHAND_SLOT;
        } else {
            return;
        }
        startCooldown(player, slot);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball snowball)) {
            return;
        }
        if (!(event.getHitEntity() instanceof Player victim)) {
            return;
        }
        if (!items.isItem(snowball.getItem(), ItemManager.FRIGID)) {
            return;
        }

        victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, EFFECT_TICKS, SLOWNESS_AMPLIFIER));
        freeze(victim);
    }

    /** Vanilla "freezing" (powder snow overlay) has no potion effect, so keep the freeze ticks maxed for 5 seconds. */
    private void freeze(Player victim) {
        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!victim.isOnline() || victim.isDead() || ticks >= EFFECT_TICKS) {
                    if (victim.isOnline()) {
                        victim.setFreezeTicks(0);
                    }
                    cancel();
                    return;
                }
                victim.setFreezeTicks(victim.getMaxFreezeTicks());
                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ------------------------------------------------------------------ cooldown handling

    private void startCooldown(Player player, int slot) {
        UUID id = player.getUniqueId();
        Map<Integer, BukkitTask> slots = cooldowns.computeIfAbsent(id, k -> new HashMap<>());
        if (slots.containsKey(slot)) {
            return;
        }
        BukkitScheduler scheduler = plugin.getServer().getScheduler();

        // The thrown snowball is consumed right after the launch event, so fill the slot one tick later.
        BukkitTask first = scheduler.runTaskLater(plugin, () -> {
            Map<Integer, BukkitTask> current = cooldowns.get(id);
            if (current == null || !player.isOnline()) {
                return;
            }
            player.getInventory().setItem(slot, items.createCooldownPlaceholder());
            current.put(slot, scheduler.runTaskLater(plugin, () -> finishCooldown(player, slot), COOLDOWN_TICKS - 1L));
        }, 1L);
        slots.put(slot, first);
    }

    private void finishCooldown(Player player, int slot) {
        UUID id = player.getUniqueId();
        Map<Integer, BukkitTask> slots = cooldowns.get(id);
        if (slots != null) {
            slots.remove(slot);
            if (slots.isEmpty()) {
                cooldowns.remove(id);
            }
        }
        if (player.isOnline()) {
            giveBack(player, slot);
        }
    }

    /** Puts Frigid back into the slot (replacing the placeholder). Falls back to any free space if needed. */
    private void giveBack(Player player, int slot) {
        PlayerInventory inv = player.getInventory();
        ItemStack current = inv.getItem(slot);
        ItemStack frigid = items.createFrigid();
        if (current == null || current.getType().isAir() || items.isItem(current, ItemManager.COOLDOWN)) {
            inv.setItem(slot, frigid);
        } else {
            inv.addItem(frigid).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
    }

    private void clearCooldowns(Player player, boolean restoreItems) {
        Map<Integer, BukkitTask> slots = cooldowns.remove(player.getUniqueId());
        if (slots == null) {
            return;
        }
        for (Map.Entry<Integer, BukkitTask> entry : slots.entrySet()) {
            entry.getValue().cancel();
            if (restoreItems) {
                giveBack(player, entry.getKey());
            }
        }
    }

    /** Replaces any leftover placeholders (e.g. after a server crash) with Frigid. */
    private void restoreStrayPlaceholders(Player player) {
        PlayerInventory inv = player.getInventory();
        for (int slot = 0; slot <= OFFHAND_SLOT; slot++) {
            if (items.isItem(inv.getItem(slot), ItemManager.COOLDOWN)) {
                inv.setItem(slot, items.createFrigid());
            }
        }
    }

    public void shutdown() {
        for (Player player : new ArrayList<>(plugin.getServer().getOnlinePlayers())) {
            clearCooldowns(player, true);
            restoreStrayPlaceholders(player);
        }
        cooldowns.clear();
    }

    // ------------------------------------------------------------------ join / quit / death

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        restoreStrayPlaceholders(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clearCooldowns(event.getPlayer(), true);
        restoreStrayPlaceholders(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        Map<Integer, BukkitTask> slots = cooldowns.remove(player.getUniqueId());
        int pending = 0;
        if (slots != null) {
            pending = slots.size();
            slots.values().forEach(BukkitTask::cancel);
        }

        if (event.getKeepInventory()) {
            PlayerInventory inv = player.getInventory();
            for (int slot = 0; slot <= OFFHAND_SLOT; slot++) {
                if (items.isItem(inv.getItem(slot), ItemManager.COOLDOWN)) {
                    inv.setItem(slot, items.createFrigid());
                    pending--;
                }
            }
            // A throw in the last tick (placeholder not placed yet): hand the item back.
            for (int i = 0; i < pending; i++) {
                inv.addItem(items.createFrigid());
            }
        } else {
            Iterator<ItemStack> it = event.getDrops().iterator();
            while (it.hasNext()) {
                if (items.isItem(it.next(), ItemManager.COOLDOWN)) {
                    it.remove();
                }
            }
            // Drop the real Frigid instead of the placeholder so the item isn't lost.
            for (int i = 0; i < pending; i++) {
                event.getDrops().add(items.createFrigid());
            }
        }
    }

    // ------------------------------------------------------------------ keep the placeholder locked in its slot

    private boolean isPlaceholder(ItemStack item) {
        return items.isItem(item, ItemManager.COOLDOWN);
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (isPlaceholder(event.getCurrentItem()) || isPlaceholder(event.getCursor())) {
            event.setCancelled(true);
            return;
        }
        if (event.getWhoClicked() instanceof Player player) {
            ClickType click = event.getClick();
            if (click == ClickType.NUMBER_KEY && event.getHotbarButton() >= 0
                    && isPlaceholder(player.getInventory().getItem(event.getHotbarButton()))) {
                event.setCancelled(true);
            } else if (click == ClickType.SWAP_OFFHAND && isPlaceholder(player.getInventory().getItemInOffHand())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        for (int rawSlot : event.getRawSlots()) {
            if (isPlaceholder(event.getView().getItem(rawSlot))) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (isPlaceholder(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (isPlaceholder(event.getMainHandItem()) || isPlaceholder(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (isPlaceholder(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (isPlaceholder(event.getPlayer().getInventory().getItem(event.getHand()))) {
            event.setCancelled(true);
        }
    }
}
