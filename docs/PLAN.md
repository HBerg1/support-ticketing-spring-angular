# PLAN — support-ticketing-spring-angular

## 1. Stack et versions (vérifiées le 25/11/2026)

| Élément | Version | Source de vérification |
|---|---|---|
| Java | Temurin 25.0.5.1 (LTS) | `java -version` |
| Maven | 3.9.16 | `mvn -v` |
| Spring Boot | 4.2.0 | Spring Initializr ; doc : Java 17 à 27 supportés |
| Node.js | 26.13.1 | `node -v` ; `engines` d'Angular : `>=26` |
| Angular | 22.3.0 | `npm view @angular/core version` |
| TypeScript | 6.0.x (imposé par Angular 22.3 : `>=6.0 <6.1`) | `peerDependencies` de compiler-cli |
| PostgreSQL | dernière stable à vérifier à l'étape B (image Docker) | non vérifié |
| Docker / Compose | 29.1.3 / v2.40.2 | `docker --version` |

Les versions des bibliothèques Java sont celles gérées par le BOM Spring Boot 4.2.0. Rien d'épinglé à la main sauf nécessité.

## 2. Structure du dépôt

```
support-ticketing-spring-angular/
├─ backend/        Spring Boot (Maven)
├─ frontend/       Angular
├─ docs/           SPEC, PLAN, TASKS, DECISIONS, HANDOFF, openapi.yaml
├─ .github/workflows/ci.yml
├─ docker-compose.yml, .env.example, CLAUDE.md, README.md, LICENSE
```

## 3. Backend

- Packages **par fonctionnalité** sous `io.github.hberg1.supportticketing` (à confirmer) : `auth`, `user`, `ticket`, `comment`, `common` (erreurs, config).
- Dans chaque package : contrôleur → service → repository (Spring Data JPA) + entités ; DTO en `record`.
- Pas de logique métier dans les contrôleurs ; injection par constructeur.
- PostgreSQL, migrations **Flyway** (`db/migration`).
- Sécurité : Spring Security, JWT signé HS256 (resource server Spring, sans bibliothèque JWT supplémentaire), clé dans `JWT_SECRET`. Autorisation par rôle + règles de propriété dans les services.
- Erreurs : `ProblemDetail` via `@RestControllerAdvice`.
- OpenAPI : contrat écrit d'abord (`docs/openapi.yaml`) ; le backend l'expose via springdoc et un test vérifie qu'il reste cohérent (à préciser en T-xx).
- Qualité : Checkstyle (Maven), tests unitaires JUnit, tests d'intégration Testcontainers (PostgreSQL).

## 4. Frontend

- Angular 22, composants **standalone**, **signaux** pour l'état local, `HttpClient` dans des services, `HttpInterceptor` pour le JWT, guards de route.
- Formulaires : Reactive Forms intégrés (pas de bibliothèque). État global : signaux dans des services (pas de NgRx).
- Écrans : connexion/inscription, liste (filtres + pagination), détail (+ commentaires), formulaire création/édition.
- Qualité : `ng test`, `ng lint` (angular-eslint), format Prettier.
- Appels API typés à la main d'après le contrat (pas de générateur de code, voir DECISIONS).

## 5. Infra et CI

- `docker-compose.yml` : PostgreSQL (+ éventuellement backend et frontend en profils). Dockerfiles pour backend et frontend.
- GitHub Actions : 2 jobs (backend : `mvn verify` ; frontend : install, lint, test, build). Testcontainers fonctionne sur les runners GitHub.
- Dépôt GitHub **privé**.

## 6. Contraintes

- Aucun secret versionné ; `.env` ignoré, `.env.example` fourni.
- Commits courts, à l'impératif ; un commit par changement logique.
- Travail dans `~/dev/support-ticketing-spring-angular` uniquement.
- Build + tests + lint verts avant chaque tâche suivante.
