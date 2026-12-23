## Livrable n°3 - Application complète

EDT : **20 décembre 2026**

Ce troisième livrable complète l'application, GameService reçoit sa logique de jeu et LadderService et le MarketService passent de prototypes à des services intégrés.

### 1. Sécurité et intégration des services

Des variables d'environnement dans le `docker-compose.yaml` seront ajoutés, une pour les identifiants admin, et une autre définissant un secret permettant aux services de le comparer au JWT signé du PlayerService donné à la connexion.
Les rôles PLAYER et ADMIN restreignent les routes, et l'identité d'un utilisateur sera lue dans le token (refusé si joueur banni).
Les identifiants du compte administrateur seront fournis par variables d'environnement.

### 2. GameService

Le déroulement complet d'une partie sera implémenté. Les tours sont contrôlés par le serveur et les IA jouent selon les règles de décision du sujet.
Les motifs de disque seront vérifiés auprès du MarketService, à la fin de la partie, le résultat est transmis au LadderService.

### 3. LadderService & PlayerService

Un joueur pourra en signaler un autre pendant une partie ou depuis son historique, où il pourra accéder au détail de ses parties précédentes et au classement général.
Un admin dispose d'une interface depuis laquelle il peut bannir un joueur signalé.

### 4. MarketService

Le MarketService proposera plusieurs apparences, l'achat se fait par résolution d'une opération mathématique. Une apparence achetée est disponible pour tous les joueurs. Les admins peuvent créer de nouvelles apparences.

### 5. Client léger

Les pages suivantes seront intégrées : Table de jeu ; historique des parties ;
classement général ; marketplace ; interface admin

### 6. Tests et documentation

Chaque service devra avoir des tests, ils seront prouvés par des captures d'éxecutions. La spécification de l'API REST sera fournie par un Swagger.
Le README.md expliquera comment lancer le projet.

## Lancer le projet

À partir de la racine du projet :
```
docker compose up -d --build
```
puis aller sur `http://localhost:3000`

## Compte admin

Il suffit de créer un fichier `.env` à la racine du projet, en se basant sur le fichier `.env.example` fourni.
