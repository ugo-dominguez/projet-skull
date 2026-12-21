# Routes attendues par le client léger

Ce fichier liste les endpoints que les pages de `client-web` appellent. Si une route manque côté backend, la page affiche un message « Route ... non disponible » au lieu de planter.

| Page | Service | Méthode et route | Corps / retour attendu |
|---|---|---|---|
| table.html | game-service (8082) | GET `/games/{id}` | `{ id, status, currentPlayer, players: [{ username, ai, left, cardsInPlay }], hand: [...] }` |
| table.html | game-service (8082) | POST `/games/{id}/actions` | body `{ type: 'PLAY' \| 'CHALLENGE', card? }` |
| history.html | ladder-service (8083) | GET `/players/{id}/history` | `[{ gameId, date, position, points, result }]` |
| ranking.html | ladder-service (8083) | GET `/ladder` | `[{ username, points, wins, games }]` trié par points |
| marketplace.html | market-service (8084) | GET `/skins` | `[{ id, name, price, owned }]` |
| marketplace.html | market-service (8084) | GET `/skins/{id}/challenge` | `{ challengeId, expression }` |
| marketplace.html | market-service (8084) | POST `/skins/{id}/buy` | body `{ challengeId, answer }` |
| marketplace.html / admin.html | market-service (8084) | POST `/skins` | body `{ name, price }`, réservé aux admins |
| admin.html | player-service (8081) | GET `/admin/reports` | `[{ id, reportedUserId, reportedUsername, reportedBy, reason }]` |
| admin.html | player-service (8081) | POST `/admin/players/{id}/ban` | 204, réservé aux admins |

Les pages existantes (`dashboard.html`, `login.html`, `register.html`) ne sont pas modifiées.
