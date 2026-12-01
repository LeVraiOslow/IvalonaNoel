package fr.ivalona.noel.tetes;

import fr.ivalona.noel.IvalonaNoel;
import fr.ivalona.noel.util.Actions;
import fr.ivalona.noel.util.Items;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Têtes cadeaux posées dans le monde (stockées dans tetes.yml).
 */
public final class TetesManager {

    private final IvalonaNoel plugin;
    private final NamespacedKey cleItem;
    private final File fichier;
    private YamlConfiguration yml;

    private final Map<Integer, Location> tetes = new LinkedHashMap<>();
    private final Map<String, Integer> parPosition = new HashMap<>();

    public TetesManager(IvalonaNoel plugin) {
        this.plugin = plugin;
        this.cleItem = new NamespacedKey(plugin, "tete_cadeau");
        this.fichier = new File(plugin.getDataFolder(), "tetes.yml");
        charger();
    }

    public void charger() {
        yml = YamlConfiguration.loadConfiguration(fichier);
        tetes.clear();
        parPosition.clear();
        ConfigurationSection s = yml.getConfigurationSection("tetes");
        if (s == null) return;
        for (String cle : s.getKeys(false)) {
            try {
                int id = Integer.parseInt(cle);
                String monde = s.getString(cle + ".monde");
                World w = monde != null ? Bukkit.getWorld(monde) : null;
                Location loc = new Location(w, s.getInt(cle + ".x"), s.getInt(cle + ".y"), s.getInt(cle + ".z"));
                tetes.put(id, loc);
                parPosition.put(cle(monde, loc.getBlockX(), loc.getBlockY(), loc.getBlockZ()), id);
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private void sauvegarder() {
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(fichier);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Impossible de sauvegarder tetes.yml", e);
        }
    }

    private static String cle(String monde, int x, int y, int z) {
        return monde + ";" + x + ";" + y + ";" + z;
    }

    private static String cle(Block b) {
        return cle(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
    }

    // ------------------------------------------------------------------ Item

    private ConfigurationSection config() {
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("tetes");
        return c != null ? c : plugin.getConfig().createSection("tetes");
    }

    public ItemStack creerItem(int quantite) {
        ItemStack item = Items.depuisConfig(config().getConfigurationSection("item"), Collections.emptyMap(), null);
        item.setAmount(Math.max(1, Math.min(64, quantite)));
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(cleItem, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean estItemCadeau(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(cleItem, PersistentDataType.BYTE);
    }

    // ------------------------------------------------------------------ Gestion

    public Integer idA(Block b) {
        return parPosition.get(cle(b));
    }

    public boolean estProtegee(Block b) {
        return parPosition.containsKey(cle(b));
    }

    public int ajouter(Block b) {
        int id = yml.getInt("prochain-id", 1);
        while (tetes.containsKey(id)) id++;
        yml.set("prochain-id", id + 1);
        String chemin = "tetes." + id;
        yml.set(chemin + ".monde", b.getWorld().getName());
        yml.set(chemin + ".x", b.getX());
        yml.set(chemin + ".y", b.getY());
        yml.set(chemin + ".z", b.getZ());
        yml.set(chemin + ".recompenses", Collections.emptyList());
        sauvegarder();
        tetes.put(id, b.getLocation());
        parPosition.put(cle(b), id);
        return id;
    }

    /** Supprime la tête de la liste (ne casse pas le bloc). */
    public boolean supprimer(int id) {
        Location loc = tetes.remove(id);
        if (loc == null) return false;
        parPosition.values().removeIf(v -> v == id);
        yml.set("tetes." + id, null);
        sauvegarder();
        plugin.donnees().retirerTetePartout(id);
        plugin.donnees().sauvegarderAsync();
        return true;
    }

    public Map<Integer, Location> toutes() {
        return Collections.unmodifiableMap(tetes);
    }

    public int total() {
        return tetes.size();
    }

    public int trouvees(UUID joueur) {
        Set<Integer> ids = plugin.donnees().tetesTrouvees(joueur);
        ids.retainAll(tetes.keySet());
        return ids.size();
    }

    public String monde(int id) {
        return yml.getString("tetes." + id + ".monde", "?");
    }

    // ------------------------------------------------------------------ Clic joueur

    public void clic(Player joueur, int id) {
        UUID uuid = joueur.getUniqueId();
        int total = total();
        Set<Integer> deja = plugin.donnees().tetesTrouvees(uuid);

        if (deja.contains(id)) {
            int trouvees = trouvees(uuid);
            plugin.messages().envoyer(joueur, "tetes.deja-trouvee", vars(trouvees, total, id));
            Actions.son(joueur, config().getString("sons.deja-trouvee", ""));
            return;
        }

        plugin.donnees().ajouterTete(uuid, id);
        int trouvees = trouvees(uuid);
        Map<String, String> vars = vars(trouvees, total, id);

        // Récompense propre à cette tête (tetes.yml) sinon récompense commune (config.yml)
        List<String> propres = yml.getStringList("tetes." + id + ".recompenses");
        Actions.executer(joueur, propres.isEmpty() ? config().getStringList("recompense-par-tete") : propres, vars);

        if (trouvees >= total) {
            plugin.messages().envoyer(joueur, "tetes.trouvee-derniere", vars);
            if (!plugin.donnees().finaleRecue(uuid)) {
                plugin.donnees().marquerFinale(uuid);
                Actions.executer(joueur, config().getStringList("recompense-finale"), vars);
                plugin.messages().envoyer(joueur, "tetes.recompense-finale", vars);
                Actions.son(joueur, config().getString("sons.finale", ""));
            }
        } else {
            plugin.messages().envoyer(joueur, "tetes.trouvee", vars);
            Actions.son(joueur, config().getString("sons.trouvee", ""));
        }
        plugin.donnees().sauvegarderAsync();
    }

    public Map<String, String> vars(int trouvees, int total, int id) {
        Map<String, String> v = new HashMap<>();
        v.put("%trouvees%", String.valueOf(trouvees));
        v.put("%total%", String.valueOf(total));
        v.put("%restantes%", String.valueOf(Math.max(0, total - trouvees)));
        v.put("%id%", String.valueOf(id));
        return v;
    }
}
