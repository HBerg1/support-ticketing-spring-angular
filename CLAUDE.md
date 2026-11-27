# support-ticketing-spring-angular

Gestion de tickets de support : API Spring Boot 4.2 (Java 25, Maven, PostgreSQL, JWT) + frontend Angular 22. Dépôt GitHub **privé**.

Lire avant de travailler : `docs/TASKS.md` (statuts), `docs/HANDOFF.md` (reprise), `docs/DECISIONS.md` (choix et raisons), `docs/openapi.yaml` (contrat figé).

## Structure
- `backend/` : Spring Boot, Maven. Config Checkstyle dans `backend/config/checkstyle.xml`.
- `frontend/` : Angular, npm.
- `docs/` : SPEC, PLAN, TASKS, DECISIONS, HANDOFF, `openapi.yaml`.
- `docker-compose.yml` : PostgreSQL (`db`) ; `backend` et `frontend` sous le profil `app`.

## Commandes
Shell neuf : charger Java et Maven avec `source ~/.sdkman/bin/sdkman-init.sh`.

Backend (dans `backend/`, Docker requis pour Testcontainers) :
- `mvn -B -ntp verify` : Checkstyle + tests.
- `set -a; source ../.env; set +a; mvn spring-boot:run` : lancer l'API.

Frontend (dans `frontend/`) :
- `npm test -- --watch=false`, `npm run lint`, `npm run format:check`, `npm run build`.
- `npm run format` : corriger le formatage.
- Sans backend : `npm run ng -- serve --configuration mock` (intercepteur de mock, D-17). Le mock ne doit jamais entrer dans le build de production.

Application complète en conteneurs : `docker compose --profile app up --build`.

Base : `docker compose up -d db` puis `docker compose stop db`. Ne jamais lancer `docker compose down -v` sans accord (supprime les données).

## Conventions Java
- Packages par fonctionnalité sous `io.github.hberg1.supportticketing` (`auth`, `user`, `ticket`, `comment`, `common`).
- Contrôleur → service → repository. Pas de logique métier dans les contrôleurs.
- DTO en `record`. Injection par constructeur. Schéma géré par Flyway (`db/migration`), jamais par `ddl-auto`.
- Erreurs en `ProblemDetail` (RFC 9457). Rôle lu dans le JWT (D-08) ; un ticket hors de portée d'un demandeur donne 404, jamais 403.
- Tri `priority` et `status` par rangs calculés en base (D-18) : toute nouvelle valeur d'énumération demande une migration.
- Le contrat `docs/openapi.yaml` est figé : un test de cohérence (`OpenApiContractTests`) compare le backend au contrat.
- Tests unitaires + tests d'intégration Testcontainers, écrits avec le code.

## Conventions Angular
- Composants standalone, signaux pour l'état local, `HttpClient` dans des services, Reactive Forms.
- Pas de NgRx ni de client généré (voir D-09). Un test par composant clé.
- TypeScript 6.0 (imposé par Angular 22.3), pas 7.

## Commits
- Courts, à l'impératif, en français (ex. « Ajoute la création de ticket »). Un commit par changement logique.
- Branche `main` + branches `feat/...`. Pas de commit ni de push sans que l'utilisateur le demande, sauf instruction du cahier des charges.

## Interdits
- Aucun secret dans le dépôt. `.env` est ignoré, `.env.example` est fourni, la clé JWT vient de `JWT_SECRET`.
- Ne pas exposer de port hors `127.0.0.1` dans docker-compose.
- Pas d'action destructrice (suppression, force push, `reset --hard`, écrasement) sans accord.
- Ne pas lire ni afficher `.env`.
- Travailler uniquement dans ce dossier et ses worktrees frères. Ne pas toucher à `~/.claude` ni aux autres projets de `~/dev`.
- Ne pas annoncer un résultat (tests verts, CI verte) sans commande exécutée : sinon écrire « non vérifié ».

## Sessions parallèles (worker backend ou frontend)
- Travailler seulement dans son dossier (`backend/` ou `frontend/`).
- Ne pas modifier `docs/`, `CLAUDE.md`, `.github/`, `docker-compose.yml`. Le contrat `docs/openapi.yaml` est figé : toute demande de changement remonte à l'orchestrateur.
- Rendre : fichiers modifiés, commandes lancées, résultats réels des tests, choix faits avec leur pour/contre.
