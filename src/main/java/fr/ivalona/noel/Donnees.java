package fr.ivalona.noel;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Données des joueurs (donnees.yml) :
 * joueurs.<uuid>.calendrier.<annee> : [jours récupérés]
 * joueurs.<uuid>.tetes : [ids des têtes trouvées]
 * joueurs.<uuid>.finale : true si la récompense finale a été donnée
 */
public final class Donnees {

    private final IvalonaNoel plugin;
    private final File fichier;
    private YamlConfiguration yml;
    private boolean modifie;

    public Donnees(IvalonaNoel plugin) {
        this.plugin = plugin;
        this.fichier = new File(plugin.getDataFolder(), "donnees.yml");
        this.yml = YamlConfiguration.loadConfiguration(fichier);
    }

    private String base(UUID uuid) {
        return "joueurs." + uuid;
    }

    // ---------- Calendrier ----------

    public boolean jourRecupere(UUID uuid, int annee, int jour) {
        return yml.getIntegerList(base(uuid) + ".calendrier." + annee).contains(jour);
    }

    public void marquerJour(UUID uuid, int annee, int jour) {
        String chemin = base(uuid) + ".calendrier." + annee;
        List<Integer> jours = new ArrayList<>(yml.getIntegerList(chemin));
        if (!jours.contains(jour)) {
            jours.add(jour);
            yml.set(chemin, jours);
            modifie = true;
        }
    }

    public void resetCalendrier(UUID uuid) {
        yml.set(base(uuid) + ".calendrier", null);
        modifie = true;
    }

    // ---------- Têtes ----------

    public Set<Integer> tetesTrouvees(UUID uuid) {
        return new HashSet<>(yml.getIntegerList(base(uuid) + ".tetes"));
    }

    public void ajouterTete(UUID uuid, int id) {
        String chemin = base(uuid) + ".tetes";
        List<Integer> ids = new ArrayList<>(yml.getIntegerList(chemin));
        if (!ids.contains(id)) {
            ids.add(id);
            yml.set(chemin, ids);
            modifie = true;
        }
    }

    public boolean finaleRecue(UUID uuid) {
        return yml.getBoolean(base(uuid) + ".finale", false);
    }

    public void marquerFinale(UUID uuid) {
        yml.set(base(uuid) + ".finale", true);
        modifie = true;
    }

    public void resetTetes(UUID uuid) {
        yml.set(base(uuid) + ".tetes", null);
        yml.set(base(uuid) + ".finale", null);
        modifie = true;
    }

    /** Retire une tête supprimée des données de tous les joueurs. */
    public void retirerTetePartout(int id) {
        ConfigurationSection joueurs = yml.getConfigurationSection("joueurs");
        if (joueurs == null) {
            return;
        }
        for (String cle : joueurs.getKeys(false)) {
            String chemin = "joueurs." + cle + ".tetes";
            List<Integer> ids = new ArrayList<>(yml.getIntegerList(chemin));
            if (ids.remove(Integer.valueOf(id))) {
                yml.set(chemin, ids);
                modifie = true;
            }
        }
    }

    public Set<UUID> tousLesJoueurs() {
        Set<UUID> res = new HashSet<>();
        ConfigurationSection joueurs = yml.getConfigurationSection("joueurs");
        if (joueurs != null) {
            for (String cle : joueurs.getKeys(false)) {
                try {
                    res.add(UUID.fromString(cle));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return res;
    }

    // ---------- Sauvegarde ----------

    /** Sauvegarde asynchrone si quelque chose a changé. */
    public void sauvegarderAsync() {
        if (!modifie) {
            return;
        }
        modifie = false;
        String contenu = yml.saveToString();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> ecrire(contenu));
    }

    /** Sauvegarde immédiate (arrêt du serveur). */
    public void sauvegarderMaintenant() {
        modifie = false;
        ecrire(yml.saveToString());
    }

    private synchronized void ecrire(String contenu) {
        try {
            plugin.getDataFolder().mkdirs();
            File tmp = new File(plugin.getDataFolder(), "donnees.yml.tmp");
            Files.writeString(tmp.toPath(), contenu, StandardCharsets.UTF_8);
            Files.move(tmp.toPath(), fichier.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Impossible de sauvegarder donnees.yml", e);
        }
    }
}
