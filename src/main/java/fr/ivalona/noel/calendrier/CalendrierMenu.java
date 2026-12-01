package fr.ivalona.noel.calendrier;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Menu du calendrier ouvert par un joueur. */
public final class CalendrierMenu implements InventoryHolder {

    private final UUID joueur;
    private Inventory inventaire;
    final Map<Integer, Integer> slotVersJour = new HashMap<>();
    final Map<Integer, List<String>> slotVersActions = new HashMap<>();

    CalendrierMenu(UUID joueur) {
        this.joueur = joueur;
    }

    void setInventaire(Inventory inventaire) {
        this.inventaire = inventaire;
    }

    public UUID getJoueur() {
        return joueur;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventaire;
    }
}
