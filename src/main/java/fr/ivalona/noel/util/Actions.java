package fr.ivalona.noel.util;

import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Exécute une liste d'actions de récompense.
 *
 *   commande               → commande console (par défaut)
 *   [console] commande     → commande console
 *   [joueur] commande      → commande exécutée par le joueur
 *   [message] texte        → message au joueur
 *   [broadcast] texte      → message à tout le serveur
 *   [actionbar] texte      → barre d'action
 *   [titre] titre;sous-titre
 *   [son] entity.player.levelup;1;1   (son;volume;pitch)
 *
 * Variables : %player%, %joueur% + celles passées en paramètre. PlaceholderAPI est supporté s'il est installé.
 */
public final class Actions {

    private static Method papiMethode;
    private static boolean papiTeste;

    private Actions() {
    }

    public static void executer(Player joueur, List<String> actions, Map<String, String> variables) {
        if (actions == null) {
            return;
        }
        Map<String, String> vars = new HashMap<>();
        if (variables != null) {
            vars.putAll(variables);
        }
        vars.put("%player%", joueur.getName());
        vars.put("%joueur%", joueur.getName());

        for (String brut : actions) {
            if (brut == null || brut.isBlank()) {
                continue;
            }
            String ligne = placeholderApi(joueur, Texte.remplacer(brut.trim(), vars));
            String type = "console";
            if (ligne.startsWith("[")) {
                int fin = ligne.indexOf(']');
                if (fin > 0) {
                    type = ligne.substring(1, fin).toLowerCase();
                    ligne = ligne.substring(fin + 1).trim();
                }
            }
            if (ligne.startsWith("/")) {
                ligne = ligne.substring(1);
            }
            switch (type) {
                case "joueur", "player" -> joueur.performCommand(ligne);
                case "message" -> joueur.sendMessage(Texte.composant(ligne));
                case "broadcast" -> Bukkit.getServer().broadcast(Texte.composant(ligne));
                case "actionbar" -> joueur.sendActionBar(Texte.composant(ligne));
                case "titre", "title" -> {
                    String[] p = ligne.split(";", 2);
                    joueur.showTitle(Title.title(Texte.composant(p[0]),
                            Texte.composant(p.length > 1 ? p[1] : "")));
                }
                case "son", "sound" -> son(joueur, ligne);
                default -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), ligne);
            }
        }
    }

    /** Joue un son au format "nom;volume;pitch" (ex : entity.player.levelup;1;1.2). Vide = aucun son. */
    public static void son(Player joueur, String config) {
        if (config == null || config.isBlank()) {
            return;
        }
        String[] p = config.split(";");
        float volume = 1f;
        float pitch = 1f;
        try {
            if (p.length > 1) volume = Float.parseFloat(p[1].trim());
            if (p.length > 2) pitch = Float.parseFloat(p[2].trim());
        } catch (NumberFormatException ignored) {
        }
        String nom = p[0].trim().toLowerCase();
        joueur.playSound(joueur.getLocation(), nom, volume, pitch);
    }

    private static String placeholderApi(Player joueur, String texte) {
        if (!texte.contains("%")) {
            return texte;
        }
        if (!papiTeste) {
            papiTeste = true;
            if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                try {
                    Class<?> c = Class.forName("me.clip.placeholderapi.PlaceholderAPI");
                    papiMethode = c.getMethod("setPlaceholders", org.bukkit.OfflinePlayer.class, String.class);
                } catch (Throwable ignored) {
                    papiMethode = null;
                }
            }
        }
        if (papiMethode == null) {
            return texte;
        }
        try {
            return (String) papiMethode.invoke(null, joueur, texte);
        } catch (Throwable t) {
            return texte;
        }
    }
}
