# TASKS — support-ticketing-spring-angular

Statuts : `todo`, `doing`, `done`, `blocked`. Mise à jour après chaque tâche, puis commit.
« Parallélisable » : oui seulement si les fichiers touchés sont disjoints ET que le gain dépasse le coût (voir DECISIONS D-10). Décision D-10 : après l'étape B, les tâches `C*` (backend) et `F*` (frontend) tournent en parallèle, dans deux worktrees. Au sein d'une même branche, les tâches restent séquentielles. Les workers ne modifient pas `docs/`, `CLAUDE.md`, `.github/` ni `docker-compose.yml` : l'orchestrateur met à jour ce fichier à chaque fusion.

## Étape A — Cadrage
| Id | Tâche | Dép. | Parall. | Statut | Validation |
|---|---|---|---|---|---|
| A1 | SPEC.md | — | non (base de tout) | done | relu et confirmé par l'utilisateur (25/11/2026) |
| A2 | PLAN.md | A1 | non | done | idem |
| A3 | TASKS.md | A2 | non | done | idem |
| A4 | DECISIONS.md | A2 | non | done | idem |
| A5 | Contrat OpenAPI `docs/openapi.yaml` | A1 | non | done | YAML valide et références résolues (fait) ; validation OpenAPI complète en C9 |

## Étape B — Fondations
| Id | Tâche | Dép. | Parall. | Statut | Validation |
|---|---|---|---|---|---|
| B1 | Dépôt GitHub privé, README, LICENSE MIT, `.gitignore`, `.env.example` | A | non | done | dépôt vérifié PRIVATE (`gh repo view`) ; README, LICENSE, .gitignore, .env.example créés |
| B2 | Squelette backend (Initializr : Boot 4.2.0, Java 25, Maven) + Checkstyle | B1 | non | done | `mvn verify` BUILD SUCCESS (Checkstyle + 1 test sur PostgreSQL 19.0, Testcontainers) |
| B3 | Squelette frontend (Angular 22, standalone, ESLint, Prettier) | B1 | non (squelette fait avant la vague) | done | format:check, lint, test (2/2) et build verts |
| B4 | docker-compose (PostgreSQL) + Dockerfiles | B2, B3 | non | done | `docker compose up -d db` : healthy, port sur 127.0.0.1 uniquement, `select version()` = PostgreSQL 19.0. Images des Dockerfiles non construites (non vérifié) |
| B5 | CI GitHub Actions | B2, B3 | non | done | run CI 45661386880 : conclusion `success` (backend et frontend) sur le commit e9bbc3f |
| B6 | `CLAUDE.md` du projet | B2, B3 | non | done | CLAUDE.md écrit ; commandes testées sauf `mvn spring-boot:run` (non vérifié, aucun endpoint encore) |

## Étape C — Backend (branche `feat/backend`, en parallèle de `feat/frontend`)
| Id | Tâche | Dép. | Parall. | Statut | Validation |
|---|---|---|---|---|---|
| C1 | Migrations Flyway + entités (user, ticket, comment) | B4 | oui (avec le frontend) | done | test d'intégration : migration appliquée sur PostgreSQL (Testcontainers) |
| C2 | Gestion d'erreurs `ProblemDetail` | B2 | non | done | test : 404/400/409 au format RFC 9457 |
| C3 | Authentification : inscription, login, JWT, admin initial | C1, C2 | non | done | tests : login OK/KO, token invalide = 401 |
| C4 | Tickets : CRUD, règles de statut, droits par rôle | C3 | non | done | tests unitaires des transitions + intégration des droits |
| C5 | Filtres, tri, pagination | C4 | non | done | tests : combinaisons de filtres, taille de page |
| C6 | Commentaires | C4 | non | done | tests : demandeur ne commente que ses tickets |
| C7 | Assignation | C4 | non | done | tests : assigner un demandeur refusé |
| C8 | Gestion des rôles (admin) | C3 | non | done | test : agent reçoit 403 |
| C9 | OpenAPI exposé + test de cohérence avec le contrat | C4 | non | done | test vert |

## Étape C — Frontend (branche `feat/frontend`, en parallèle de `feat/backend`)
| Id | Tâche | Dép. | Parall. | Statut | Validation |
|---|---|---|---|---|---|
| F0 | Mock du contrat : intercepteur HTTP Angular, dev seulement (D-17) | A5, B3 | oui (zone `frontend/`) | done | le frontend tourne contre le mock ; mock absent du build de production (vérifié) |
| F1 | Service d'API typé + intercepteur JWT + guards | F0 | oui (avec le backend) | done | tests des services |
| F2 | Connexion / inscription | F1 | non | done | test du composant |
| F3 | Liste (filtres, pagination) | F1 | non | done | test du composant |
| F4 | Détail + commentaires | F1 | non | done | test du composant |
| F5 | Formulaire création/édition | F1 | non | done | test du composant |
| F6 | Bout en bout manuel avec le vrai backend | C9, F5 | non | done (partiel) | 56 vérifications API OK, 0 KO, via le proxy nginx sur l'application en conteneurs (backend + frontend + PostgreSQL 19) : parcours demandeur, agent, admin. **Interface non cliquée dans un navigateur (non vérifié)** |

## Étape D — Vérification finale
| Id | Tâche | Dép. | Parall. | Statut | Validation |
|---|---|---|---|---|---|
| D1 | `mvn verify`, `ng test`, `ng lint` : sorties montrées | tout | non | done | `mvn verify` : 76 tests, 0 échec, 0 violation Checkstyle ; `ng lint`, `ng test` (42 tests), format et build verts (25/11/2026) |
| D2 | Push + CI verte | D1 | non | done | push sur le dépôt privé ; CI `success` sur b5d47ab (run 45684511750) ; CI du dernier commit : voir HANDOFF |
| D3 | Revue du diff global (secrets, TODO, code mort) | D2 | non | done | aucun secret ni TODO ; code mort retiré (2 exports frontend) ; README et CLAUDE.md mis à jour |
| D4 | Rapport final (10 lignes max) | D3 | non | done | rapport final remis à l'utilisateur |

## Suivi de la vague parallèle (25/11/2026)
- Backend et frontend fusionnés dans `main` (`git merge --no-ff`, commits `8c3d0d1` et `f0cf5c2`), aucun conflit.
- Vérifié par l'orchestrateur après fusion : `mvn verify` 74 tests verts, 0 violation Checkstyle ; frontend format, lint, 42 tests, build verts ; mock absent du build de production (chaînes du mock introuvables dans `dist/`, présentes dans le build `mock`).
- Corrections de la relecture : tri par gravité (D-18), champ `assigneeId` exigé (D-19).
- Reste : F6 (bout en bout manuel), puis étape D. Non vérifié à ce jour : `mvn spring-boot:run`, images Docker, frontend contre le vrai backend.

