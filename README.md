# support-ticketing-spring-angular

Application de gestion de tickets de support pour une petite équipe : création, assignation et suivi de tickets (statuts, priorités, commentaires), avec trois rôles (admin, agent, demandeur).

- **Backend** : API REST Spring Boot 4.2 (Java 25, Maven), PostgreSQL, authentification JWT.
- **Frontend** : Angular 22 (composants standalone, signaux).
- **Contrat d'API** : [`docs/openapi.yaml`](docs/openapi.yaml).

> État : les fonctionnalités prévues sont en place (tickets, commentaires, assignation, filtres et pagination, JWT à trois rôles, interface Angular). Voir [`docs/SPEC.md`](docs/SPEC.md) pour le périmètre, [`docs/TASKS.md`](docs/TASKS.md) pour l'avancement et [`docs/DECISIONS.md`](docs/DECISIONS.md) pour les choix.

## Méthode de développement

Projet développé avec Claude Code, en développement piloté par spécification : la spec, le plan, les tâches et les décisions sont dans `docs/`, relus et validés par l'auteur.

## Prérequis

| Outil | Version testée |
|---|---|
| Java (Temurin) | 25 |
| Maven | 3.9.16 |
| Node.js | 26 |
| Docker + Compose | 29 / v2 |

Java et Maven s'installent facilement avec [SDKMAN](https://sdkman.io).

## Installation

```bash
cp .env.example .env
# Remplacer les valeurs « change-me » par des secrets aléatoires, par exemple :
#   openssl rand -hex 24      (mot de passe de la base)
#   openssl rand -base64 48   (JWT_SECRET)
docker compose up -d db       # PostgreSQL sur 127.0.0.1:5432
cd frontend && npm ci
```

Les ports sont liés à `127.0.0.1` : rien n'est exposé au réseau. Le fichier `.env` n'est jamais versionné.

## Commandes

**Backend** (depuis `backend/`)

```bash
mvn verify                    # Checkstyle + tests (Testcontainers : Docker requis)
set -a; source ../.env; set +a
mvn spring-boot:run           # démarre l'API sur http://localhost:8080
```

**Frontend** (depuis `frontend/`)

```bash
npm start                     # serveur de dev sur http://localhost:4200 (proxy /api vers localhost:8080)
npm run ng -- serve --configuration mock   # sans backend : API simulée en mémoire (voir ci-dessous)
npm test -- --watch=false     # tests (Vitest)
npm run lint                  # ESLint
npm run format:check          # Prettier (npm run format pour corriger)
npm run build
```

**Application complète en conteneurs**

```bash
docker compose --profile app up --build   # interface sur http://localhost:4200, API sur http://localhost:8080
```

## Premier démarrage et rôles

- Toute personne peut s'inscrire : elle devient `REQUESTER` (demandeur).
- Un premier administrateur est créé au démarrage du backend si `ADMIN_EMAIL` et `ADMIN_PASSWORD` sont renseignés dans `.env` (mot de passe d'au moins 8 caractères). Il peut ensuite promouvoir des utilisateurs en `AGENT` ou `ADMIN` (`PUT /api/users/{id}/role`). Un administrateur ne peut pas changer son propre rôle.
- Les tentatives de connexion sont limitées (10 par minute, par adresse IP et par compte ; réponse 429 avec `Retry-After`). Réglable avec `LOGIN_RATE_LIMIT_MAX` et `LOGIN_RATE_LIMIT_WINDOW`.
- Le rôle est lu dans le JWT : après un changement de rôle, l'utilisateur doit se reconnecter.
- Le contrat de l'API est dans [`docs/openapi.yaml`](docs/openapi.yaml) ; le backend expose aussi sa description sur `http://localhost:8080/v3/api-docs` (réservée aux utilisateurs connectés : en-tête `Authorization: Bearer <token>`).

## Mode démonstration (mock)

`--configuration mock` remplace l'API par un simulateur en mémoire, utile pour travailler sur l'interface sans backend. Comptes de démonstration : `admin@example.com`, `agent@example.com`, `rita@example.com`, `remi@example.com` (mot de passe `password123`). Ces comptes n'existent que dans ce mode : le mock n'est pas inclus dans le build de production.

## Structure

```
backend/    API Spring Boot (Maven)
frontend/   Application Angular
docs/       SPEC, PLAN, TASKS, DECISIONS, HANDOFF, openapi.yaml
```

## Licence

[MIT](LICENSE)
