package fr.ivalona.noel.util;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Messages de messages.yml. Un message vide ("") n'est pas envoyé. Un message peut être une liste de lignes. */
public final class Messages {

    private final JavaPlugin plugin;
    private YamlConfiguration config;
    private YamlConfiguration defaut;

    public Messages(JavaPlugin plugin) {
        this.plugin = plugin;
        charger();
    }

    public void charger() {
        File fichier = new File(plugin.getDataFolder(), "messages.yml");
        if (!fichier.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        config = YamlConfiguration.loadConfiguration(fichier);
        InputStream in = plugin.getResource("messages.yml");
        if (in != null) {
            defaut = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    public String prefixe() {
        return config.getString("prefixe", "");
    }

    /** Lignes brutes d'un message (sans le préfixe appliqué). Les nouvelles clés absentes du fichier utilisent la valeur par défaut. */
    public List<String> lignes(String cle) {
        YamlConfiguration source = config.contains(cle) ? config : defaut;
        if (source == null || !source.contains(cle)) {
            return Collections.singletonList("&cMessage manquant : " + cle);
        }
        if (source.isList(cle)) {
            return source.getStringList(cle);
        }
        String s = source.getString(cle, "");
        return s.isEmpty() ? Collections.emptyList() : Collections.singletonList(s);
    }

    public List<String> formater(String cle, Map<String, String> remplacements) {
        List<String> res = new ArrayList<>();
        for (String l : lignes(cle)) {
            String ligne = l.replace("%prefixe%", prefixe());
            res.add(remplacements == null ? ligne : Texte.remplacer(ligne, remplacements));
        }
        return res;
    }

    public void envoyer(CommandSender cible, String cle) {
        envoyer(cible, cle, null);
    }

    public void envoyer(CommandSender cible, String cle, Map<String, String> remplacements) {
        for (String l : formater(cle, remplacements)) {
            cible.sendMessage(Texte.composant(l));
        }
    }
}
