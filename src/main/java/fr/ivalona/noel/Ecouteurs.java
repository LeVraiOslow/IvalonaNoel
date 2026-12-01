package fr.ivalona.noel;

import fr.ivalona.noel.calendrier.CalendrierMenu;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Map;

public final class Ecouteurs implements Listener {

    private final IvalonaNoel plugin;

    public Ecouteurs(IvalonaNoel plugin) {
        this.plugin = plugin;
    }

    // ================================================================ Calendrier

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClic(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof CalendrierMenu menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player joueur)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
        plugin.calendrier().clic(joueur, menu, e.getRawSlot(), e.getClick());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof CalendrierMenu) {
            e.setCancelled(true);
        }
    }

    // ================================================================ Têtes cadeaux

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPose(BlockPlaceEvent e) {
        if (!plugin.tetes().estItemCadeau(e.getItemInHand())) return;
        Player p = e.getPlayer();
        if (!p.hasPermission("ivalonanoel.admin")) {
            e.setCancelled(true);
            return;
        }
        int id = plugin.tetes().ajouter(e.getBlockPlaced());
        Map<String, String> vars = plugin.tetes().vars(0, plugin.tetes().total(), id);
        plugin.messages().envoyer(p, "admin.tete-posee", vars);
    }

    /** Pas de ignoreCancelled : les protections de spawn annulent souvent les interactions. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteraction(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        Integer id = plugin.tetes().idA(b);
        if (id == null) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        e.setUseItemInHand(Event.Result.DENY);
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!p.hasPermission("ivalonanoel.tetes")) {
            plugin.messages().envoyer(p, "general.pas-la-permission");
            return;
        }
        plugin.tetes().clic(p, id);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCasse(BlockBreakEvent e) {
        Integer id = plugin.tetes().idA(e.getBlock());
        if (id == null) return;
        Player p = e.getPlayer();
        if (!p.hasPermission("ivalonanoel.admin")) {
            e.setCancelled(true);
            return;
        }
        if (!p.isSneaking()) {
            e.setCancelled(true);
            plugin.messages().envoyer(p, "admin.casser-accroupi", Map.of("%id%", String.valueOf(id)));
            return;
        }
        if (e.isCancelled()) {
            e.setCancelled(false);
        }
        e.setDropItems(false);
        plugin.tetes().supprimer(id);
        plugin.messages().envoyer(p, "admin.tete-supprimee", Map.of("%id%", String.valueOf(id)));
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplosionEntite(EntityExplodeEvent e) {
        e.blockList().removeIf(plugin.tetes()::estProtegee);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplosionBloc(BlockExplodeEvent e) {
        e.blockList().removeIf(plugin.tetes()::estProtegee);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonPousse(BlockPistonExtendEvent e) {
        for (Block b : e.getBlocks()) {
            if (plugin.tetes().estProtegee(b)) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonTire(BlockPistonRetractEvent e) {
        for (Block b : e.getBlocks()) {
            if (plugin.tetes().estProtegee(b)) {
                e.setCancelled(true);
                return;
            }
        }
    }
}
