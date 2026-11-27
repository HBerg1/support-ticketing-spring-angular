# DECISIONS — support-ticketing-spring-angular

Format : contexte · options · pour/contre · choix · coût · condition de révision.
Statut « proposé » = en attente de ton accord ; « validé » = accord donné.

---

## D-01 — Version de Java (validé)
- **Contexte** : Spring Boot 4.2.0 supporte Java 17 à 27 (doc officielle). Java 27 est la plus récente, Java 25 est LTS.
- **Options** : (a) Java 25 LTS ; (b) Java 27 non LTS ; (c) ne rien changer = pas de Java (impossible).
- **Pour/contre** : (a) support long, aucune fonctionnalité de 26/27 nécessaire, contre : pas la plus récente. (b) la plus récente, contre : support d'environ 6 mois, migration vite nécessaire.
- **Choix** : Java 25 (Temurin 25.0.5.1), installé via SDKMAN.
- **Coût** : nul. **Révision** : besoin d'une fonctionnalité de Java 26/27.

## D-02 — Spring Boot 4.2.0, Maven 3.9.16 (validé)
- **Options** : Boot 4.2.0 ou 4.1.3 ; Maven 3.9.16 ou 4.0.0-rc-7 ; Gradle.
- **Choix** : Boot 4.2.0 (dernière stable) ; Maven 3.9.16 (4.0 encore en `rc`, Gradle non demandé et sans gain ici).
- **Révision** : Maven 4 en version stable.

## D-03 — TypeScript 6.0, non 7 (imposé)
Angular 22.3 déclare `typescript >=6.0 <6.1`. TypeScript 7 n'est pas supporté, donc non utilisé. **Révision** : Angular qui élargit cette plage.

## D-04 — Installation de Java/Maven par SDKMAN (validé)
- **Options** : `apt` (sudo, versions anciennes) ; SDKMAN (sans sudo, `~/.sdkman`, modifie `.bashrc`) ; ne rien installer (impossible).
- **Choix** : SDKMAN, script lu avant exécution. **Coût** : 4 lignes dans `~/.bashrc`. **Révision** : si on veut une installation système.

## D-05 — Base de données (validé)
- **Options** : (a) PostgreSQL ; (b) H2 en mémoire ; (c) ne rien ajouter = fichiers.
- **Pour/contre** : (a) base réelle, identique en dev, test et prod, demandée au cahier des charges ; contre : Docker nécessaire. (b) zéro installation ; contre : comportement différent de la production, tests moins fiables. (c) inadapté (filtres, pagination).
- **Choix proposé** : PostgreSQL via docker-compose ; tests avec Testcontainers.
- **Coût** : Docker requis (déjà installé). **Révision** : environnement sans Docker.

## D-06 — Migrations de schéma (validé)
- **Options** : (a) Flyway ; (b) `ddl-auto=update` de Hibernate ; (c) Liquibase.
- **Choix proposé** : Flyway. Schéma versionné et reproductible ; `ddl-auto` est risqué hors démo ; Liquibase est plus lourd.
- **Coût** : un fichier SQL par changement. **Révision** : aucune prévue.

## D-07 — Architecture backend (validé)
- **Options** : (a) packages par fonctionnalité, couches contrôleur/service/repository ; (b) architecture hexagonale ; (c) tout dans un seul package.
- **Choix** : (a). L'hexagonale ajoute interfaces et mappings sans bénéfice pour un CRUD ; (c) ne tient pas au-delà de quelques classes.
- **Coût** : faible. **Révision** : logique métier qui devient complexe ou plusieurs adaptateurs d'entrée/sortie.

## D-08 — Authentification JWT (validé)
- **Options** : (a) Spring Security resource server, HS256, access token seul ; (b) bibliothèque jjwt + filtre maison ; (c) refresh tokens en plus ; (d) session classique.
- **Choix** : (a). Pas de dépendance en plus (Spring Security embarque déjà Nimbus pour signer et vérifier), pas de filtre de sécurité écrit à la main. (b) n'apporte rien de nécessaire ici. (c) repoussé : plus d'état et de surface d'attaque, inutile pour ce projet. Durée de vie du token courte (valeur à fixer en C3).
- **Limites assumées** : reconnexion à l'expiration ; pas de révocation d'un token avant son expiration (un token volé ou d'un utilisateur rétrogradé reste valable jusqu'à l'expiration) ; HS256 sans importance avec un seul service.
- **Révision** : sessions longues demandées (refresh), plusieurs services (RS256), besoin de révocation (liste de refus).

## D-09 — Frontend : formulaires, état, client API (validé)
- **Options** : (a) Reactive Forms intégrés + signaux + services ; (b) NgRx / signal store ; (c) client généré depuis OpenAPI.
- **Choix** : (a). L'état est local à quelques écrans ; NgRx coûte beaucoup de code. Pas de générateur : 4 services typés à la main sont plus simples qu'une chaîne d'outils.
- **Coût** : types à maintenir à la main (risque de dérive, surtout en parallèle : voir D-10). **Révision** : plus d'une dizaine d'endpoints ou dérive constatée.

## D-10 — Parallélisation backend/frontend (validé : OUI, choix de l'utilisateur)
- **Options** : (a) séquentiel, une session ; (b) deux worktrees + tmux, backend et frontend en parallèle, frontend contre un mock du contrat.
- **Pour/contre** : (b) gagne du temps d'horloge, et le contrat OpenAPI (D-14) rend le découpage possible ; contre : un mock à écrire, fusions, deux sessions à surveiller, double vérification, risque de dérive des types frontend. Ma recommandation initiale était (a), car les tâches sont courtes ; l'utilisateur a choisi (b).
- **Choix** : (b), après l'étape B (fondations, séquentielle) et le contrat figé.
- **Mise en œuvre** :
  - Vague unique : branche `feat/backend` (C1 à C9) et branche `feat/frontend` (F1 à F5), chacune dans un worktree frère `../support-ticketing-spring-angular-wt-<tache>` et une fenêtre tmux (§4 du cahier des charges).
  - Zones disjointes : `backend/` d'un côté, `frontend/` de l'autre.
  - **Fichiers partagés interdits aux workers** : `docs/` (TASKS, DECISIONS, openapi.yaml), `CLAUDE.md`, `.github/`, `docker-compose.yml`. L'orchestrateur seul les modifie, pour éviter les conflits de fusion. Le contrat est figé : toute demande de changement remonte à l'orchestrateur.
  - Le worker rend : fichiers modifiés, commandes lancées, résultats réels des tests, choix faits. Je relis avant `git merge --no-ff`.
  - Mock du contrat : méthode à choisir avant la vague (voir TASKS, F0).
  - Contrôle de dérive : à la fusion, F6 (bout en bout manuel) compare le front au vrai backend.
- **Révision** : conflits fréquents ou mock qui coûte plus qu'il ne rapporte : repasser en séquentiel.

## D-11 — Subagents (validé : aucun subagent ; deux sessions parallèles à la place)
- **Constat** : la parallélisation (D-10) se fait par **deux sessions Claude Code indépendantes dans tmux** (§4), pas par des subagents internes.
- **Justification écrite avant lancement (§1)** : *pourquoi ces sessions, et pas moi seul* : deux chantiers indépendants (`backend/`, `frontend/`) avancent en même temps ; chaque session garde son propre contexte, ce qui évite de saturer le mien. *Gain attendu* : temps d'horloge. *Coût* : surveillance, relecture, fusions.
- **Subagents internes (outil Agent)** : non. Aucune tâche ne justifie un contexte isolé de plus. **Révision** : revue indépendante ou recherche volumineuse.

## D-12 — Concepts Claude Code (validé, adapté à D-10)
| Concept | Retenu ? | Raison |
|---|---|---|
| `CLAUDE.md` | oui | encore plus utile en parallèle : chaque session worker le lit pour connaître commandes et conventions, il doit donc être complet avant la vague |
| Spec-driven (SPEC/PLAN/TASKS/OpenAPI) | oui | le contrat figé est ce qui permet le travail en parallèle |
| Sessions parallèles (tmux + worktrees) | oui | voir D-10 et D-11 |
| Hook de formatage/lint après édition | non pour l'instant | Prettier/Checkstyle tournent déjà en build et en CI ; un hook ralentit chaque édition. À revoir si les workers produisent un formatage incohérent |
| Skills | non | aucune procédure répétée à packager |
| Subagents internes | non | voir D-11 |
| Composant d'IA dans l'application | non | hors sujet |

## D-13 — Rôles et inscription (validé)
- **Options** : (a) inscription libre en `REQUESTER`, promotion par un admin, premier admin via variables d'environnement ; (b) comptes créés uniquement par un admin ; (c) un seul rôle.
- **Choix proposé** : (a). Le plus court qui respecte les 3 rôles du cahier des charges.
- **Coût** : tout le monde peut s'inscrire. **Révision** : usage ouvert à Internet (ajouter validation par un admin).

## D-14 — Contrat OpenAPI écrit à la main d'abord (validé)
- **Options** : (a) YAML rédigé avant le code (`docs/openapi.yaml`), puis test de cohérence ; (b) tout générer depuis le code.
- **Choix proposé** : (a), comme demandé au §6. **Coût** : un test de cohérence à écrire (C9). **Révision** : contrat qui dérive sans cesse.

## D-15 — PostgreSQL 19 (appliqué, repli prévu)
- **Contexte** : PostgreSQL 19.0 est sortie ; 18.x est la ligne précédente.
- **Options** : (a) `postgres:19-alpine` ; (b) `postgres:18-alpine` ; (c) ne rien épingler (`latest`).
- **Choix** : (a), image épinglée dans `docker-compose.yml` et dans `TestcontainersConfiguration`. (c) rend les builds non reproductibles (l'image générée par Initializr utilisait `latest`).
- **Preuve** : le test de contexte passe sur PostgreSQL 19.0 avec Flyway et Hibernate (`mvn verify`).
- **Coût** : version jeune (.0). **Révision** : bug Flyway/driver/Hibernate rencontré, repasser en 18 aux deux endroits.

## D-16 — Ports Docker liés à 127.0.0.1 (appliqué)
- **Options** : (a) `127.0.0.1:port:port` ; (b) `port:port` (toutes interfaces) ; (c) ne pas publier le port.
- **Choix** : (a). (b) exposerait la base au réseau avec un mot de passe de dev ; (c) empêcherait de lancer le backend hors Docker.
- **Preuve** : `ss -ltn` montre 5432 en écoute sur 127.0.0.1 uniquement.
- **Coût** : aucun. **Révision** : déploiement sur un serveur (utiliser un réseau Docker interne et un reverse proxy).

## D-17 — Mock du contrat pour le frontend : intercepteur HTTP Angular (validé)
- **Contexte** : le frontend avance en parallèle du backend (D-10) et a besoin de réponses conformes à `docs/openapi.yaml`.
- **Options** : (a) `HttpInterceptor` Angular avec données en mémoire ; (b) serveur Node écrit à la main ; (c) Prism lu depuis `openapi.yaml` ; (d) ne rien ajouter = attendre le backend.
- **Pour/contre** : (a) aucune dépendance, tout dans `frontend/`, utilisable dans les tests ; contre : ne teste pas la vraie couche HTTP, doit être absent du build de production, dérive possible. (b) vraies requêtes HTTP ; contre : script à maintenir, port à gérer. (c) zéro code, suit le contrat ; contre : sans état (un ticket créé n'apparaît pas dans la liste), `npx` d'un paquet distant. (d) pas de parallélisme.
- **Choix** : (a). Suffit pour 4 écrans ; état en mémoire pour créer et retrouver un ticket.
- **Garde-fous** : le mock n'est actif que dans une configuration de dev dédiée (`mock`) ; le worker vérifie qu'il est absent du build de production ; F6 (test manuel contre le vrai backend) détecte la dérive.
- **Coût** : ~100 à 150 lignes à maintenir. **Révision** : dérive répétée entre mock et backend, ou besoin de tester la couche HTTP réelle (passer à (b)).

## D-18 — Tri par gravité via colonnes générées (appliqué)
- **Contexte** : trier `priority` et `status` par ordre alphabétique donne `HIGH, LOW, MEDIUM, URGENT` (relevé à la relecture).
- **Options** : (a) colonnes `priority_rank` et `status_rank` calculées par PostgreSQL (`GENERATED ALWAYS ... STORED`, migration V2) ; (b) `ORDER BY CASE` construit dans une Specification JPA ; (c) types `ENUM` PostgreSQL ; (d) ne rien changer (tri alphabétique).
- **Pour/contre** : (a) simple, indexable, rien à maintenir côté code ; contre : deux champs en lecture seule dans l'entité, nécessite PostgreSQL 12+. (b) pas de migration ; contre : code Criteria plus fragile, non indexable. (c) tri natif ; contre : mapping Hibernate plus lourd. (d) défaut d'usage.
- **Choix** : (a). Tests : tri `priority,desc` = `URGENT, HIGH, MEDIUM, LOW` et tri `status,asc` = `OPEN, IN_PROGRESS, RESOLVED, CLOSED` (ces tests échouent sur l'ancien code, vérifié).
- **Coût** : une migration, deux champs. **Révision** : nouvelle priorité ou nouveau statut = mettre à jour la migration (nouvelle V suivante).

## D-19 — Codes d'erreur et assignation (validé)
- `PATCH` d'un ticket non `OPEN` par un demandeur : **403** (c'est un droit refusé ; le 409 reste réservé aux transitions de statut invalides).
- Assigner un utilisateur inconnu : **404**.
- `PUT /assignee` : le champ `assigneeId` est **obligatoire** (`{}` donne 400) ; `null` explicite désassigne. Conforme au contrat.
- **Révision** : si le frontend ou les utilisateurs ont besoin d'un autre code.

## D-20 — Un admin ne peut pas changer son propre rôle (validé)
- **Contexte** : un admin pouvait se rétrograder ou retirer le dernier admin, ce qui verrouille l'administration (relevé à la relecture).
- **Options** : (a) interdire de changer son propre rôle ; (b) interdire seulement de retirer le dernier admin (comptage en base) ; (c) ne rien ajouter.
- **Pour/contre** : (a) une règle d'une ligne, garantit au moins un admin (un admin n'est rétrogradable que par un autre admin, qui reste). Contre : pour quitter le rôle, il faut un second admin. (b) plus souple ; contre : requête de comptage et risque de course entre deux admins. (c) risque de verrouillage.
- **Choix** : (a), réponse **403** (le contrat figé ne prévoit pas de 409 sur cet endpoint). Redemander son rôle actuel reste accepté (aucun changement).
- **Coût** : une condition et deux tests (le test d'interdiction échoue sur l'ancien code, vérifié). **Révision** : besoin de transférer le rôle d'admin sans second admin.

## D-21 — Désassigner un ticket en cours le remet ouvert (validé)
- **Contexte** : à l'essai, un ticket assigné puis remis à « Personne » restait `IN_PROGRESS` sans assigné, et ne pouvait plus repasser `OPEN` (aucune transition `IN_PROGRESS` -> `OPEN`). Trou de conception : l'assignation passait `OPEN` -> `IN_PROGRESS`, pas l'inverse.
- **Options** : (a) désassigner un ticket `IN_PROGRESS` le remet `OPEN` ; (b) autoriser la transition manuelle `IN_PROGRESS` -> `OPEN` ; (c) ne rien changer.
- **Pour/contre** : (a) état cohérent (en cours = quelqu'un dessus, ouvert = personne), aucun bouton ajouté, contrat OpenAPI inchangé ; contre : le statut « en cours » est perdu à la désassignation. (b) plus de contrôle ; contre : ticket `OPEN` avec assigné possible, incohérent. (c) ticket coincé « en cours » sans assigné.
- **Choix** : (a). Les tickets `RESOLVED` et `CLOSED` gardent leur statut quand on les désassigne.
- **Preuve** : 2 tests backend (`desassignerUnTicketEnCoursLeRemetOuvert` échoue sur l'ancien code, vérifié ; `desassignerUnTicketResoluNeChangePasSonStatut`), 1 test du mock. Le test qui documentait l'ancien comportement (`desassignerGardeLeStatut`) a été remplacé.
- **Coût** : 3 lignes de code. **Révision** : besoin de remettre un ticket « ouvert » à la main sans le désassigner (option b).

## D-22 — Recherche par titre insensible aux accents : extension `unaccent` (appliqué)
- **Contexte** : `ecran` ne trouvait pas « Écran cassé » (constaté sur la base réelle pendant F6).
- **Options** : (a) extension PostgreSQL `unaccent` appelée dans la requête (`unaccent(lower(titre)) LIKE unaccent(motif)`), activée par la migration V3 ; (b) colonne de recherche normalisée en Java et stockée (`title_search`), à garder synchrone ; (c) collation ICU non déterministe ; (d) ne rien changer.
- **Pour/contre** : (a) 1 migration d'une ligne et 3 lignes de code, rien à synchroniser ; contre : dépend d'une extension (incluse dans l'image officielle, « de confiance » depuis PostgreSQL 13), recherche sans index (volume d'un petit projet : sans effet). (b) indexable ; contre : colonne dupliquée à maintenir. (c) pas de fonction dans la requête ; contre : `LIKE` non supporté avec les collations non déterministes. (d) défaut d'usage.
- **Choix** : (a). Le mock du frontend applique la même règle (`normalize('NFD')`, sans diacritiques).
- **Preuve** : 1 test backend et 1 test du mock, qui échouent sur l'ancien code (vérifié). Les caractères spéciaux du `LIKE` (`%`, `_`) restent échappés (test).
- **Coût** : une extension dans la base. **Révision** : gros volume de tickets (passer à (b) avec index), ou hébergement qui interdit `CREATE EXTENSION`.

## D-23 — `/v3/api-docs` réservé aux utilisateurs connectés (appliqué)
- **Contexte** : la description OpenAPI générée par le backend était publique (sans token), alors qu'elle liste toutes les routes. Sans risque sur un poste local, à éviter si l'API sort de la machine.
- **Options** : (a) tout utilisateur authentifié ; (b) ADMIN seulement ; (c) désactiver l'endpoint en production par propriété (`springdoc.api-docs.enabled=false`) ; (d) laisser public.
- **Pour/contre** : (a) une ligne en moins dans la configuration (la règle générale `anyRequest().authenticated()` s'applique), les outils clients peuvent toujours lire le contrat avec un token ; contre : tout compte connecté, y compris un demandeur, peut le lire. (b) plus strict ; contre : règle spéciale en plus, gênante pour un agent qui développe un client. (c) rien n'est exposé ; contre : profil de configuration à gérer, plus de test de cohérence possible en production. (d) exposition inutile.
- **Choix** : (a). Le contrat étant versionné dans `docs/openapi.yaml`, la description générée n'apporte pas de secret ; l'objectif est seulement de ne pas l'offrir aux anonymes. `/actuator/health` reste public (supervision).
- **Preuve** : test `laDescriptionDeLApiExigeUneAuthentification` (401 sans token, avec jeton invalide ; 200 avec un token), qui échoue sur l'ancienne configuration (vérifié). Le test de cohérence au contrat utilise maintenant un token.
- **Coût** : aucun. **Révision** : besoin d'une documentation publique (Swagger UI, ou rouvrir l'endpoint) ou durcissement en ADMIN seul.

## D-24 — Limite de tentatives de connexion (appliqué)
- **Contexte** : `POST /api/auth/login` n'avait aucune limite : force brute possible sur un compte ou depuis une adresse.
- **Options** : (a) compteur en mémoire dans l'application, par IP et par compte ; (b) bibliothèque (Bucket4j) ; (c) limitation au niveau du reverse proxy ; (d) rien.
- **Pour/contre** : (a) aucune dépendance, une classe de ~80 lignes testable avec une horloge fictive ; contre : état perdu au redémarrage et non partagé entre instances. (b) plus riche mais une dépendance de plus pour un seul endpoint. (c) hors du dépôt, non testable ici.
- **Choix** : (a), fenêtre glissante : 10 tentatives par minute par IP et par compte (e-mail normalisé, même inexistant). Au-delà : 429 `ProblemDetail` avec `Retry-After`. Réglable avec `LOGIN_RATE_LIMIT_MAX` et `LOGIN_RATE_LIMIT_WINDOW`. Les tentatives refusées ne prolongent pas le blocage.
- **Preuve** : 6 tests unitaires (limite, comptes depuis plusieurs IP, fin de fenêtre, délai de `Retry-After`, refus non cumulatifs) et 1 test d'intégration (4e tentative -> 429).
- **Coût** : l'IP est celle de la connexion directe (`getRemoteAddr`) ; derrière un proxy, activer la gestion des en-têtes `X-Forwarded-For` de Spring (`server.forward-headers-strategy`). **Révision** : plusieurs instances (passer à un compteur partagé, par exemple Redis).

---
