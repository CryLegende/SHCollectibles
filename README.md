<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHCollectibles

*Collections de têtes cachées dans le monde, récompenses, et un détecteur qui guide vers la prochaine.*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale%20%C2%B7%20Lobby-3aa655?style=for-the-badge" alt="SkyHand Opale · Lobby">

</div>

---

## Présentation

| Partie | Effet |
|---|---|
| Trouvailles | Un clic droit sur une tête la compte et donne la récompense de la collection (textes, son, effets, commandes) ; la dernière donne celle de fin à la place. La récompense n'est donnée que si la base n'avait pas déjà la trouvaille : jamais deux fois, même après un arrêt brutal. |
| Effets | Objets qui jaillissent, hologramme et feu d'artifice, montrés au seul joueur concerné et jamais sauvegardés. Les objets et l'hologramme n'existent que chez lui (envoyés par paquets, aucune entité sur le serveur). |
| Particules | Un point de couleur sur les têtes proches, montré seulement aux joueurs qui ne les ont pas encore. |
| Protection | Une tête de collection ne se casse pas, même par un administrateur (`/shcollectibles remove` d'abord). |
| Détecteur | `/detecteur <collection>` guide vers le collectible restant dont le chemin à pied est le plus court. |
| Indices | Après une trouvaille, deux lignes disent combien il en reste et dans quels lieux (`indices`). |
| Zones | `%shcollectibles_zone_<zone>%` donne le nombre de collectibles trouvés dans une zone (`zones.yml`), pour un menu ou un codex. |

Tout se règle sans toucher au code : distances, bruit, limite, coût de chaque déplacement, zones, textes, récompenses et effets.

Utilisé sur : **Opale · Lobby**.

## Détecteur

1. Le plugin lit le monde autour des collectibles (par petits bouts, calcul hors du fil principal) et connaît tous les chemins à pied : escaliers, portes, échelles, eau, sauts, chutes, double saut (avec la vraie portée d'un double saut, vers le haut comme vers le bas). La flèche suit le vrai chemin, donc le détour et l'entrée, jamais un mur à traverser. En l'air, le chemin ne change pas : un saut ne retourne pas la flèche. Un double saut à faire est annoncé au-dessus d'elle, avec une ligne de points jusqu'à l'endroit où se poser. Un collectible ajouté est guidé tout seul.
2. À moins de `detecteur.distances.proche` blocs à marcher, c'est la zone de fouille (`detecteur.fouille`) : la flèche s'efface en le disant, un titre invite à fouiller et une barre en haut de l'écran dit si l'on chauffe (tiède, chaud, brûlant), sans donner la direction. En ressortant, la flèche revient. Tout près, le collectible fait un petit bruit à sa place, jamais à travers un mur ou un plancher.
3. Une fois trouvé, la flèche repart vers le suivant. Le détecteur s'arrête quand la collection est complète ou à la déconnexion.
4. Un joueur suit un nombre limité de collections par jour (`detecteur.limite`) ; celle du jour se reprend librement.

Ce que la carte ne peut pas voir (portail, téléporteur, grille entre deux barreaux) s'écrit dans `guidage.liens`. `/shcollectibles map check` donne le chemin de chaque collectible et ceux qui ne sont pas atteints, avec l'endroit où leur chemin s'arrête ; `/shcollectibles map rebuild` relit le monde après des travaux.

Une tête pas encore posée (case vide) reste dans la collection, mais le détecteur n'y emmène personne.

## Indices

Après une trouvaille, le joueur lit « Il en reste 9, voici où chercher », puis les lieux où se cachent les autres têtes de la collection, du plus proche au plus éloigné : `lieux-max` au plus (3), puis « et ailleurs ». Un lieu est une zone de `zones.yml` ; son nom, et si le joueur l'a déjà découvert, viennent de placeholders (`indices.nom`, `indices.decouvert`). Un lieu qu'il n'a pas découvert n'est jamais nommé : il lit « un lieu à découvrir ».

Une tête hors de toute zone est dite dans la zone la plus proche si elle en est à `pres-de` blocs au plus (4), « ailleurs » sinon ; les comptes des zones ne changent pas. `indices.sauf` liste les zones dont on ne parle pas (un monde de fête, où tout est au même endroit). Rien n'est dit pour une collection dont aucune tête n'est dans une zone dont on parle.

## Données

MariaDB, une ligne par trouvaille (`shcollectibles_trouvailles`), par collection complète (`shcollectibles_completes`) par joueur (`shcollectibles_joueurs`, son pseudo) et par collection suivie dans la journée (`shcollectibles_suivies`). Plusieurs serveurs partagent la base sous leur nom (`serveur`). Les trouvailles d'un joueur sont lues avant son entrée en jeu et écrites aussitôt, hors du fil principal.

Quand un joueur trouve la dernière tête d'une collection, il lit après le message « complet » de la collection « Vous êtes le 12e joueur à la finir. » (« 1er » pour le premier). Le nombre est lu en base juste après l'écriture de sa collection complète, hors du fil principal, puis envoyé sur le fil principal ; il compte les joueurs de ce serveur qui l'ont finie, lui compris. Le texte est `chat.rang-completion` de `messages.yml` (vide : aucune ligne).

Un collectible retiré d'une collection reste compté à ceux qui l'avaient trouvé, sans jamais faire croire que tout est trouvé. Un joueur qui a déjà tous les autres reçoit alors la fin de la collection (« complet » : textes, son, commandes), avec la ligne `chat.fin-due` : tout de suite s'il est connecté, sinon `fin-due-secondes` secondes après sa connexion. Elle est écrite en base avant d'être donnée, donc une seule fois, et jamais à quelqu'un qui l'a déjà eue ; une collection fermée attend d'être rouverte.

## Dépendances

- Obligatoires : `PlaceholderAPI`

Une base MariaDB est nécessaire.

La flèche est dessinée par un plugin qui lit `%shcollectibles_cible%`, par exemple [SHGuide](https://github.com/CryLegende/SHGuide) :

```yaml
fleches:
  collectibles:
    cible: "%shcollectibles_cible%"
    texte: "%shcollectibles_fleche%"
    fin: "%shcollectibles_fin%"
    arrive: 0
    distance-min: 0
```

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/detecteur <collection>` | — | Active le détecteur de la collection, l'arrête s'il était déjà actif. | `shcollectibles.detecteur` |
| `/detecteur` | — | Arrête le détecteur. | `shcollectibles.detecteur` |
| `/shcollectibles reload` | — | Recharge la configuration et les collections ; en cas d'erreur, rien ne change et le message nomme le fichier (au démarrage, seule la collection en cause est laissée de côté). | `shcollectibles.admin.reload` |
| `/shcollectibles list [collection]` | — | Collections, ou collectibles d'une collection. | `shcollectibles.admin.list` |
| `/shcollectibles info <joueur>` | — | Trouvailles d'un joueur, connecté ou non (lues en base), et son détecteur. | `shcollectibles.admin.info` |
| `/shcollectibles add <collection>` | — | Ajoute le bloc visé à la collection. | `shcollectibles.admin.add` |
| `/shcollectibles remove` | — | Retire le bloc visé de sa collection. | `shcollectibles.admin.remove` |
| `/shcollectibles step <collection> <numéro> <add\|clear>` | — | Étapes de secours d'un collectible qu'aucun chemin n'atteint. | `shcollectibles.admin.step` |
| `/shcollectibles tp <collection> <numéro>` | — | Se téléporter au collectible. | `shcollectibles.admin.tp` |
| `/shcollectibles give <joueur> <collection> <numéro>` | — | Donne un collectible, avec sa récompense. | `shcollectibles.admin.give` |
| `/shcollectibles reset <joueur\|*> <collection\|*>` | — | Efface des trouvailles. | `shcollectibles.admin.reset` |
| `/shcollectibles limit <joueur>` | — | Rend à un joueur sa limite du jour. | `shcollectibles.admin.limit` |
| `/shcollectibles enable\|disable <collection>` | — | Ouvre ou ferme une collection. | `shcollectibles.admin.enable`, `shcollectibles.admin.disable` |
| `/shcollectibles zones [zone]` | — | Zones et leur compte, ou collectibles d'une zone. | `shcollectibles.admin.zones` |
| `/shcollectibles map [rebuild\|check]` | — | État des cartes, relecture du monde, vérification des chemins. | `shcollectibles.admin.map` |

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shcollectibles.detecteur` | Se servir du détecteur (`/detecteur`). | `op` |
| `shcollectibles.detecteur.illimite` | Suivre autant de collections que voulu dans la journée. | `op` |
| `shcollectibles.admin` | Toutes les sous-commandes de `/shcollectibles`. | `op` |
| `shcollectibles.admin.reload` | Recharger la configuration et les collections. | `op` |
| `shcollectibles.admin.list` | Voir les collections et leurs collectibles. | `op` |
| `shcollectibles.admin.info` | Voir les trouvailles d'un joueur. | `op` |
| `shcollectibles.admin.add` | Ajouter la tête visée à une collection. | `op` |
| `shcollectibles.admin.remove` | Retirer la tête visée de sa collection. | `op` |
| `shcollectibles.admin.step` | Poser ou effacer les étapes du détecteur vers un collectible. | `op` |
| `shcollectibles.admin.tp` | Se téléporter à un collectible. | `op` |
| `shcollectibles.admin.give` | Donner un collectible à un joueur (avec sa récompense). | `op` |
| `shcollectibles.admin.reset` | Effacer les trouvailles d'un joueur. | `op` |
| `shcollectibles.admin.limit` | Rendre à un joueur sa limite du jour. | `op` |
| `shcollectibles.admin.enable` | Ouvrir une collection. | `op` |
| `shcollectibles.admin.disable` | Fermer une collection. | `op` |
| `shcollectibles.admin.zones` | Voir les zones et leurs collectibles. | `op` |
| `shcollectibles.admin.map` | Voir, refaire ou vérifier la carte des chemins. | `op` |

`shcollectibles.admin` donne toutes les sous-commandes, `shcollectibles.detecteur.illimite` enlève la limite par jour. La permission exigée pour chaque collection est réglée dans `config.yml` (`permission`) ou dans son fichier.

## Placeholders

`<c>` est l'identifiant de la collection (nom de son fichier).

| Placeholder | Valeur |
|---|---|
| `%shcollectibles_total_found_objects_<c>%` | Collectibles trouvés |
| `%shcollectibles_remaining_objects_<c>%` | Collectibles restants |
| `%shcollectibles_total_objects_<c>%` | Collectibles de la collection |
| `%shcollectibles_has_completed_<c>%` | `true` si la collection est complète |
| `%shcollectibles_has_found_object_<c>_<numéro>%` | `true` si ce collectible est trouvé |
| `%shcollectibles_total_players_with_completed_<c>%` | Joueurs qui ont complété la collection |
| `%shcollectibles_total_completed_searches%` | Collections complètes du joueur |
| `%shcollectibles_is_enabled_<c>%` | `true` si la collection est ouverte |
| `%shcollectibles_zone_<z>%` | Ligne « trouvés 2/3 » d'une zone, vide si elle n'a aucun collectible |
| `%shcollectibles_zone_trouves_<z>%`, `%shcollectibles_zone_total_<z>%` | Les deux nombres seuls |
| `%shcollectibles_menu_<c>%` | Ligne de menu du détecteur : activer, arrêter, limite du jour atteinte ou complète |
| `%shcollectibles_cible%`, `%shcollectibles_fleche%` | Chemin que la flèche doit suivre (`monde x y z x y z …` du joueur vers l'avant, vide sinon) et texte au-dessus |
| `%shcollectibles_fin%` | Texte d'adieu de la flèche dans la zone de fouille, vide ailleurs |
| `%shcollectibles_collection%` | Collection du détecteur actif |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHCollectibles/
├── <a href="src/main/resources/config.yml">config.yml</a>   base, permission, indices, particules, détecteur, guidage, et la description des fichiers de collection
├── <a href="src/main/resources/messages.yml">messages.yml</a>   messages, barre d'action et lignes de menu
├── <a href="src/main/resources/zones.yml">zones.yml</a>   zones dont on compte les collectibles
└── collections/
    └── <a href="src/main/resources/collections/exemple.yml">exemple.yml</a>   une collection
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
