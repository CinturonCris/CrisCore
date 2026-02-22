package c.cris.CrisStealCore.security;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GUISecurityManager - Sistema de seguridad para prevenir duplication de items de GUI
 * 
 * Este sistema protege los items decorativos de las GUIs:
 * 1. Marca todos los items de GUI con metadata especial
 * 2. Detecta cuando un item de GUI sale del inventario de la GUI
 * 3. Elimina automáticamente items de GUI que aparezcan en el inventario del jugador
 * 4. NO cierra GUIs ni bloquea operaciones normales
 * 
 * La protección es PASIVA: permite clicks normales pero elimina items robados
 */
public class GUISecurityManager implements Listener {
    
    private final JavaPlugin plugin;
    private final NamespacedKey guiItemKey;
    
    // Mapa de sesiones activas para tracking básico
    private final Map<UUID, String> activeSessions;
    
    public GUISecurityManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.guiItemKey = new NamespacedKey(plugin, "gui_item_protected");
        this.activeSessions = new ConcurrentHashMap<>();
        
        // Registrar listeners
        Bukkit.getPluginManager().registerEvents(this, plugin);
        
        plugin.getLogger().info("GUISecurityManager initialized - Passive item protection active");
    }
    
    /**
     * Marca un item como protegido de GUI
     */
    public ItemStack markAsGUIItem(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return item;
        }
        
        ItemStack marked = item.clone();
        ItemMeta meta = marked.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(guiItemKey, PersistentDataType.BYTE, (byte) 1);
            marked.setItemMeta(meta);
        }
        
        return marked;
    }
    
    /**
     * Verifica si un item es un item protegido de GUI
     */
    public boolean isGUIItem(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }
        
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        
        return meta.getPersistentDataContainer().has(guiItemKey, PersistentDataType.BYTE);
    }
    
    /**
     * Registra que un jugador abrió una GUI (tracking opcional)
     */
    public void registerGUIOpen(Player player, String guiTitle, Inventory inventory) {
        activeSessions.put(player.getUniqueId(), guiTitle);
    }
    
    /**
     * Desregistra una GUI cuando se cierra
     */
    public void unregisterGUIClose(Player player) {
        activeSessions.remove(player.getUniqueId());
    }
    
    /**
     * Limpia items de GUI del inventario de un jugador
     */
    public void cleanupGUIItems(Player player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (isGUIItem(item)) {
                inv.setItem(i, null);
            }
        }
    }
    
    // ==================== LISTENERS DE PROTECCIÓN ====================
    
    /**
     * Previene que items de GUI sean clickeados en el inventario del jugador
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        
        ItemStack cursor = event.getCursor();
        ItemStack current = event.getCurrentItem();
        
        // Si el jugador tiene un item de GUI en el cursor y lo intenta mover
        if (isGUIItem(cursor)) {
            // Si está intentando ponerlo en su propio inventario, eliminarlo
            if (event.getClickedInventory() != null && 
                event.getClickedInventory().equals(player.getInventory())) {
                event.setCancelled(true);
                event.getView().setCursor(null);
                return;
            }
        }
        
        // Si hay un item de GUI en el slot clickeado y el jugador lo intenta tomar
        if (isGUIItem(current)) {
            Inventory clickedInv = event.getClickedInventory();
            // Si el item está en el inventario del jugador (no debería), eliminarlo
            if (clickedInv != null && clickedInv.equals(player.getInventory())) {
                event.setCancelled(true);
                event.setCurrentItem(null);
            }
        }
    }
    
    /**
     * Previene drag de items de GUI
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        
        ItemStack item = event.getOldCursor();
        if (isGUIItem(item)) {
            // Verificar si está intentando arrastrar a su inventario
            for (int slot : event.getRawSlots()) {
                if (slot >= event.getView().getTopInventory().getSize()) {
                    event.setCancelled(true);
                    event.getView().setCursor(null);
                    return;
                }
            }
        }
    }
    
    /**
     * Previene que items de GUI sean dropeados
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        ItemStack item = event.getItemDrop().getItemStack();
        if (isGUIItem(item)) {
            event.setCancelled(true);
            event.getItemDrop().remove();
        }
    }
    
    /**
     * Limpia items de GUI cuando se cierra un inventario
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            // Limpiar sesión
            unregisterGUIClose(player);
            
            // Limpiar cualquier item de GUI que haya quedado en el inventario del jugador
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                cleanupGUIItems(player);
            }, 1L);
        }
    }
    
    /**
     * Limpia sesiones cuando un jugador se desconecta
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        activeSessions.remove(player.getUniqueId());
        
        // Limpiar items de GUI antes de desconectar
        cleanupGUIItems(player);
    }
    
    public void shutdown() {
        activeSessions.clear();
        plugin.getLogger().info("GUISecurityManager shutdown complete");
    }
}

