package dev.nfitems;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Hitting a player with Sequence gives them one random negative effect for exactly 10 seconds. */
public final class SequenceListener implements Listener {

    private static final int DURATION_TICKS = 10 * 20; // exactly 10 seconds

    // Edit this list to add or remove possible effects.
    private static final List<PotionEffectType> NEGATIVE_EFFECTS = List.of(
            PotionEffectType.SLOWNESS,
            PotionEffectType.MINING_FATIGUE,
            PotionEffectType.NAUSEA,
            PotionEffectType.BLINDNESS,
            PotionEffectType.HUNGER,
            PotionEffectType.WEAKNESS,
            PotionEffectType.POISON,
            PotionEffectType.WITHER,
            PotionEffectType.LEVITATION,
            PotionEffectType.DARKNESS,
            PotionEffectType.UNLUCK
    );

    private final ItemManager items;

    public SequenceListener(ItemManager items) {
        this.items = items;
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (event.getCause() != DamageCause.ENTITY_ATTACK) {
            return;
        }
        if (!(event.getDamager() instanceof Player attacker) || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (!items.isItem(attacker.getInventory().getItemInMainHand(), ItemManager.SEQUENCE)) {
            return;
        }

        PotionEffectType type = NEGATIVE_EFFECTS.get(ThreadLocalRandom.current().nextInt(NEGATIVE_EFFECTS.size()));
        victim.addPotionEffect(new PotionEffect(type, DURATION_TICKS, 0));
    }
}
