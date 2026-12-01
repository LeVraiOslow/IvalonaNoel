package fr.ivalona.noel;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Commandes implements TabExecutor {

    private static final List<String> SOUS_COMMANDES =
            List.of("give", "liste", "supprimer", "tp", "progression", "reset", "reload");

    private final IvalonaNoel plugin;

    public Commandes(IvalonaNoel plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender s, @NotNull Command cmd, @NotNull String label, @NotNull String[] args) {
        if (cmd.getName().equalsIgnoreCase("calendrier")) {
            if (!(s instanceof Player p)) {
                plugin.messages().envoyer(s, "general.joueur-uniquement");
                return true;
            }
            if (!p.hasPermission("ivalonanoel.calendrier")) {
                plugin.messages().envoyer(p, "general.pas-la-permission");
                return true;
            }
            plugin.calendrier().ouvrir(p);
            return true;
        }

        // /noel
        if (args.length == 0) {
            plugin.messages().envoyer(s, s.hasPermission("ivalonanoel.admin") ? "admin.aide" : "general.aide-joueur");
            return true;
        }
        String sous = args[0].toLowerCase();

        if (sous.equals("progression")) {
            progression(s, args);
            return true;
        }

        if (!s.hasPermission("ivalonanoel.admin")) {
            plugin.messages().envoyer(s, "general.pas-la-permission");
            return true;
        }

        switch (sous) {
            case "give" -> give(s, args);
            case "liste", "list" -> liste(s);
            case "supprimer", "remove" -> supprimer(s, args);
            case "tp" -> tp(s, args);
            case "reset" -> reset(s, args);
            case "reload" -> {
                plugin.recharger();
                plugin.messages().envoyer(s, "admin.recharge");
            }
            default -> plugin.messages().envoyer(s, "admin.aide");
        }
        return true;
    }

    private void give(CommandSender s, String[] args) {
        Player cible;
        if (args.length >= 2) {
            cible = Bukkit.getPlayerExact(args[1]);
            if (cible == null) {
                plugin.messages().envoyer(s, "general.joueur-introuvable", Map.of("%joueur%", args[1]));
                return;
            }
        } else if (s instanceof Player p) {
            cible = p;
        } else {
            plugin.messages().envoyer(s, "general.joueur-uniquement");
            return;
        }
        int quantite = 1;
        if (args.length >= 3) {
            try {
                quantite = Integer.parseInt(args[2]);
            } catch (NumberFormatException ignored) {
            }
        }
        ItemStack item = plugin.tetes().creerItem(quantite);
        if (cible.getInventory().getItemInMainHand().getType().isAir()) {
            cible.getInventory().setItemInMainHand(item);
        } else {
            cible.getInventory().addItem(item).values()
                    .forEach(reste -> cible.getWorld().dropItemNaturally(cible.getLocation(), reste));
        }
        plugin.messages().envoyer(s, "admin.tete-donnee",
                Map.of("%joueur%", cible.getName(), "%quantite%", String.valueOf(item.getAmount())));
    }

    private void liste(CommandSender s) {
        Map<Integer, Location> tetes = plugin.tetes().toutes();
        plugin.messages().envoyer(s, "admin.liste-entete", Map.of("%total%", String.valueOf(tetes.size())));
        for (Map.Entry<Integer, Location> e : tetes.entrySet()) {
            Location l = e.getValue();
            Map<String, String> v = new HashMap<>();
            v.put("%id%", String.valueOf(e.getKey()));
            v.put("%monde%", plugin.tetes().monde(e.getKey()));
            v.put("%x%", String.valueOf(l.getBlockX()));
            v.put("%y%", String.valueOf(l.getBlockY()));
            v.put("%z%", String.valueOf(l.getBlockZ()));
            plugin.messages().envoyer(s, "admin.liste-ligne", v);
        }
    }

    private Integer lireId(CommandSender s, String[] args) {
        if (args.length < 2) {
            plugin.messages().envoyer(s, "admin.aide");
            return null;
        }
        try {
            int id = Integer.parseInt(args[1]);
            if (!plugin.tetes().toutes().containsKey(id)) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException e) {
            plugin.messages().envoyer(s, "admin.tete-introuvable", Map.of("%id%", args[1]));
            return null;
        }
    }

    private void supprimer(CommandSender s, String[] args) {
        Integer id = lireId(s, args);
        if (id == null) return;
        plugin.tetes().supprimer(id);
        plugin.messages().envoyer(s, "admin.tete-supprimee", Map.of("%id%", String.valueOf(id)));
    }

    private void tp(CommandSender s, String[] args) {
        if (!(s instanceof Player p)) {
            plugin.messages().envoyer(s, "general.joueur-uniquement");
            return;
        }
        Integer id = lireId(s, args);
        if (id == null) return;
        Location l = plugin.tetes().toutes().get(id);
        if (l.getWorld() == null) {
            plugin.messages().envoyer(s, "admin.tete-introuvable", Map.of("%id%", String.valueOf(id)));
            return;
        }
        p.teleport(l.clone().add(0.5, 1, 0.5));
    }

    private void progression(CommandSender s, String[] args) {
        OfflinePlayer cible;
        if (args.length >= 2 && s.hasPermission("ivalonanoel.admin")) {
            cible = trouverJoueur(args[1]);
            if (cible == null) {
                plugin.messages().envoyer(s, "general.joueur-introuvable", Map.of("%joueur%", args[1]));
                return;
            }
        } else if (s instanceof Player p) {
            if (!p.hasPermission("ivalonanoel.progression")) {
                plugin.messages().envoyer(p, "general.pas-la-permission");
                return;
            }
            cible = p;
        } else {
            plugin.messages().envoyer(s, "general.joueur-uniquement");
            return;
        }
        int total = plugin.tetes().total();
        int trouvees = plugin.tetes().trouvees(cible.getUniqueId());
        Map<String, String> v = plugin.tetes().vars(trouvees, total, 0);
        v.put("%joueur%", cible.getName() != null ? cible.getName() : args[1]);
        plugin.messages().envoyer(s, "tetes.progression", v);
    }

    private void reset(CommandSender s, String[] args) {
        if (args.length < 3) {
            plugin.messages().envoyer(s, "admin.aide");
            return;
        }
        String quoi = args[2].toLowerCase();
        if (!List.of("calendrier", "tetes", "tout").contains(quoi)) {
            plugin.messages().envoyer(s, "admin.aide");
            return;
        }
        List<UUID> cibles = new ArrayList<>();
        if (args[1].equals("*")) {
            cibles.addAll(plugin.donnees().tousLesJoueurs());
        } else {
            OfflinePlayer op = trouverJoueur(args[1]);
            if (op == null) {
                plugin.messages().envoyer(s, "general.joueur-introuvable", Map.of("%joueur%", args[1]));
                return;
            }
            cibles.add(op.getUniqueId());
        }
        for (UUID u : cibles) {
            if (!quoi.equals("tetes")) plugin.donnees().resetCalendrier(u);
            if (!quoi.equals("calendrier")) plugin.donnees().resetTetes(u);
        }
        plugin.donnees().sauvegarderAsync();
        plugin.calendrier().rafraichirMenusOuverts();
        plugin.messages().envoyer(s, "admin.reset", Map.of("%joueur%", args[1], "%type%", quoi));
    }

    private OfflinePlayer trouverJoueur(String nom) {
        Player en_ligne = Bukkit.getPlayerExact(nom);
        if (en_ligne != null) return en_ligne;
        return Bukkit.getOfflinePlayerIfCached(nom);
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender s, @NotNull Command cmd, @NotNull String label, @NotNull String[] args) {
        if (!cmd.getName().equalsIgnoreCase("noel")) return Collections.emptyList();
        List<String> res = new ArrayList<>();
        boolean admin = s.hasPermission("ivalonanoel.admin");
        if (args.length == 1) {
            for (String sc : SOUS_COMMANDES) {
                if ((admin || sc.equals("progression")) && sc.startsWith(args[0].toLowerCase())) res.add(sc);
            }
        } else if (admin && args.length == 2) {
            String sc = args[0].toLowerCase();
            if (sc.equals("supprimer") || sc.equals("tp")) {
                plugin.tetes().toutes().keySet().forEach(id -> res.add(String.valueOf(id)));
            } else if (sc.equals("give") || sc.equals("reset") || sc.equals("progression")) {
                if (sc.equals("reset")) res.add("*");
                Bukkit.getOnlinePlayers().forEach(p -> res.add(p.getName()));
            }
        } else if (admin && args.length == 3 && args[0].equalsIgnoreCase("reset")) {
            res.addAll(List.of("calendrier", "tetes", "tout"));
        }
        String dernier = args[args.length - 1].toLowerCase();
        res.removeIf(x -> !x.toLowerCase().startsWith(dernier));
        return res;
    }
}
