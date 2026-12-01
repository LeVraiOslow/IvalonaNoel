# IvalonaNoel — Paper 26.2

Calendrier de l'Avent (`/calendrier`) + chasse aux cadeaux (têtes) pour Ivalona.

## Compiler

```
./gradlew build        (Windows : gradlew.bat build)
```
Le jar se trouve dans `build/libs/IvalonaNoel-1.0.0.jar`. Il faut Java 25 (Gradle le télécharge tout seul si besoin).

## Installation
1. Mets le jar dans `plugins/` et redémarre.
2. Modifie `plugins/IvalonaNoel/config.yml` et `messages.yml`, puis `/noel reload` (en jeu ou dans la console).

## Commandes
| Commande | Permission | Rôle |
|---|---|---|
| `/calendrier` (`/avent`) | `ivalonanoel.calendrier` (tous) | Ouvre le calendrier |
| `/noel progression` | `ivalonanoel.progression` (tous) | Cadeaux trouvés |
| `/noel give [joueur] [quantité]` | `ivalonanoel.admin` | Donne la tête cadeau dans la main |
| `/noel liste` | admin | Liste des têtes posées (id + coordonnées) |
| `/noel tp <id>` | admin | Se téléporter à une tête |
| `/noel supprimer <id>` | admin | Retire une tête de la chasse |
| `/noel progression <joueur>` | admin | Progression d'un joueur |
| `/noel reset <joueur\|*> <calendrier\|tetes\|tout>` | admin | Réinitialiser |
| `/noel reload` | admin | Recharger config + messages |

Récupérer les têtes : `ivalonanoel.tetes` (tous par défaut).

## Calendrier
- La case du jour se débloque à 00:00 (fuseau `Europe/Paris` par défaut). Un message est envoyé à tout le serveur.
- Seule la case du jour peut être ouverte : une case non ouverte le jour même devient « manquée ».
- 4 apparences de case : `disponible`, `recupere`, `rate`, `verrouille` (modifiables pour toutes les cases ou pour une seule).
- Pour tester avant décembre : `calendrier.jour-test: 5` puis `/noel reload` (remets 0 ensuite, et `/noel reset <toi> calendrier`).

## Têtes cadeaux
- `/noel give`, puis pose la tête : elle est enregistrée automatiquement (`tetes.yml`).
- Clic droit d'un joueur → récompense `recompense-par-tete` + message avec trouvées / total / restantes.
- Toutes trouvées → `recompense-finale` (une seule fois).
- Récompense spéciale pour une tête : remplis `recompenses:` sous son id dans `tetes.yml`, puis `/noel reload`.
- Retirer une tête : la casser **accroupi** (admin) ou `/noel supprimer <id>`. Les joueurs ne peuvent pas les casser ; explosions et pistons sont bloqués.

## Nexo
- Items : `materiau: "nexo:monitem"`
- Titre de menu : `titre: "&f<shift:-8><glyph:monmenu>"` (c'est Nexo qui remplace les balises de glyphes).
