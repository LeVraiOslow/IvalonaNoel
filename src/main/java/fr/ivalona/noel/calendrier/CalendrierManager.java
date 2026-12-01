package fr.ivalona.noel.calendrier;

import fr.ivalona.noel.IvalonaNoel;
import fr.ivalona.noel.util.Actions;
import fr.ivalona.noel.util.Items;
import fr.ivalona.noel.util.Texte;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CalendrierManager {

    public enum Etat {
        DISPONIBLE("disponible"), RECUPERE("recupere"), RATE("rate"), VERROUILLE("verrouille");

        final String cle;

        Etat(String cle) {
            this.cle = cle;
        }
    }

    private final IvalonaNoel plugin;
    private ZoneId zone;
    private int mois;
    private int jourTest;
    private LocalDate dernierJourVu;

    public CalendrierManager(IvalonaNoel plugin) {
        this.plugin = plugin;
        recharger();
    }

    public void recharger() {
        ConfigurationSection c = config();
        try {
            zone = ZoneId.of(c.getString("fuseau-horaire", "Europe/Paris"));
        } catch (DateTimeException e) {
            plugin.getLogger().warning("Fuseau horaire invalide, utilisation de Europe/Paris");
            zone = ZoneId.of("Europe/Paris");
        }
        mois = Math.max(1, Math.min(12, c.getInt("mois", 12)));
        jourTest = c.getInt("jour-test", 0);
        dernierJourVu = aujourdhui();
    }

    private ConfigurationSection config() {
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("calendrier");
        return c != null ? c : plugin.getConfig().createSection("calendrier");
    }

    /** Date du jour dans le fuseau configuré (ou date forcée par jour-test). */
    public LocalDate aujourdhui() {
        LocalDate maintenant = LocalDate.now(zone);
        if (jourTest >= 1 && jourTest <= 31) {
            java.time.YearMonth ym = java.time.YearMonth.of(maintenant.getYear(), mois);
            return ym.atDay(Math.min(jourTest, ym.lengthOfMonth()));
        }
        return maintenant;
    }

    public Etat etat(Player joueur, int jour) {
        LocalDate auj = aujourdhui();
        int annee = auj.getYear();
        if (plugin.donnees().jourRecupere(joueur.getUniqueId(), annee, jour)) {
            return Etat.RECUPERE;
        }
        LocalDate dateCase;
        try {
            dateCase = LocalDate.of(annee, mois, jour);
        } catch (DateTimeException e) {
            return Etat.VERROUILLE;
        }
        if (auj.equals(dateCase)) {
            return Etat.DISPONIBLE;
        }
        return auj.isAfter(dateCase) ? Etat.RATE : Etat.VERROUILLE;
    }

    // ------------------------------------------------------------------ Menu

    public void ouvrir(Player joueur) {
        CalendrierMenu menu = new CalendrierMenu(joueur.getUniqueId());
        ConfigurationSection m = config().getConfigurationSection("menu");
        if (m == null) {
            m = config().createSection("menu");
        }
        int lignes = Math.max(1, Math.min(6, m.getInt("lignes", 6)));
        String titre = m.getString("titre", "&cCalendrier de l'Avent");
        Inventory inv = Bukkit.createInventory(menu, lignes * 9, Texte.composant(titre));
        menu.setInventaire(inv);
        remplir(joueur, menu);
        joueur.openInventory(inv);
    }

    private void remplir(Player joueur, CalendrierMenu menu) {
        Inventory inv = menu.getInventory();
        inv.clear();
        menu.slotVersJour.clear();
        menu.slotVersActions.clear();
        int taille = inv.getSize();
        Map<String, String> varsBase = new HashMap<>();
        varsBase.put("%player%", joueur.getName());
        varsBase.put("%joueur%", joueur.getName());

        // Décorations / boutons
        ConfigurationSection elements = config().getConfigurationSection("menu.elements");
        if (elements != null) {
            for (String cle : elements.getKeys(false)) {
                ConfigurationSection e = elements.getConfigurationSection(cle);
                if (e == null) continue;
                ItemStack item = Items.depuisConfig(e.getConfigurationSection("item"), varsBase, null);
                List<String> actions = e.getStringList("actions");
                for (int slot : slots(e.get("slots"))) {
                    if (slot >= 0 && slot < taille) {
                        inv.setItem(slot, item.clone());
                        menu.slotVersActions.put(slot, actions);
                    }
                }
            }
        }

        // Cases du calendrier
        ConfigurationSection jours = config().getConfigurationSection("jours");
        if (jours == null) return;
        for (String cle : jours.getKeys(false)) {
            int jour;
            try {
                jour = Integer.parseInt(cle);
            } catch (NumberFormatException e) {
                continue;
            }
            ConfigurationSection j = jours.getConfigurationSection(cle);
            if (j == null) continue;
            // slot : 10   ou   slot: [2, 3]   ou   slot: ["2-4", 11]
            List<Integer> slotsJour = slots(j.get(j.contains("slots") ? "slots" : "slot"));
            slotsJour.removeIf(sl -> sl < 0 || sl >= taille);
            if (slotsJour.isEmpty()) continue;

            Etat etat = etat(joueur, jour);
            ConfigurationSection apparence = j.getConfigurationSection(etat.cle);
            if (apparence == null) {
                apparence = config().getConfigurationSection("menu.cases." + etat.cle);
            }
            Map<String, String> vars = new HashMap<>(varsBase);
            vars.put("%jour%", String.valueOf(jour));
            List<String> description = j.getStringList("description");
            ItemStack item = Items.depuisConfig(apparence, vars, description);
            for (int slot : slotsJour) {
                inv.setItem(slot, item.clone());
                menu.slotVersJour.put(slot, jour);
                menu.slotVersActions.remove(slot);
            }
        }
    }

    /** Clic dans le menu du calendrier. */
    public void clic(Player joueur, CalendrierMenu menu, int slot, ClickType type) {
        List<String> actions = menu.slotVersActions.get(slot);
        if (actions != null && !actions.isEmpty()) {
            List<String> autres = new ArrayList<>();
            for (String a : actions) {
                if (a.trim().equalsIgnoreCase("[fermer]")) {
                    Bukkit.getScheduler().runTask(plugin, () -> joueur.closeInventory());
                } else {
                    autres.add(a);
                }
            }
            Actions.executer(joueur, autres, null);
            return;
        }

        Integer jour = menu.slotVersJour.get(slot);
        if (jour == null) return;

        // Ouverture des cases au clic gauche (l'ancienne option clic-droit-uniquement est ignorée)
        if (config().getBoolean("clic-gauche-uniquement", true) && !type.isLeftClick()) {
            return;
        }

        Map<String, String> vars = Map.of("%jour%", String.valueOf(jour));
        Etat etat = etat(joueur, jour);
        switch (etat) {
            case RECUPERE -> {
                plugin.messages().envoyer(joueur, "calendrier.deja-recupere", vars);
                Actions.son(joueur, config().getString("sons.refus", ""));
            }
            case RATE -> {
                plugin.messages().envoyer(joueur, "calendrier.case-ratee", vars);
                Actions.son(joueur, config().getString("sons.refus", ""));
            }
            case VERROUILLE -> {
                plugin.messages().envoyer(joueur, "calendrier.case-verrouillee", vars);
                Actions.son(joueur, config().getString("sons.refus", ""));
            }
            case DISPONIBLE -> {
                int annee = aujourdhui().getYear();
                plugin.donnees().marquerJour(joueur.getUniqueId(), annee, jour);
                plugin.donnees().sauvegarderAsync();
                ConfigurationSection j = config().getConfigurationSection("jours." + jour);
                List<String> recompenses = j != null ? j.getStringList("recompenses") : Collections.emptyList();
                Actions.executer(joueur, recompenses, vars);
                plugin.messages().envoyer(joueur, "calendrier.recompense-recuperee", vars);
                Actions.son(joueur, config().getString("sons.recuperation", ""));
                if (config().getBoolean("fermer-apres-recuperation", false)) {
                    Bukkit.getScheduler().runTask(plugin, () -> joueur.closeInventory());
                } else {
                    remplir(joueur, menu);
                }
            }
        }
    }

    // ------------------------------------------------------------------ Minuit

    /** Appelé régulièrement : détecte le passage à minuit, annonce la nouvelle case et rafraîchit les menus ouverts. */
    public void verifierChangementDeJour() {
        LocalDate auj = aujourdhui();
        if (auj.equals(dernierJourVu)) {
            return;
        }
        dernierJourVu = auj;
        if (auj.getMonthValue() == mois && config().contains("jours." + auj.getDayOfMonth())) {
            Map<String, String> vars = Map.of("%jour%", String.valueOf(auj.getDayOfMonth()));
            for (String l : plugin.messages().formater("calendrier.nouvelle-case", vars)) {
                Bukkit.getServer().broadcast(Texte.composant(l));
            }
        }
        rafraichirMenusOuverts();
    }

    public void rafraichirMenusOuverts() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            InventoryHolder holder = p.getOpenInventory().getTopInventory().getHolder();
            if (holder instanceof CalendrierMenu menu) {
                remplir(p, menu);
            }
        }
    }

    /** Accepte une liste de nombres et/ou d'intervalles "0-8". */
    static List<Integer> slots(Object brut) {
        List<Integer> res = new ArrayList<>();
        if (brut == null) return res;
        List<?> liste = brut instanceof List<?> l ? l : List.of(brut);
        for (Object o : liste) {
            String s = String.valueOf(o).trim();
            try {
                if (s.contains("-")) {
                    String[] p = s.split("-");
                    int a = Integer.parseInt(p[0].trim());
                    int b = Integer.parseInt(p[1].trim());
                    for (int i = Math.min(a, b); i <= Math.max(a, b); i++) res.add(i);
                } else if (s.contains(",")) {
                    for (String part : s.split(",")) res.add(Integer.parseInt(part.trim()));
                } else {
                    res.add(Integer.parseInt(s));
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return res;
    }
}
