package c.cris.CrisStealCore.items;

import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import c.cris.CrisStealCore.Main;

import java.util.*;

public class PassiveActionsManager {

    private final Main plugin;
    private final ItemsManager itemsManager;
    private final Map<UUID, Map<String, AppliedPassive>> activePassives = new HashMap<>();
    private BukkitTask task;

    public PassiveActionsManager(Main plugin, ItemsManager itemsManager) {
        this.plugin = plugin;
        this.itemsManager = itemsManager;
        startTask();
    }

    private void startTask() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                updatePlayerPassives(player);
            }
        }, 0L, 20L); // Check every second
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
        }
        // Remove all active passives
        for (Player player : Bukkit.getOnlinePlayers()) {
            removeAllPassives(player);
        }
        activePassives.clear();
    }

    private void updatePlayerPassives(Player player) {
        UUID uuid = player.getUniqueId();
        Map<String, AppliedPassive> currentPassives = activePassives.computeIfAbsent(uuid, k -> new HashMap<>());
        
        // Find all items with passive actions
        Map<String, ItemsManager.CustomItem.PassiveConfig> itemsToApply = new HashMap<>();
        
        // Check main hand
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (mainHand != null && !mainHand.getType().isAir()) {
            String itemId = itemsManager.getItemId(mainHand);
            if (itemId != null) {
                ItemsManager.CustomItem ci = itemsManager.getItem(itemId);
                if (ci != null && ci.passiveActions != null) {
                    if (shouldApplyPassive(ci.passiveActions.when, true, false, false, false, false, false)) {
                        itemsToApply.put(itemId, ci.passiveActions);
                    }
                }
            }
        }
        
        // Check off hand
        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (offHand != null && !offHand.getType().isAir()) {
            String itemId = itemsManager.getItemId(offHand);
            if (itemId != null) {
                ItemsManager.CustomItem ci = itemsManager.getItem(itemId);
                if (ci != null && ci.passiveActions != null) {
                    if (shouldApplyPassive(ci.passiveActions.when, false, true, false, false, false, false)) {
                        itemsToApply.put(itemId, ci.passiveActions);
                    }
                }
            }
        }
        
        // Check armor slots
        ItemStack helmet = player.getInventory().getHelmet();
        if (helmet != null && !helmet.getType().isAir()) {
            String itemId = itemsManager.getItemId(helmet);
            if (itemId != null) {
                ItemsManager.CustomItem ci = itemsManager.getItem(itemId);
                if (ci != null && ci.passiveActions != null) {
                    if (shouldApplyPassive(ci.passiveActions.when, false, false, true, false, false, false)) {
                        itemsToApply.put(itemId, ci.passiveActions);
                    }
                }
            }
        }
        
        ItemStack chestplate = player.getInventory().getChestplate();
        if (chestplate != null && !chestplate.getType().isAir()) {
            String itemId = itemsManager.getItemId(chestplate);
            if (itemId != null) {
                ItemsManager.CustomItem ci = itemsManager.getItem(itemId);
                if (ci != null && ci.passiveActions != null) {
                    if (shouldApplyPassive(ci.passiveActions.when, false, false, false, true, false, false)) {
                        itemsToApply.put(itemId, ci.passiveActions);
                    }
                }
            }
        }
        
        ItemStack leggings = player.getInventory().getLeggings();
        if (leggings != null && !leggings.getType().isAir()) {
            String itemId = itemsManager.getItemId(leggings);
            if (itemId != null) {
                ItemsManager.CustomItem ci = itemsManager.getItem(itemId);
                if (ci != null && ci.passiveActions != null) {
                    if (shouldApplyPassive(ci.passiveActions.when, false, false, false, false, true, false)) {
                        itemsToApply.put(itemId, ci.passiveActions);
                    }
                }
            }
        }
        
        ItemStack boots = player.getInventory().getBoots();
        if (boots != null && !boots.getType().isAir()) {
            String itemId = itemsManager.getItemId(boots);
            if (itemId != null) {
                ItemsManager.CustomItem ci = itemsManager.getItem(itemId);
                if (ci != null && ci.passiveActions != null) {
                    if (shouldApplyPassive(ci.passiveActions.when, false, false, false, false, false, true)) {
                        itemsToApply.put(itemId, ci.passiveActions);
                    }
                }
            }
        }
        
        // Check inventory
        boolean checkInventory = false;
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && !item.getType().isAir()) {
                String itemId = itemsManager.getItemId(item);
                if (itemId != null) {
                    ItemsManager.CustomItem ci = itemsManager.getItem(itemId);
                    if (ci != null && ci.passiveActions != null && ci.passiveActions.when.equals("INVENTORY")) {
                        if (!checkInventory) {
                            itemsToApply.put(itemId, ci.passiveActions);
                            checkInventory = true;
                        }
                    }
                }
            }
        }
        
        // Remove passives that are no longer active
        Set<String> toRemove = new HashSet<>();
        for (String itemId : currentPassives.keySet()) {
            if (!itemsToApply.containsKey(itemId)) {
                toRemove.add(itemId);
            }
        }
        
        for (String itemId : toRemove) {
            AppliedPassive applied = currentPassives.remove(itemId);
            if (applied != null) {
                removePassive(player, applied);
            }
        }
        
        // Add new passives
        for (Map.Entry<String, ItemsManager.CustomItem.PassiveConfig> entry : itemsToApply.entrySet()) {
            String itemId = entry.getKey();
            ItemsManager.CustomItem.PassiveConfig passiveConfig = entry.getValue();
            
            if (!currentPassives.containsKey(itemId)) {
                AppliedPassive applied = applyPassive(player, passiveConfig);
                if (applied != null) {
                    currentPassives.put(itemId, applied);
                }
            }
        }
    }

    private boolean shouldApplyPassive(String when, boolean inMainHand, boolean inOffHand, 
                                       boolean inHelmet, boolean inChestplate, boolean inLeggings, boolean inBoots) {
        if (when == null) return false;
        switch (when.toUpperCase()) {
            case "HAND":
                return inMainHand;
            case "OFF_HAND":
                return inOffHand;
            case "ALL_HANDS":
                return inMainHand || inOffHand;
            case "HEAD":
                return inHelmet;
            case "CHESTPLATE":
                return inChestplate;
            case "LEGGINGS":
                return inLeggings;
            case "BOOTS":
                return inBoots;
            case "INVENTORY":
                return true; // Handled separately
            default:
                return false;
        }
    }

    private AppliedPassive applyPassive(Player player, ItemsManager.CustomItem.PassiveConfig passiveConfig) {
        if (passiveConfig == null || passiveConfig.effects == null || passiveConfig.effects.isEmpty()) {
            return null;
        }

        AppliedPassive applied = new AppliedPassive();
        
        for (ItemsManager.CustomItem.PassiveEffect effect : passiveConfig.effects) {
            switch (effect.type.toUpperCase()) {
                case "INCREASE_STRENGTH":
                    applyStrengthBoost(player, effect.value, applied);
                    break;
                case "INCREASE_HEARTS":
                    applyHeartsBoost(player, (int) effect.value, applied);
                    break;
                case "BOOST_SPEED":
                    applySpeedBoost(player, effect.value, applied);
                    break;
                case "INCREASE_ATTACK_DAMAGE":
                    applyAttackDamageBoost(player, effect.value, applied);
                    break;
                case "INCREASE_ARMOR":
                    applyArmorBoost(player, effect.value, applied);
                    break;
                case "INCREASE_LUCK":
                    applyLuckBoost(player, effect.value, applied);
                    break;
                case "REGENERATION":
                    applyRegeneration(player, (int) effect.value, applied);
                    break;
                case "FIRE_RESISTANCE":
                    applyFireResistance(player, (int) effect.value, applied);
                    break;
                case "WATER_BREATHING":
                    applyWaterBreathing(player, (int) effect.value, applied);
                    break;
                case "NIGHT_VISION":
                    applyNightVision(player, (int) effect.value, applied);
                    break;
                case "JUMP_BOOST":
                    applyJumpBoost(player, (int) effect.value, applied);
                    break;
                case "HASTE":
                    applyHaste(player, (int) effect.value, applied);
                    break;
                case "RESISTANCE":
                    applyResistance(player, (int) effect.value, applied);
                    break;
            }
        }
        
        return applied;
    }

    private void removePassive(Player player, AppliedPassive applied) {
        if (applied == null) return;
        
        // Remove attribute modifiers
        for (AppliedModifier appliedMod : applied.attributeModifiers) {
            var instance = player.getAttribute(appliedMod.attribute);
            if (instance != null) {
                instance.removeModifier(appliedMod.modifier);
            }
        }
        
        // Remove potion effects
        for (PotionEffect effect : applied.potionEffects) {
            player.removePotionEffect(effect.getType());
        }
        
        // Remove extra hearts
        if (applied.heartsAdded > 0) {
            plugin.getPlayerDataManager().addExtraHearts(player.getUniqueId(), -applied.heartsAdded);
        }
    }

    private void applyStrengthBoost(Player player, double value, AppliedPassive applied) {
        var instance = player.getAttribute(Attribute.ATTACK_DAMAGE);
        if (instance != null) {
            AttributeModifier modifier = new AttributeModifier(
                UUID.randomUUID(),
                "passive_strength_boost",
                value,
                AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlot.HAND
            );
            instance.addModifier(modifier);
            applied.attributeModifiers.add(new AppliedModifier(Attribute.ATTACK_DAMAGE, modifier));
        }
    }

    private void applyHeartsBoost(Player player, int hearts, AppliedPassive applied) {
        plugin.getPlayerDataManager().addExtraHearts(player.getUniqueId(), hearts);
        applied.heartsAdded += hearts;
    }

    private void applySpeedBoost(Player player, double multiplier, AppliedPassive applied) {
        var instance = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (instance != null) {
            // Speed boost is applied as a multiplier on the base value
            double baseValue = instance.getBaseValue();
            double boost = baseValue * (multiplier - 1.0);
            AttributeModifier modifier = new AttributeModifier(
                UUID.randomUUID(),
                "passive_speed_boost",
                boost,
                AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlot.HAND
            );
            instance.addModifier(modifier);
            applied.attributeModifiers.add(new AppliedModifier(Attribute.MOVEMENT_SPEED, modifier));
        }
    }

    private void applyAttackDamageBoost(Player player, double value, AppliedPassive applied) {
        var instance = player.getAttribute(Attribute.ATTACK_DAMAGE);
        if (instance != null) {
            AttributeModifier modifier = new AttributeModifier(
                UUID.randomUUID(),
                "passive_attack_damage_boost",
                value,
                AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlot.HAND
            );
            instance.addModifier(modifier);
            applied.attributeModifiers.add(new AppliedModifier(Attribute.ATTACK_DAMAGE, modifier));
        }
    }

    private void applyArmorBoost(Player player, double value, AppliedPassive applied) {
        var instance = player.getAttribute(Attribute.ARMOR);
        if (instance != null) {
            AttributeModifier modifier = new AttributeModifier(
                UUID.randomUUID(),
                "passive_armor_boost",
                value,
                AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlot.HAND
            );
            instance.addModifier(modifier);
            applied.attributeModifiers.add(new AppliedModifier(Attribute.ARMOR, modifier));
        }
    }

    private void applyLuckBoost(Player player, double value, AppliedPassive applied) {
        var instance = player.getAttribute(Attribute.LUCK);
        if (instance != null) {
            AttributeModifier modifier = new AttributeModifier(
                UUID.randomUUID(),
                "passive_luck_boost",
                value,
                AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlot.HAND
            );
            instance.addModifier(modifier);
            applied.attributeModifiers.add(new AppliedModifier(Attribute.LUCK, modifier));
        }
    }

    private void applyRegeneration(Player player, int amplifier, AppliedPassive applied) {
        PotionEffect effect = new PotionEffect(PotionEffectType.REGENERATION, Integer.MAX_VALUE, amplifier - 1, false, false, false);
        player.addPotionEffect(effect);
        applied.potionEffects.add(effect);
    }

    private void applyFireResistance(Player player, int amplifier, AppliedPassive applied) {
        PotionEffect effect = new PotionEffect(PotionEffectType.FIRE_RESISTANCE, Integer.MAX_VALUE, amplifier - 1, false, false, false);
        player.addPotionEffect(effect);
        applied.potionEffects.add(effect);
    }

    private void applyWaterBreathing(Player player, int amplifier, AppliedPassive applied) {
        PotionEffect effect = new PotionEffect(PotionEffectType.WATER_BREATHING, Integer.MAX_VALUE, amplifier - 1, false, false, false);
        player.addPotionEffect(effect);
        applied.potionEffects.add(effect);
    }

    private void applyNightVision(Player player, int amplifier, AppliedPassive applied) {
        PotionEffect effect = new PotionEffect(PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, amplifier - 1, false, false, false);
        player.addPotionEffect(effect);
        applied.potionEffects.add(effect);
    }

    private void applyJumpBoost(Player player, int amplifier, AppliedPassive applied) {
        PotionEffect effect = new PotionEffect(PotionEffectType.JUMP_BOOST, Integer.MAX_VALUE, amplifier - 1, false, false, false);
        player.addPotionEffect(effect);
        applied.potionEffects.add(effect);
    }

    private void applyHaste(Player player, int amplifier, AppliedPassive applied) {
        PotionEffect effect = new PotionEffect(PotionEffectType.HASTE, Integer.MAX_VALUE, amplifier - 1, false, false, false);
        player.addPotionEffect(effect);
        applied.potionEffects.add(effect);
    }

    private void applyResistance(Player player, int amplifier, AppliedPassive applied) {
        PotionEffect effect = new PotionEffect(PotionEffectType.RESISTANCE, Integer.MAX_VALUE, amplifier - 1, false, false, false);
        player.addPotionEffect(effect);
        applied.potionEffects.add(effect);
    }

    private void removeAllPassives(Player player) {
        Map<String, AppliedPassive> passives = activePassives.remove(player.getUniqueId());
        if (passives != null) {
            for (AppliedPassive applied : passives.values()) {
                removePassive(player, applied);
            }
        }
    }

    public void onPlayerQuit(Player player) {
        removeAllPassives(player);
    }

    public void normalizePlayerStats(Player player) {
        removeAllPassives(player);
    }

    private static class AppliedPassive {
        final List<AppliedModifier> attributeModifiers = new ArrayList<>();
        final List<PotionEffect> potionEffects = new ArrayList<>();
        int heartsAdded = 0;
    }
    
    private static class AppliedModifier {
        final Attribute attribute;
        final AttributeModifier modifier;
        
        AppliedModifier(Attribute attribute, AttributeModifier modifier) {
            this.attribute = attribute;
            this.modifier = modifier;
        }
    }
}

