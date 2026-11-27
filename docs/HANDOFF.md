# HANDOFF — après la vague parallèle (25/11/2026)

Reprise : « lis CLAUDE.md, docs/TASKS.md, docs/HANDOFF.md et continue ».

## Où on en est
- Étapes A et B : terminées. Étape C : tâches C1 à C9 et F0 à F5 faites, fusionnées dans `main`.
- Corrections de la relecture appliquées et commitées (tri par gravité D-18, champ `assigneeId` exigé D-19).
- F6 faite côté API (voir ci-dessous). **Étape D terminée** (vérification finale faite, rapport remis). Reste, si l'utilisateur le souhaite : un essai de l'interface dans un navigateur contre le vrai backend.

## État vérifié (commandes lancées par l'orchestrateur)
- Backend, `mvn -B -ntp verify` : 76 tests, 0 échec, 0 violation Checkstyle.
- Frontend : format, lint, 42 tests, build verts.
- Mock absent du build de production : aucune chaîne du mock dans `dist/` ; présentes dans le build `--configuration mock`.
- CI : verte sur `c1479e3` (run 45682959149, backend et frontend), poussé sur `origin/main`.

## Non vérifié
- L'interface Angular dans un navigateur contre le vrai backend (le parcours F6 a été déroulé par l'API, à travers nginx).
- Contenu de `.env` (règle de refus de l'utilisateur : ne pas le lire).

## Résultat de F6 (25/11/2026)
- Images Docker construites (backend 620 Mo, frontend 103 Mo) et pile complète démarrée dans un projet séparé `ticket-f6` : backend `UP`, SPA servie, repli SPA sur les routes Angular, proxy nginx `/api` vers le backend.
- 56 vérifications API OK, 0 KO : inscription, connexion, droits par rôle, cloisonnement (404), tris par gravité, pagination, filtres, assignation (champ exigé), transitions de statut, commentaires, suppression, auto-rétrogradation refusée, erreurs en `problem+json`.
- Recherche `q` : à l'époque de F6, insensible à la casse mais pas aux accents ; corrigée depuis (D-22, migration V3, `unaccent`).
- `/v3/api-docs` n'est pas relayé par nginx (seul `/api/` l'est) : accessible sur le backend directement (port 8080), avec un token depuis D-23.
- Ressources de test `ticket-f6` : supprimées sur confirmation de l'utilisateur (conteneurs, volume, images, réseau). Le volume de dev `support-ticketing-spring-angular_pgdata` est intact.

## Points ouverts
- Auto-rétrogradation d'un admin : interdite (D-20, 403), faite et testée.
- `/v3/api-docs` : réservé aux utilisateurs connectés (D-23).
- Worktrees, branches `feat/*` et fenêtres tmux des workers : supprimés (accord de l'utilisateur ; worktrees propres et branches fusionnées avant suppression). Il ne reste que `main` et la fenêtre tmux `orchestrateur`.

## F6 : comment faire
1. `docker compose up -d db` (base sur 127.0.0.1:5432).
2. Backend : `source ~/.sdkman/bin/sdkman-init.sh; cd backend; set -a; source ../.env; set +a; mvn spring-boot:run` (ne pas lire `.env`). Il faut `JWT_SECRET` d'au moins 32 caractères, `ADMIN_EMAIL` et `ADMIN_PASSWORD` pour créer l'admin.
3. Frontend : `cd frontend; npm start` ; un `proxy.conf.json` envoie `/api` vers `http://localhost:8080`.
4. Parcours à dérouler : inscription demandeur, création de ticket, liste (filtres, tri, pagination), agent qui s'assigne et change le statut, commentaires, admin qui supprime. Comparer avec le comportement du mock (surtout les 403 et les tris).
5. Arrêter les serveurs et `docker compose stop db` ensuite.

## Pièges rencontrés
- Un shell neuf n'a pas Java ni Maven : `source ~/.sdkman/bin/sdkman-init.sh`.
- Checkstyle 14 : `LineLength` se déclare sous `Checker`.
- `ng test` : ajouter `-- --watch=false` hors CI.
- Une règle de refus bloque tout accès à `.env` : ne pas contourner.
- `npx` d'un paquet distant inconnu refusé par le classifieur ; un appel Bash envoyé dans le même message qu'un autre peut être annulé : relancer seul.
- Auth git : `credential.helper` configuré au niveau du dépôt (`!gh auth git-credential`).
- Ports Docker : toujours `127.0.0.1:` (D-16).
- Pour une capture tmux : l'historique d'une session Claude est court ; ne pas compter dessus pour relire un rapport complet.

## Commandes utiles
```bash
source ~/.sdkman/bin/sdkman-init.sh
cd backend && mvn -B -ntp verify
cd frontend && npm run format:check && npm run lint && npm test -- --watch=false && npm run build
docker compose up -d db && docker compose stop db
gh run list --limit 3 ; gh run watch <id> --exit-status
```
