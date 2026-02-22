package c.cris.CrisStealCore.effects;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;

public class EffectsManager {

    private static final Map<String, Sound> SOUND_MAP = new HashMap<>();
    private static final Map<String, Particle> PARTICLE_MAP = new HashMap<>();

    static {
        // Initialize sound mappings
        for (Sound sound : Sound.values()) {
            SOUND_MAP.put(sound.name().toLowerCase().replace("_", "-"), sound);
        }

        // Initialize particle mappings
        for (Particle particle : Particle.values()) {
            PARTICLE_MAP.put(particle.name().toLowerCase().replace("_", "-"), particle);
        }
    }

    public static void playSound(Player player, String soundName, float volume, float pitch) {
        if (soundName == null || soundName.isEmpty()) return;
        
        Sound sound = SOUND_MAP.get(soundName.toLowerCase().replace("_", "-"));
        if (sound == null) {
            // Try direct sound name
            try {
                sound = Sound.valueOf(soundName.toUpperCase());
            } catch (IllegalArgumentException e) {
                return; // Sound not found
            }
        }
        
        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    public static void playSound(Player player, String soundName) {
        playSound(player, soundName, 1.0f, 1.0f);
    }

    public static void playParticle(Player player, String particleName, int count, double offsetX, double offsetY, double offsetZ, double speed) {
        if (particleName == null || particleName.isEmpty()) return;
        
        Particle particle = PARTICLE_MAP.get(particleName.toLowerCase().replace("_", "-"));
        if (particle == null) {
            // Try direct particle name
            try {
                particle = Particle.valueOf(particleName.toUpperCase());
            } catch (IllegalArgumentException e) {
                return; // Particle not found
            }
        }
        
        Location loc = player.getLocation().add(0, 1, 0); // Play at eye level
        player.getWorld().spawnParticle(particle, loc, count, offsetX, offsetY, offsetZ, speed);
    }

    public static void playParticle(Player player, String particleName) {
        playParticle(player, particleName, 20, 0.5, 0.5, 0.5, 0.1);
    }

    // Predefined effect combinations
    public static void playMagicEffect(Player player) {
        playSound(player, "ENTITY_ENDERMAN_TELEPORT", 0.5f, 1.5f);
        playParticle(player, "PORTAL", 30, 1.0, 1.0, 1.0, 0.1);
        playParticle(player, "ENCHANT", 20, 0.5, 0.5, 0.5, 0.1);
    }

    public static void playVillagerHappyEffect(Player player) {
        playSound(player, "ENTITY_VILLAGER_YES", 1.0f, 1.2f);
        playParticle(player, "VILLAGER_HAPPY", 15, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "HEART", 10, 0.3, 0.3, 0.3, 0.1);
    }

    public static void playVillagerAngryEffect(Player player) {
        playSound(player, "ENTITY_VILLAGER_NO", 1.0f, 0.8f);
        playParticle(player, "VILLAGER_ANGRY", 15, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "SMOKE_NORMAL", 20, 0.3, 0.3, 0.3, 0.1);
    }

    public static void playWitchEffect(Player player) {
        playSound(player, "ENTITY_WITCH_AMBIENT", 0.8f, 1.0f);
        playParticle(player, "WITCH", 20, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "SPELL_WITCH", 15, 0.3, 0.3, 0.3, 0.1);
        playParticle(player, "SMOKE_LARGE", 10, 0.2, 0.2, 0.2, 0.1);
    }

    public static void playSlimeEffect(Player player) {
        playSound(player, "ENTITY_SLIME_JUMP", 1.0f, 1.5f);
        playParticle(player, "SLIME", 25, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "SPLASH", 15, 0.3, 0.3, 0.3, 0.1);
    }

    public static void playHeartsEffect(Player player) {
        playSound(player, "ENTITY_PLAYER_LEVELUP", 0.8f, 1.2f);
        playParticle(player, "HEART", 20, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "VILLAGER_HAPPY", 10, 0.3, 0.3, 0.3, 0.1);
    }

    public static void playFlameEffect(Player player) {
        playSound(player, "BLOCK_FIRE_AMBIENT", 0.6f, 1.0f);
        playParticle(player, "FLAME", 30, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "LAVA", 15, 0.3, 0.3, 0.3, 0.1);
        playParticle(player, "SMOKE_NORMAL", 20, 0.2, 0.2, 0.2, 0.1);
    }

    public static void playExplosionEffect(Player player) {
        playSound(player, "ENTITY_GENERIC_EXPLODE", 0.5f, 1.0f);
        playParticle(player, "EXPLOSION_LARGE", 5, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "EXPLOSION_NORMAL", 20, 0.3, 0.3, 0.3, 0.1);
        playParticle(player, "SMOKE_LARGE", 15, 0.2, 0.2, 0.2, 0.1);
    }

    public static void playLightningEffect(Player player) {
        playSound(player, "ENTITY_LIGHTNING_BOLT_THUNDER", 0.3f, 1.0f);
        playParticle(player, "ELECTRIC_SPARK", 30, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "CRIT", 20, 0.3, 0.3, 0.3, 0.1);
    }

    public static void playWaterEffect(Player player) {
        playSound(player, "BLOCK_WATER_AMBIENT", 0.8f, 1.0f);
        playParticle(player, "WATER_SPLASH", 25, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "BUBBLE_POP", 20, 0.3, 0.3, 0.3, 0.1);
    }

    public static void playIceEffect(Player player) {
        playSound(player, "BLOCK_GLASS_BREAK", 0.6f, 1.2f);
        playParticle(player, "SNOWFLAKE", 30, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "ITEM_SNOWBALL", 20, 0.3, 0.3, 0.3, 0.1);
    }

    public static void playPoisonEffect(Player player) {
        playSound(player, "ENTITY_SPIDER_AMBIENT", 0.7f, 1.0f);
        playParticle(player, "SPELL_MOB", 25, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "SMOKE_NORMAL", 15, 0.3, 0.3, 0.3, 0.1);
    }

    public static void playHealEffect(Player player) {
        playSound(player, "ENTITY_EXPERIENCE_ORB_PICKUP", 0.8f, 1.5f);
        playParticle(player, "HEART", 15, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "VILLAGER_HAPPY", 10, 0.3, 0.3, 0.3, 0.1);
        playParticle(player, "ENCHANT", 20, 0.2, 0.2, 0.2, 0.1);
    }

    public static void playDeniedEffect(Player player) {
        playSound(player, "ENTITY_VILLAGER_NO", 1.0f, 0.8f);
        playParticle(player, "VILLAGER_ANGRY", 15, 0.5, 0.5, 0.5, 0.1);
        playParticle(player, "SMOKE_NORMAL", 20, 0.3, 0.3, 0.3, 0.1);
    }

    public static void playCooldownEffect(Player player) {
        playSound(player, "BLOCK_NOTE_BLOCK_BASS", 0.5f, 0.5f);
        playParticle(player, "SMOKE_NORMAL", 10, 0.3, 0.3, 0.3, 0.1);
    }

    // Animated effects
    public static void playSpiralEffect(Player player, String particleName, int duration) {
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks >= duration) {
                    cancel();
                    return;
                }
                
                double angle = (ticks * 0.3) % (2 * Math.PI);
                double radius = 1.0;
                double x = Math.cos(angle) * radius;
                double z = Math.sin(angle) * radius;
                
                Location loc = player.getLocation().add(x, 1 + (ticks * 0.05), z);
                player.getWorld().spawnParticle(Particle.valueOf(particleName.toUpperCase()), loc, 1, 0, 0, 0, 0);
                
                ticks++;
            }
        }.runTaskTimer(org.bukkit.Bukkit.getPluginManager().getPlugin("CrisSMPCore"), 0L, 1L);
    }

    public static void playCircleEffect(Player player, String particleName, int count) {
        for (int i = 0; i < count; i++) {
            double angle = (2 * Math.PI * i) / count;
            double radius = 1.5;
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            
            Location loc = player.getLocation().add(x, 1, z);
            player.getWorld().spawnParticle(Particle.valueOf(particleName.toUpperCase()), loc, 1, 0, 0, 0, 0);
        }
    }
}
