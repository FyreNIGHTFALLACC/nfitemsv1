package dev.nfitems;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Corruption: each mace hit on a player or mob has a 1 in 7 chance to call down 1-5 lightning bolts. */
public final class CorruptionListener implements Listener {

    private static final int ODDS = 7;            // 1 in 7
    private static final int MAX_BOLTS = 5;       // "up to 5"
    private static final int BOLT_INTERVAL = 4;   // ticks between bolts
    private static final long PROTECT_MS = (MAX_BOLTS * BOLT_INTERVAL + 10) * 50L;

    private final JavaPlugin plugin;
    private final ItemManager items;

    /** The wielder is immune to the lightning they summon, since they stand right next to the target. */
    private final Map<UUID, Long> protectedUntil = new HashMap<>();

    public CorruptionListener(JavaPlugin plugin, ItemManager items) {
        this.plugin = plugin;
        this.items = items;
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (event.getCause() != DamageCause.ENTITY_ATTACK) {
            return;
        }
        if (!(event.getDamager() instanceof Player attacker) || !(event.getEntity() instanceof LivingEntity victim)) {
            return;
        }
        if (!items.isItem(attacker.getInventory().getItemInMainHand(), ItemManager.CORRUPTION)) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextInt(ODDS) != 0) {
            return;
        }
        summon(attacker, victim, random.nextInt(1, MAX_BOLTS + 1));
    }

    private void summon(Player attacker, LivingEntity victim, int bolts) {
        protectedUntil.put(attacker.getUniqueId(), System.currentTimeMillis() + PROTECT_MS);

        new BukkitRunnable() {
            int fired = 0;
            Location last = victim.getLocation();

            @Override
            public void run() {
                if (fired >= bolts) {
                    cancel();
                    return;
                }
                if (victim.isValid()) {
                    last = victim.getLocation();
                }
                boolean wasBurning = attacker.getFireTicks() > 0;
                last.getWorld().strikeLightning(last);
                if (!wasBurning) {
                    // Lightning ignites everything nearby on its first tick; put the wielder out again.
                    plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                        if (attacker.isOnline() && !attacker.isDead()) {
                            attacker.setFireTicks(0);
                        }
                    }, 3L);
                }
                fired++;
            }
        }.runTaskTimer(plugin, 0L, BOLT_INTERVAL);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLightningDamage(EntityDamageEvent event) {
        if (event.getCause() != DamageCause.LIGHTNING || !(event.getEntity() instanceof Player player)) {
            return;
        }
        Long until = protectedUntil.get(player.getUniqueId());
        if (until == null) {
            return;
        }
        if (System.currentTimeMillis() <= until) {
            event.setCancelled(true);
        } else {
            protectedUntil.remove(player.getUniqueId());
        }
    }
}
