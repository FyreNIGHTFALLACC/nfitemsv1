package dev.nfitems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** TP Rod: right-click to use it up and swap places with a random player within 25 blocks. */
public final class TpRodListener implements Listener {

    private static final double RADIUS = 25.0;

    private final ItemManager items;

    public TpRodListener(ItemManager items) {
        this.items = items;
    }

    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!items.isItem(event.getItem(), ItemManager.TP_ROD)) {
            return;
        }
        event.setCancelled(true); // no fishing line
        EquipmentSlot hand = event.getHand();
        if (hand == null) {
            return;
        }

        Player user = event.getPlayer();
        List<Player> candidates = new ArrayList<>();
        for (Player other : user.getWorld().getPlayers()) {
            if (other.equals(user) || other.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (other.getLocation().distanceSquared(user.getLocation()) <= RADIUS * RADIUS) {
                candidates.add(other);
            }
        }
        if (candidates.isEmpty()) {
            user.sendActionBar(Component.text("No players within 25 blocks!", NamedTextColor.RED));
            return;
        }

        Player target = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
        user.getInventory().setItem(hand, null); // the rod is used up

        Location userLoc = user.getLocation();
        Location targetLoc = target.getLocation();
        Location toUser = targetLoc.clone();
        toUser.setYaw(userLoc.getYaw());
        toUser.setPitch(userLoc.getPitch());
        Location toTarget = userLoc.clone();
        toTarget.setYaw(targetLoc.getYaw());
        toTarget.setPitch(targetLoc.getPitch());

        user.teleport(toUser);
        target.teleport(toTarget);
        user.setFallDistance(0);
        target.setFallDistance(0);

        user.playSound(user.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
        target.playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
        user.sendActionBar(Component.text("You swapped places with " + target.getName() + "!", NamedTextColor.LIGHT_PURPLE));
        target.sendActionBar(Component.text(user.getName() + " swapped places with you!", NamedTextColor.LIGHT_PURPLE));
    }
}
