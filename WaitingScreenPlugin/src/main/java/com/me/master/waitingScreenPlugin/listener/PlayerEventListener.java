package com.me.master.waitingScreenPlugin.listener;

import com.me.master.waitingScreenPlugin.WaitingStateManager;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.*;
import org.bukkit.tag.DamageTypeTags;

public class PlayerEventListener implements Listener {

    private final WaitingStateManager manager;

    public PlayerEventListener(WaitingStateManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) { manager.onPlayerJoin(e.getPlayer()); }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { manager.onPlayerQuit(e.getPlayer()); }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) { manager.onPlayerRespawn(e.getPlayer()); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangedWorld(PlayerChangedWorldEvent e) { manager.onPlayerChangedWorld(e.getPlayer()); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent e) {
        if (!manager.isWaitingActive() || !manager.isBlockChat()) return;
        Player p = e.getPlayer();
        if (manager.isExempt(p)) return;
        e.setCancelled(true);
        p.sendMessage("§cChat is disabled during waiting screen");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!manager.isRestricted(p)) return;
        e.setCancelled(true);
        p.sendMessage("§cCommands are disabled during waiting screen");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!manager.isWaitingActive() || !manager.isProtectPlayers()) return;
        if (!(e.getEntity() instanceof Player p)) return;
        if (manager.isExempt(p)) return;
        if (DamageTypeTags.BYPASSES_INVULNERABILITY.isTagged(e.getDamageSource().getDamageType())) return;
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFoodChange(FoodLevelChangeEvent e) {
        if (!manager.isWaitingActive() || !manager.isFreezeHunger()) return;
        if (!(e.getEntity() instanceof Player p)) return;
        if (manager.isExempt(p)) return;
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (!manager.isBlockInteractions() || !manager.isRestricted(e.getPlayer())) return;
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (!manager.isBlockInteractions() || !manager.isRestricted(e.getPlayer())) return;
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent e) {
        if (!manager.isBlockInteractions() || !manager.isRestricted(e.getPlayer())) return;
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent e) {
        if (!manager.isBlockInteractions() || !manager.isRestricted(e.getPlayer())) return;
        e.setCancelled(true);
        manager.resyncInventory(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (!manager.isBlockInteractions() || !manager.isRestricted(e.getPlayer())) return;
        e.setCancelled(true);
        manager.resyncInventory(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (!manager.isRestricted(e.getPlayer())) return;
        PlayerTeleportEvent.TeleportCause cause = e.getCause();
        if (cause == PlayerTeleportEvent.TeleportCause.ENDER_PEARL || cause == PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleported(PlayerTeleportEvent e) {
        PlayerTeleportEvent.TeleportCause cause = e.getCause();
        if (cause == PlayerTeleportEvent.TeleportCause.COMMAND || cause == PlayerTeleportEvent.TeleportCause.PLUGIN) {
            manager.onPlayerTeleported(e.getPlayer(), e.getTo());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location back = manager.clampToAnchor(e.getPlayer(), e.getTo());
        if (back != null) e.setTo(back);
    }
}
