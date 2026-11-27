# SPEC — support-ticketing-spring-angular

Application de gestion de tickets de support pour une petite équipe.

## 1. Utilisateurs et rôles

| Rôle | Qui | Ce qu'il peut faire |
|---|---|---|
| `REQUESTER` (demandeur) | Personne qui a un problème | Créer un ticket ; voir et commenter **ses** tickets ; modifier titre/description de son ticket tant qu'il est `OPEN` |
| `AGENT` | Membre de l'équipe support | Voir tous les tickets ; changer statut et priorité ; assigner (à soi ou à un autre agent/admin) ; commenter |
| `ADMIN` | Responsable | Tout ce que fait un agent + supprimer un ticket + gérer les rôles des utilisateurs |

Règle d'inscription : toute personne peut s'inscrire (`REQUESTER`). Seul un admin change un rôle. Le premier admin est créé au démarrage à partir de variables d'environnement.

## 2. Modèle métier

- **Ticket** : titre, description, statut, priorité, demandeur, assigné (optionnel), dates de création/modification.
- **Statuts** : `OPEN` → `IN_PROGRESS` → `RESOLVED` → `CLOSED`. Retours autorisés : `RESOLVED` → `IN_PROGRESS` (réouverture) et `CLOSED` → `OPEN` (admin seulement). Les autres transitions sont refusées (409).
- **Priorités** : `LOW`, `MEDIUM` (défaut), `HIGH`, `URGENT`.
- **Commentaire** : texte, auteur, date, rattaché à un ticket. Non modifiable, non supprimable (simplicité).
- **Assignation** : seul un `AGENT` ou `ADMIN` peut être assigné. Assigner un ticket `OPEN` le passe en `IN_PROGRESS`. Désassigner un ticket `IN_PROGRESS` le remet en `OPEN` ; les autres statuts ne changent pas.

## 3. Parcours

1. **Demandeur** : s'inscrit → se connecte → crée un ticket → suit sa liste → lit la réponse dans les commentaires → commente.
2. **Agent** : se connecte → filtre les tickets (statut, priorité, assigné, texte) → ouvre un ticket → s'assigne → change le statut → commente → résout.
3. **Admin** : comme l'agent, + supprime un ticket, + promeut un utilisateur en agent.

## 4. Fonctions (périmètre minimal)

- CRUD tickets ; commentaires ; assignation.
- Liste paginée, triable, filtrable (`status`, `priority`, `assigneeId`, `q`).
- Authentification JWT (access token seul, durée courte) ; 3 rôles.
- Documentation OpenAPI (contrat dans `docs/openapi.yaml`, servi aussi par l'API).
- Frontend Angular : connexion, liste, détail (+ commentaires), formulaire de création/édition.

## 5. Hors périmètre (volontairement)

Pièces jointes, notifications email, temps réel, refresh token, édition de commentaires, multi-équipes, SLA, i18n, recherche plein texte avancée.

## 6. Critères de réussite

- Un demandeur ne voit jamais le ticket d'un autre (testé, 404).
- Les transitions de statut interdites sont refusées (testé).
- Les erreurs de l'API sont au format `ProblemDetail` (RFC 9457).
- `mvn verify`, `ng test`, `ng lint` verts ; CI GitHub Actions verte.
- `docker compose up` démarre PostgreSQL ; l'application complète fonctionne en local avec un `.env` copié de `.env.example`.
- Aucun secret dans le dépôt ; clé JWT lue dans une variable d'environnement.
