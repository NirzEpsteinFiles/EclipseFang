package com.altar.eclipsefang;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Eclipse Fang - custom weapon.
 *
 * Passive:           Umbral Hunger (hit stacks, up to 5: +4% damage each, Speed at 3+)
 * Shift + Offhand:   Rift Step (dash 8 blocks, slowing afterimage left behind) - 20s
 * Offhand (F):       Eclipse Pull (pull enemies in 6 blocks, blind 3s, Resistance I) - 35s
 */
public class EclipseFangPlugin extends JavaPlugin implements Listener {

    private static final int MAX_STACKS = 5;
    private static final double DAMAGE_PER_STACK = 0.04;
    private static final long STACK_DECAY_MS = 8000;
    private static final long RIFT_COOLDOWN_MS = 20_000;
    private static final long PULL_COOLDOWN_MS = 35_000;
    private static final double RIFT_DISTANCE = 8.0;
    private static final double PULL_RADIUS = 6.0;

    private NamespacedKey fangKey;
    private final Map<UUID, Integer> stacks = new HashMap<>();
    private final Map<UUID, Long> lastHit = new HashMap<>();
    private final Map<UUID, Long> riftCooldown = new HashMap<>();
    private final Map<UUID, Long> pullCooldown = new HashMap<>();

    @Override
    public void onEnable() {
        fangKey = new NamespacedKey(this, "eclipse_fang");
        getServer().getPluginManager().registerEvents(this, this);

        new BukkitRunnable() {
            @Override
            public void run() {
                long now = System.currentTimeMillis();
                Iterator<Map.Entry<UUID, Long>> it = lastHit.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<UUID, Long> en = it.next();
                    if (now - en.getValue() > STACK_DECAY_MS) {
                        stacks.remove(en.getKey());
                        it.remove();
                    }
                }
                for (Map.Entry<UUID, Integer> en : stacks.entrySet()) {
                    Player p = getServer().getPlayer(en.getKey());
                    if (p != null && en.getValue() >= 3 && isFang(p.getInventory().getItemInMainHand())) {
                        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 30, 0, true, false));
                    }
                }
            }
        }.runTaskTimer(this, 10L, 10L);
    }

    public ItemStack createFang() {
        ItemStack item = new ItemStack(Material.NETHERITE_SWORD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Eclipse Fang", NamedTextColor.DARK_PURPLE)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                line("Passive: Umbral Hunger", NamedTextColor.LIGHT_PURPLE),
                line("Shift + F: Rift Step", NamedTextColor.GRAY),
                line("F: Eclipse Pull", NamedTextColor.GRAY)));
        meta.setItemModel(NamespacedKey.fromString("altar:eclipse_fang"));
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(fangKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private boolean isFang(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(fangKey, PersistentDataType.BYTE);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("eclipsefang.give")) {
            sender.sendMessage("You don't have permission.");
            return true;
        }
        Player target = null;
        if (args.length >= 2) target = getServer().getPlayer(args[1]);
        else if (sender instanceof Player p) target = p;
        if (target == null) {
            sender.sendMessage("Usage: /eclipsefang give [player]");
            return true;
        }
        target.getInventory().addItem(createFang());
        sender.sendMessage("Gave Eclipse Fang to " + target.getName() + ".");
        return true;
    }

    // ---------------- Passive: Umbral Hunger ----------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (!isFang(p.getInventory().getItemInMainHand())) return;
        if (!(e.getEntity() instanceof LivingEntity target)) return;

        int count = Math.min(MAX_STACKS, stacks.getOrDefault(p.getUniqueId(), 0) + 1);
        stacks.put(p.getUniqueId(), count);
        lastHit.put(p.getUniqueId(), System.currentTimeMillis());

        e.setDamage(e.getDamage() * (1.0 + DAMAGE_PER_STACK * count));
        target.getWorld().spawnParticle(Particle.PORTAL, target.getLocation().add(0, 1, 0), 12, 0.3, 0.5, 0.3, 0.2);
        p.sendActionBar(Component.text("Umbral Hunger x" + count, NamedTextColor.LIGHT_PURPLE));
    }

    // ---------------- Offhand abilities ----------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        // The item that was in the main hand is moving to the offhand.
        if (!isFang(e.getOffHandItem())) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (p.isSneaking()) riftStep(p);
        else eclipsePull(p);
    }

    private long remaining(Map<UUID, Long> map, UUID id, long cooldown) {
        long left = map.getOrDefault(id, 0L) + cooldown - System.currentTimeMillis();
        return Math.max(0, left);
    }

    private void riftStep(Player p) {
        long left = remaining(riftCooldown, p.getUniqueId(), RIFT_COOLDOWN_MS);
        if (left > 0) {
            p.sendActionBar(Component.text("Rift Step: " + (left / 1000 + 1) + "s", NamedTextColor.RED));
            return;
        }
        Location start = p.getLocation();
        Vector dir = start.getDirection().setY(0);
        if (dir.lengthSquared() < 1.0E-4) return;
        dir.normalize();

        Location last = start.clone();
        for (double d = 0.5; d <= RIFT_DISTANCE; d += 0.5) {
            Location t = start.clone().add(dir.clone().multiply(d));
            if (!t.getBlock().isPassable() || !t.clone().add(0, 1, 0).getBlock().isPassable()) break;
            last = t;
            start.getWorld().spawnParticle(Particle.REVERSE_PORTAL, t.clone().add(0, 1, 0), 6, 0.2, 0.4, 0.2, 0.05);
        }
        if (last.distanceSquared(start) < 0.25) {
            p.sendActionBar(Component.text("Rift Step: blocked", NamedTextColor.RED));
            return;
        }

        riftCooldown.put(p.getUniqueId(), System.currentTimeMillis());
        final Location origin = start.clone().add(0, 1, 0);
        p.teleport(last);
        p.getWorld().playSound(last, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.7f);

        // Afterimage: slows enemies near the starting point for 2 seconds.
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks >= 40) { cancel(); return; }
                origin.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, origin, 8, 0.3, 0.6, 0.3, 0.01);
                for (Entity en : origin.getWorld().getNearbyEntities(origin, 2.5, 2.5, 2.5)) {
                    if (en instanceof LivingEntity le && !(en instanceof ArmorStand) && !en.equals(p)) {
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1));
                    }
                }
                ticks += 5;
            }
        }.runTaskTimer(this, 0L, 5L);
    }

    private void eclipsePull(Player p) {
        long left = remaining(pullCooldown, p.getUniqueId(), PULL_COOLDOWN_MS);
        if (left > 0) {
            p.sendActionBar(Component.text("Eclipse Pull: " + (left / 1000 + 1) + "s", NamedTextColor.RED));
            return;
        }
        pullCooldown.put(p.getUniqueId(), System.currentTimeMillis());

        Location center = p.getLocation();
        for (Entity en : p.getNearbyEntities(PULL_RADIUS, PULL_RADIUS, PULL_RADIUS)) {
            if (!(en instanceof LivingEntity le) || en instanceof ArmorStand) continue;
            Vector v = center.toVector().subtract(le.getLocation().toVector());
            if (v.lengthSquared() < 1.0E-4) continue;
            v.normalize().multiply(1.1).setY(0.3);
            le.setVelocity(v);
            le.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0));
        }
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 0));
        p.getWorld().spawnParticle(Particle.SQUID_INK, center.clone().add(0, 1, 0), 60, PULL_RADIUS / 3, 0.6, PULL_RADIUS / 3, 0.05);
        p.getWorld().playSound(center, Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.6f);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        stacks.remove(id);
        lastHit.remove(id);
    }
}
