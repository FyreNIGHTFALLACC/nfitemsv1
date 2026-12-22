package dev.nfitems;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Kaboom: a red bundle that always holds one TNT minecart. Take it out and a new one appears after 15 seconds.
 * Right-clicking the minecart throws it 10-15 blocks, where it explodes like normal TNT.
 */
public final class KaboomListener implements Listener {

    private static final long REFILL_MS = 15_000L;
    private static final double MIN_RANGE = 10.0;
    private static final double MAX_RANGE = 15.0;
    private static final double SPEED = 1.3;          // blocks per tick
    private static final double GRAVITY = 0.04;       // blocks per tick^2
    private static final float TNT_POWER = 4.0f;      // same as a normal TNT explosion
    private static final int MAX_FLIGHT_TICKS = 100;

    private final JavaPlugin plugin;
    private final ItemManager items;
    private final Set<Entity> flying = new HashSet<>();
    private BukkitTask scanTask;

    public KaboomListener(JavaPlugin plugin, ItemManager items) {
        this.plugin = plugin;
        this.items = items;
    }

    public void start() {
        scanTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::scan, 20L, 5L);
    }

    public void shutdown() {
        if (scanTask != null) {
            scanTask.cancel();
        }
        for (Entity cart : new ArrayList<>(flying)) {
            cart.remove();
        }
        flying.clear();
    }

    // ------------------------------------------------------------------ bundle upkeep

    /** Keeps each Kaboom bundle holding exactly one TNT minecart, refilling 15 seconds after it was taken out. */
    private void scan() {
        long now = System.currentTimeMillis();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            PlayerInventory inv = player.getInventory();
            for (int slot = 0; slot <= 40; slot++) {
                ItemStack item = inv.getItem(slot);
                if (!items.isItem(item, ItemManager.KABOOM)) {
                    continue;
                }
                if (!(item.getItemMeta() instanceof BundleMeta meta)) {
                    continue;
                }
                PersistentDataContainer pdc = meta.getPersistentDataContainer();
                Long refillAt = pdc.get(items.refillKey(), PersistentDataType.LONG);
                boolean changed = false;

                // Only one Kaboom minecart may stay inside; anything else is handed back to the player.
                List<ItemStack> keep = new ArrayList<>();
                List<ItemStack> foreign = new ArrayList<>();
                for (ItemStack inside : meta.getItems()) {
                    if (keep.isEmpty() && items.isItem(inside, ItemManager.KABOOM_TNT)) {
                        keep.add(inside);
                    } else {
                        foreign.add(inside);
                    }
                }
                if (!foreign.isEmpty()) {
                    meta.setItems(keep);
                    changed = true;
                    for (ItemStack extra : foreign) {
                        inv.addItem(extra).values()
                                .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
                    }
                }

                if (!keep.isEmpty()) {
                    if (refillAt != null) {
                        pdc.remove(items.refillKey());
                        changed = true;
                    }
                } else if (refillAt == null) {
                    pdc.set(items.refillKey(), PersistentDataType.LONG, now + REFILL_MS);
                    changed = true;
                } else if (now >= refillAt) {
                    meta.setItems(List.of(items.createKaboomMinecart()));
                    pdc.remove(items.refillKey());
                    changed = true;
                }

                if (changed) {
                    item.setItemMeta(meta);
                    inv.setItem(slot, item);
                }
            }
        }
    }

    // ------------------------------------------------------------------ throwing

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!items.isItem(event.getItem(), ItemManager.KABOOM_TNT)) {
            return;
        }
        event.setCancelled(true); // stops it being placed on rails
        EquipmentSlot hand = event.getHand();
        if (hand == null) {
            return;
        }
        Player player = event.getPlayer();
        player.getInventory().setItem(hand, null);
        launch(player);
    }

    private void launch(Player player) {
        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        double range = ThreadLocalRandom.current().nextDouble(MIN_RANGE, MAX_RANGE);
        Location start = eye.clone().add(dir.clone().multiply(0.8));

        Entity cart = world.spawnEntity(start, EntityType.TNT_MINECART);
        cart.setGravity(false);
        cart.setInvulnerable(true);
        cart.setSilent(true);
        cart.setPersistent(false);
        flying.add(cart);

        new BukkitRunnable() {
            final Vector vel = dir.clone().multiply(SPEED);
            final Location pos = start.clone();
            double traveled = 0;
            int age = 0;

            @Override
            public void run() {
                age++;
                if (!cart.isValid()) {
                    flying.remove(cart);
                    cancel();
                    return;
                }
                if (age > MAX_FLIGHT_TICKS) {
                    detonate(cart, pos, player);
                    cancel();
                    return;
                }
                if (pos.getY() < world.getMinHeight()) {
                    flying.remove(cart);
                    cart.remove();
                    cancel();
                    return;
                }

                vel.setY(vel.getY() - GRAVITY);
                if (traveled >= range) {
                    // Thrown as far as it goes: stop moving forward and drop to the ground.
                    vel.setX(0);
                    vel.setZ(0);
                }

                double length = vel.length();
                if (length > 1.0E-6) {
                    RayTraceResult hit = world.rayTrace(pos, vel.clone().normalize(), length,
                            FluidCollisionMode.NEVER, true, 0.25,
                            e -> e instanceof LivingEntity && !e.equals(player));
                    if (hit != null) {
                        Location at = hit.getHitPosition().toLocation(world);
                        if (hit.getHitBlockFace() != null) {
                            at.add(hit.getHitBlockFace().getDirection().multiply(0.3));
                        }
                        detonate(cart, at, player);
                        cancel();
                        return;
                    }
                }

                pos.add(vel);
                traveled += length;
                cart.teleport(pos);
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void detonate(Entity cart, Location at, Player thrower) {
        flying.remove(cart);
        cart.remove();
        at.getWorld().createExplosion(at, TNT_POWER, false, true, thrower.isOnline() ? thrower : null);
    }
}
