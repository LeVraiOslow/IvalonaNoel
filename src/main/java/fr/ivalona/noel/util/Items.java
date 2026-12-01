package fr.ivalona.noel.util;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Construit des items depuis la configuration.
 *
 * materiau :
 *   - "CHEST", "RED_STAINED_GLASS_PANE"...  → item Minecraft
 *   - "nexo:monitem"                         → item Nexo
 *   - "tete:<texture>"                       → tête avec une texture (base64, hash ou URL textures.minecraft.net)
 */
public final class Items {

    private static Plugin plugin;

    private Items() {
    }

    public static void init(Plugin p) {
        plugin = p;
    }

    /** Lit un item depuis une section. Les remplacements (%jour%, etc.) sont appliqués au nom, à la description et à la quantité. */
    public static ItemStack depuisConfig(ConfigurationSection s, Map<String, String> remplacements, List<String> descriptionSupplementaire) {
        if (s == null) {
            return new ItemStack(Material.BARRIER);
        }
        String materiau = Texte.remplacer(s.getString("materiau", "STONE"), remplacements);
        ItemStack item = creerBase(materiau, s.getString("texture", ""));

        String quantiteTexte = Texte.remplacer(String.valueOf(s.get("quantite", 1)), remplacements);
        try {
            item.setAmount(Math.max(1, Math.min(99, Integer.parseInt(quantiteTexte.trim()))));
        } catch (NumberFormatException ignored) {
            item.setAmount(1);
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        String nomBrut = s.contains("nom") ? Texte.remplacer(s.getString("nom"), remplacements) : null;
        boolean descriptionVide = true;

        if (s.contains("nom")) {
            meta.displayName(Texte.item(Texte.remplacer(s.getString("nom"), remplacements)));
        }

        if (s.contains("description")) {
            List<String> lignes = new ArrayList<>();
            for (String ligne : s.getStringList("description")) {
                if (ligne.trim().equalsIgnoreCase("%recompense%")) {
                    if (descriptionSupplementaire != null) {
                        for (String l : descriptionSupplementaire) {
                            lignes.add(Texte.remplacer(l, remplacements));
                        }
                    }
                    continue;
                }
                lignes.add(Texte.remplacer(ligne, remplacements));
            }
            meta.lore(Texte.items(lignes));
            for (String l : lignes) {
                if (!sansCouleur(l).isEmpty()) {
                    descriptionVide = false;
                    break;
                }
            }
        }

        int cmd = s.getInt("custom-model-data", 0);
        if (cmd > 0) {
            applyCustomModelData(meta, cmd);
        }

        String itemModel = s.getString("item-model", "");
        if (itemModel != null && !itemModel.isEmpty()) {
            NamespacedKey cle = NamespacedKey.fromString(itemModel);
            if (cle != null) {
                meta.setItemModel(cle);
            }
        }

        if (s.getBoolean("brillant", false)) {
            meta.setEnchantmentGlintOverride(true);
        }

        if (s.getBoolean("cacher-attributs", true)) {
            meta.addItemFlags(ItemFlag.values());
        }

        // Bulle de description (tooltip) :
        //  - "cacher-bulle: true/false" dans l'item pour choisir soi-même
        //  - sinon cachée automatiquement pour les items nexo:air sans nom ni description (décorations)
        boolean cacherBulle;
        if (s.contains("cacher-bulle")) {
            cacherBulle = s.getBoolean("cacher-bulle");
        } else {
            boolean nomVide = nomBrut == null || sansCouleur(nomBrut).isEmpty();
            cacherBulle = materiau != null && materiau.trim().equalsIgnoreCase("nexo:air") && nomVide && descriptionVide;
        }
        if (cacherBulle) {
            cacherBulle(meta);
        }

        item.setItemMeta(meta);
        return item;
    }

    @SuppressWarnings("deprecation")
    private static void cacherBulle(ItemMeta meta) {
        meta.setHideTooltip(true);
    }

    /** Texte sans codes couleur (&c, &#FFFFFF, §c) ni espaces. */
    private static String sansCouleur(String texte) {
        if (texte == null) return "";
        return texte.replaceAll("(?i)[&§]#[0-9a-f]{6}", "")
                .replaceAll("(?i)[&§][0-9a-fk-orx]", "")
                .trim();
    }

    @SuppressWarnings("deprecation")
    private static void applyCustomModelData(ItemMeta meta, int cmd) {
        meta.setCustomModelData(cmd);
    }

    private static ItemStack creerBase(String materiau, String texture) {
        if (materiau == null || materiau.isEmpty()) {
            return new ItemStack(Material.STONE);
        }
        String bas = materiau.toLowerCase();

        if (bas.startsWith("nexo:")) {
            ItemStack nexo = itemNexo(materiau.substring(5));
            if (nexo != null) {
                return nexo;
            }
            plugin.getLogger().warning("Item Nexo introuvable : " + materiau + " (Nexo est-il installé ?)");
            return new ItemStack(Material.BARRIER);
        }

        if (bas.startsWith("tete:") || bas.startsWith("head:")) {
            return tete(materiau.substring(5));
        }

        Material m = Material.matchMaterial(materiau);
        if (m == null) {
            plugin.getLogger().warning("Matériau inconnu : " + materiau);
            return new ItemStack(Material.BARRIER);
        }
        if (m == Material.PLAYER_HEAD && texture != null && !texture.isEmpty()) {
            return tete(texture);
        }
        return new ItemStack(m);
    }

    /** Récupère un item Nexo par réflexion (pas besoin du jar Nexo pour compiler). */
    public static ItemStack itemNexo(String id) {
        if (Bukkit.getPluginManager().getPlugin("Nexo") == null) {
            return null;
        }
        try {
            Class<?> nexoItems = Class.forName("com.nexomc.nexo.api.NexoItems");
            Object builder = nexoItems.getMethod("itemFromId", String.class).invoke(null, id);
            if (builder == null) {
                return null;
            }
            Object item = builder.getClass().getMethod("build").invoke(builder);
            return item instanceof ItemStack is ? is.clone() : null;
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Impossible de récupérer l'item Nexo " + id, t);
            return null;
        }
    }

    /** Crée une tête avec une texture. Accepte la valeur base64, le hash ou l'URL complète. */
    public static ItemStack tete(String texture) {
        ItemStack tete = new ItemStack(Material.PLAYER_HEAD);
        String valeur = normaliserTexture(texture);
        if (valeur == null) {
            return tete;
        }
        SkullMeta meta = (SkullMeta) tete.getItemMeta();
        UUID uuid = UUID.nameUUIDFromBytes(valeur.getBytes(StandardCharsets.UTF_8));
        PlayerProfile profil = Bukkit.createProfile(uuid, "IvalonaNoel");
        profil.setProperty(new ProfileProperty("textures", valeur));
        meta.setPlayerProfile(profil);
        tete.setItemMeta(meta);
        return tete;
    }

    private static String normaliserTexture(String texture) {
        if (texture == null) {
            return null;
        }
        String t = texture.trim();
        if (t.isEmpty()) {
            return null;
        }
        String url = null;
        if (t.startsWith("http://") || t.startsWith("https://")) {
            url = t.replace("https://", "http://");
        } else if (t.matches("[0-9a-fA-F]{40,80}")) {
            url = "http://textures.minecraft.net/texture/" + t;
        }
        if (url != null) {
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + url + "\"}}}";
            return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        }
        return t; // déjà en base64
    }
}
