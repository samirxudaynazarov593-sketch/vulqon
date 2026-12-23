package uz.volcanowarp;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.bukkit.Particle;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public class VolcanoWarpEvent extends JavaPlugin implements Listener {
    private NamespacedKey rockKey;
    private final Random random = new Random();
    private final List<UUID> activeRocks = new ArrayList<UUID>();
    private boolean erupting = false;
    private int scheduleTaskId = -1;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        rockKey = new NamespacedKey(this, "volcano_rock");
        Bukkit.getPluginManager().registerEvents(this, this);
        startAutomaticSchedule();
        getLogger().info("VolcanoWarpEvent enabled for Minecraft 1.16.5.");
    }

    @Override
    public void onDisable() {
        if (scheduleTaskId != -1) Bukkit.getScheduler().cancelTask(scheduleTaskId);
        activeRocks.clear();
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    private void message(CommandSender sender, String key) {
        sender.sendMessage(color(getConfig().getString("messages." + key, "")));
    }

    private Location getCrater() {
        if (!getConfig().getBoolean("crater.set", false)) return null;
        String worldName = getConfig().getString("crater.world", "world");
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        return new Location(world,
                getConfig().getDouble("crater.x"),
                getConfig().getDouble("crater.y"),
                getConfig().getDouble("crater.z"),
                (float) getConfig().getDouble("crater.yaw"),
                (float) getConfig().getDouble("crater.pitch"));
    }

    private void startAutomaticSchedule() {
        if (scheduleTaskId != -1) Bukkit.getScheduler().cancelTask(scheduleTaskId);
        if (!getConfig().getBoolean("schedule.enabled", true)) return;
        long minutes = Math.max(1L, getConfig().getLong("schedule.interval-minutes", 120L));
        long ticks = minutes * 60L * 20L;
        scheduleTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(this, new Runnable() {
            @Override public void run() { startEruption(Bukkit.getConsoleSender()); }
        }, ticks, ticks);
    }

    private boolean startEruption(CommandSender sender) {
        Location crater = getCrater();
        if (crater == null) {
            message(sender, "no-crater");
            return false;
        }
        if (erupting) {
            message(sender, "already-running");
            return false;
        }

        erupting = true;
        String startMessage = color(getConfig().getString("messages.start", "&6Vulqon otilmoqda!"));
        Bukkit.broadcastMessage(startMessage);

        final int durationTicks = Math.max(1, getConfig().getInt("eruption.duration-seconds", 45)) * 20;
        final int launchInterval = Math.max(1, getConfig().getInt("eruption.launch-interval-ticks", 5));

        new BukkitRunnable() {
            int elapsed = 0;
            @Override public void run() {
                if (elapsed >= durationTicks) {
                    erupting = false;
                    activeRocks.clear();
                    Bukkit.broadcastMessage(color(getConfig().getString("messages.end", "&aVulqon yakunlandi.")));
                    cancel();
                    return;
                }
                Location currentCrater = getCrater();
                if (currentCrater != null) launchRock(currentCrater);
                elapsed += launchInterval;
            }
        }.runTaskTimer(this, 0L, launchInterval);

        return true;
    }

    private void launchRock(Location origin) {
        World world = origin.getWorld();
        if (world == null) return;

        double minH = getConfig().getDouble("eruption.horizontal-speed-min", 0.35);
        double maxH = getConfig().getDouble("eruption.horizontal-speed-max", 1.15);
        double minV = getConfig().getDouble("eruption.vertical-speed-min", 0.65);
        double maxV = getConfig().getDouble("eruption.vertical-speed-max", 1.65);

        double angle = random.nextDouble() * Math.PI * 2.0;
        double horizontal = minH + random.nextDouble() * Math.max(0.0, maxH - minH);
        double vertical = minV + random.nextDouble() * Math.max(0.0, maxV - minV);
        Vector velocity = new Vector(Math.cos(angle) * horizontal, vertical,
                Math.sin(angle) * horizontal);

        Location spawn = origin.clone().add(0.0, 1.0, 0.0);
        Snowball ball = world.spawn(spawn, Snowball.class);
        ItemStack customItem = new ItemStack(Material.SNOWBALL);
        ItemMeta meta = customItem.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(1001);
            customItem.setItemMeta(meta);
        }
        ball.setItem(customItem);
        ball.getPersistentDataContainer().set(rockKey, PersistentDataType.BYTE, (byte) 1);
        ball.setVelocity(velocity);
        activeRocks.add(ball.getUniqueId());
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        Entity projectile = event.getEntity();
        if (!(projectile instanceof Snowball)) return;
        Snowball ball = (Snowball) projectile;
        Byte tagged = ball.getPersistentDataContainer().get(rockKey, PersistentDataType.BYTE);
        if (tagged == null || tagged.byteValue() != (byte) 1) return;

        Location impact = ball.getLocation().clone();
        World world = impact.getWorld();
        if (world != null) {
            world.spawnParticle(Particle.EXPLOSION_NORMAL, impact, 1, 0.15, 0.15, 0.15, 0.0);
            world.spawnParticle(Particle.LAVA, impact, getConfig().getInt("eruption.impact-particle-count", 18),
                    0.35, 0.25, 0.35, 0.05);
            world.playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.8f);
        }

        Entity hit = event.getHitEntity();
        if (hit instanceof LivingEntity) {
            LivingEntity living = (LivingEntity) hit;
            double damage = getConfig().getDouble("eruption.damage", 6.0);
            living.damage(Math.max(0.0, damage), ball);
            living.setFireTicks(Math.max(living.getFireTicks(),
                    getConfig().getInt("eruption.fire-ticks", 80)));
        }

        dropLoot(impact);
        activeRocks.remove(ball.getUniqueId());
        ball.remove();
    }

    private void dropLoot(Location location) {
        List<?> entries = getConfig().getList("loot");
        if (entries == null || entries.isEmpty() || location.getWorld() == null) return;

        int totalWeight = 0;
        List<LootEntry> loot = new ArrayList<LootEntry>();
        for (Object object : entries) {
            if (!(object instanceof java.util.Map)) continue;
            java.util.Map<?, ?> map = (java.util.Map<?, ?>) object;
            Object materialValue = map.get("material");
            if (materialValue == null) continue;
            Material material = Material.matchMaterial(String.valueOf(materialValue));
            if (material == null || material == Material.AIR) continue;
            int weight = number(map.get("weight"), 1);
            if (weight <= 0) continue;
            int min = Math.max(1, number(map.get("min-amount"), 1));
            int max = Math.max(min, number(map.get("max-amount"), min));
            loot.add(new LootEntry(material, min, max, weight));
            totalWeight += weight;
        }
        if (totalWeight <= 0) return;

        int roll = random.nextInt(totalWeight);
        LootEntry selected = null;
        for (LootEntry entry : loot) {
            roll -= entry.weight;
            if (roll < 0) { selected = entry; break; }
        }
        if (selected == null) return;

        int amount = selected.min + random.nextInt(selected.max - selected.min + 1);
        ItemStack stack = new ItemStack(selected.material, amount);
        org.bukkit.entity.Item dropped = location.getWorld().dropItemNaturally(location, stack);
        dropped.setInvulnerable(true);
        dropped.setFireTicks(0);
        long protectionTicks = Math.max(1L, getConfig().getLong("eruption.item-fireproof-seconds", 10L)) * 20L;
        new BukkitRunnable() {
            @Override public void run() {
                if (!dropped.isDead() && dropped.isValid()) dropped.setInvulnerable(false);
            }
        }.runTaskLater(this, protectionTicks);
    }

    private int number(Object value, int fallback) {
        if (value instanceof Number) return ((Number) value).intValue();
        try { return Integer.parseInt(String.valueOf(value)); }
        catch (Exception ignored) { return fallback; }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("volcano.admin")) {
            sender.sendMessage(color("&cSizda bu buyruq uchun ruxsat yo'q."));
            return true;
        }

        if (command.getName().equalsIgnoreCase("vulqonset")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(color("&cBu buyruqni o'yinchi bajarishi kerak."));
                return true;
            }
            Player player = (Player) sender;
            Location loc = player.getLocation();
            getConfig().set("crater.world", loc.getWorld().getName());
            getConfig().set("crater.x", loc.getX());
            getConfig().set("crater.y", loc.getY());
            getConfig().set("crater.z", loc.getZ());
            getConfig().set("crater.yaw", loc.getYaw());
            getConfig().set("crater.pitch", loc.getPitch());
            getConfig().set("crater.set", true);
            saveConfig();
            sender.sendMessage(color(getConfig().getString("messages.set")
                    .replace("%world%", loc.getWorld().getName())
                    .replace("%x%", String.valueOf(loc.getBlockX()))
                    .replace("%y%", String.valueOf(loc.getBlockY()))
                    .replace("%z%", String.valueOf(loc.getBlockZ()))));
            return true;
        }

        if (command.getName().equalsIgnoreCase("vulqonstart")) {
            if (startEruption(sender)) message(sender, "started");
            return true;
        }

        if (command.getName().equalsIgnoreCase("vulqonreload")) {
            reloadConfig();
            startAutomaticSchedule();
            message(sender, "reloaded");
            return true;
        }
        return false;
    }

    private static class LootEntry {
        final Material material;
        final int min, max, weight;
        LootEntry(Material material, int min, int max, int weight) {
            this.material = material; this.min = min; this.max = max; this.weight = weight;
        }
    }
}
