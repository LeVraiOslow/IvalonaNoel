package fr.ivalona.noel;

import fr.ivalona.noel.calendrier.CalendrierManager;
import fr.ivalona.noel.tetes.TetesManager;
import fr.ivalona.noel.util.Items;
import fr.ivalona.noel.util.Messages;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class IvalonaNoel extends JavaPlugin {

    private Messages messages;
    private Donnees donnees;
    private CalendrierManager calendrier;
    private TetesManager tetes;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Items.init(this);
        messages = new Messages(this);
        donnees = new Donnees(this);
        calendrier = new CalendrierManager(this);
        tetes = new TetesManager(this);

        Commandes commandes = new Commandes(this);
        for (String nom : new String[]{"calendrier", "noel"}) {
            PluginCommand c = getCommand(nom);
            if (c != null) {
                c.setExecutor(commandes);
                c.setTabCompleter(commandes);
            }
        }
        getServer().getPluginManager().registerEvents(new Ecouteurs(this), this);

        // Détection de minuit toutes les 10 secondes + sauvegarde régulière
        getServer().getScheduler().runTaskTimer(this, () -> calendrier.verifierChangementDeJour(), 200L, 200L);
        getServer().getScheduler().runTaskTimer(this, () -> donnees.sauvegarderAsync(), 1200L, 1200L);

        // Les mondes Multiverse peuvent se charger après nous : on recharge les positions des têtes une fois le serveur prêt
        getServer().getScheduler().runTask(this, () -> tetes.charger());

        getLogger().info("IvalonaNoel activé - " + tetes.total() + " tête(s) cadeau chargée(s).");
    }

    @Override
    public void onDisable() {
        if (donnees != null) {
            donnees.sauvegarderMaintenant();
        }
    }

    public void recharger() {
        reloadConfig();
        messages.charger();
        calendrier.recharger();
        tetes.charger();
        calendrier.rafraichirMenusOuverts();
    }

    public Messages messages() {
        return messages;
    }

    public Donnees donnees() {
        return donnees;
    }

    public CalendrierManager calendrier() {
        return calendrier;
    }

    public TetesManager tetes() {
        return tetes;
    }
}
