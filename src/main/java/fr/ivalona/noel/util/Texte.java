package fr.ivalona.noel.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Gestion des couleurs : codes & (&c, &b, &l...) et hexadécimal (&#FF0000).
 * Les balises Nexo (<glyph:...>, <shift:...>) sont laissées telles quelles pour que Nexo les remplace.
 */
public final class Texte {

    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .build();

    public static Component composant(String texte) {
        if (texte == null) {
            return Component.empty();
        }
        return SERIALIZER.deserialize(texte);
    }

    /** Pour les noms et descriptions d'items : retire l'italique par défaut de Minecraft. */
    public static Component item(String texte) {
        return composant(texte).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static List<Component> items(List<String> lignes) {
        List<Component> liste = new ArrayList<>();
        for (String l : lignes) {
            liste.add(item(l));
        }
        return liste;
    }

    public static String remplacer(String texte, Map<String, String> remplacements) {
        if (texte == null) {
            return null;
        }
        String r = texte;
        for (Map.Entry<String, String> e : remplacements.entrySet()) {
            r = r.replace(e.getKey(), e.getValue());
        }
        return r;
    }
}
