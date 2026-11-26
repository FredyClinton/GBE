# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**GBE** (Gestion Budgétaire Électronique) is the backend API for the electronic budget management system of the
Ministère des Finances (MINFI) of Cameroon. It manages budget credits (AE/CP), user mandates, and financial workflows
across administrative sections and programmes. Code, comments, enums, commit messages and error messages are in French.

A frontend (localhost:3000 / Vercel) consumes this API: **never change existing URLs or response shapes** without
coordinating.

## Commands

```bash
docker-compose up -d             # PostgreSQL 17 on host port 5433 (db gbe_db, user/pass: username/password)
./mvnw spring-boot:run           # Start dev server on :8080 (profile "dev")
./mvnw clean package -DskipTests # Build without tests
./mvnw test                      # All tests (Docker required: integration test uses Testcontainers)
./mvnw test -Dtest=ClassName     # Single test class
./mvnw test -Dtest=ClassName#method
```

DB settings come from env vars `DB_URL`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, read from a local `.env`
file (`spring.config.import: optional:file:.env[.properties]`); see `.env.example` (also lists prod-only variables).

Swagger UI: `http://localhost:8080/swagger-ui.html`.

**API documentation (required on every route):** each controller has `@Tag(name = OpenApiTags.X)` (names and display
order live in `common/config/OpenApiTags` + `OpenApiConfig`; every referentiel controller, read or admin, uses a
`Référentiel · …` tag). Each route has `@Operation(summary = "...", description = "phrase. " + "phrase.")` in French,
`@ApiResponses({ @ApiResponse(responseCode = "...", description = "...") })` with the success code and each error case
(403 = permission / scope, 404 = not found, …), and `@Parameter(description = ..., required = true)` on path variables
(also on optional query filters). `GbeApplicationTests.documentationOpenApi_routesDocumenteesEtReferentielGroupe` fails
if a route has no summary or an undeclared tag.

**Controller return types:** every route returns `ResponseEntity<T>` (no `@ResponseStatus`): `ResponseEntity.ok(...)`,
`ResponseEntity.status(HttpStatus.CREATED).body(...)` for creations, `ResponseEntity<Void>` +
`ResponseEntity.noContent().build()` for 204. The JSON body is the same DTO as before.

## Architecture

**Stack:** Spring Boot 4.0.3 · Java 17 · PostgreSQL · Flyway · Spring Security + JWT (jjwt, RSA) · Spring Data JPA ·
Lombok · MapStruct · SpringDoc OpenAPI · TOTP (`dev.samstevens.totp`) · Testcontainers

**Package root:** `gov.cmr.minfi.db.gbe.app`

### Modules

| Module                  | Purpose                                                                                 |
|-------------------------|-----------------------------------------------------------------------------------------|
| `security/`             | `SecurityConfig`, `JwtService`, `JwtFilter`, `KeyUtils` (RSA PEM loading)               |
| `identite/auth/`        | Login, JWT issuance, TOTP MFA (`tfa/`)                                                  |
| `identite/user/`        | `User` entity (implements `UserDetails`)                                                |
| `identite/agent/`       | Government agent records                                                                |
| `identite/fournisseur/` | `Fournisseur` (external supplier, linked 1-1 to a `User` with `ROLE_FOURNISSEUR`, no Agent, no Mandat) and its `CoordonneeBancaire` (RIB only, 23 chars). Created by admin under `/api/v1/admin/fournisseurs`; the supplier reads `/api/v1/fournisseurs/moi`. RIB CRUD: admin under `/admin/fournisseurs/{id}/ribs` (`MANAGE_USERS`), supplier under `/fournisseurs/moi/ribs` (own RIBs only, another supplier's RIB is 404); a RIB used by an offer (part of its seal) can be neither modified nor removed (`RIB_UTILISE`) |
| `identite/mandat/`      | User ↔ Section/Programme assignments; `MandatScopeValidator`                            |
| `identite/iam/`         | `RoleSysteme` enum (with default permissions), `Permission` enum, `Role` entity         |
| `referentiel/`          | Master data, one sub-package per domain: `exercice`, `administratif` (Section, Chapitre), `programmatique` (Programme → Action → Activite → Tache; an activité/tâche copies programme, section and exercice from its parent, never from the request; a parent with children cannot be deleted), `economique` (NatureEconomique), `matiere` (plain catalogue: reference + libelle, deliberately not linked to NatureEconomique; read under `/api/v1/referentiel/matieres`, CRUD under `/api/v1/admin/matieres`; a matière used by a need line cannot be deleted, `MATIERE_UTILISEE`), `taxe` (TVA / IR rates, read under `/api/v1/referentiel/taxes`, `PUT /api/v1/admin/taxes/{code}`), `fonctionnel` (`ClasseFonctionnelle`: code, labels, exercice like natures / activités, code unique per exercice, no hierarchy, not attached to anything yet; read under `/api/v1/referentiel/classes-fonctionnelles` and `/exercice/{id}/classes-fonctionnelles`, CRUD under `/api/v1/admin/classes-fonctionnelles`)), `procedure` (`ProcedureDepense`: the 12 official expense procedures, 3-digit code, optional `typeActe`; read under `/api/v1/referentiel/procedures-depense`, CRUD under `/api/v1/admin/procedures-depense`; a procedure used by a need keeps its code and form and cannot be deleted, deactivate it). `ReferentielMapper` is shared. |
| `budget/credit/`        | `CreditBudgetaire` — core budget entity and its state machine                           |
| `budget/depense/soumission/` | `Soumission` + `LigneSoumission` (UC03) under `/api/v1/soumissions` (`SOUMISSIONNER`, supplier sees only his own via `FournisseurConnecte`): full offer (one price per need line), HT computed, one per supplier and need, editable until the deadline, chosen RIB, SHA-256 seal |
| `budget/depense/engagement/` | `ActeJuridique` (UC04) under `/api/v1/actes` (`ENGAGE_DEPENSE` + scope of the need): built by `ActeJuridiqueFactory` from an `ATTRIBUEE` need and its `RETENUE` offer (amounts, supplier, RIB, lines copied), one `FormeActeStrategie` bean per `TypeActe` holds the form's behaviour (only `StrategieBonDeCommande` today; the form is chosen by TTC thresholds from table `seuils_forme_acte` via `EchelleFormesActe`: BCA < 5 M, LC < 50 M, marché above, a lower form is refused, a required but missing form gives `FORME_ACTE_REQUISE_NON_DISPONIBLE`; number `BCA-A<code exercice><code section><5-digit order per exercice>`, `appliquerDonnees`) while the form's data live in their own entity linked 1-1 to the act by composition (`forme/BonDeCommande`: delay in months, devis reference, barcode/QR later), TTC in words (`common/texte/MontantEnLettres`); `PROJET` editable (objet + form data) → `SOUMIS_CONTROLE` with the credit line deduced from the need's imputation; lot 2d: `PATCH /{id}/signer` (`SIGNER_ACTE`; `VISE_CF → SIGNE_ORDONNATEUR → NOTIFIE_PRESTATAIRE` in one transaction, signer and dates traced), `PATCH /{id}/annuler` (motif; from VISE_CF/SIGNE/NOTIFIE, reservation `ANNULEE` and AE released); the supplier reads his notified acts under `/api/v1/fournisseurs/moi/actes` (`ActeFournisseurController`, credit line and reservation hidden) |
| `budget/depense/controle/`   | `Visa` (UC06 including UC07/UC08) under `/api/v1/actes/{id}/visas`: one transactional CF decision (`VISA_CFI`; a favourable one also needs `RESERVER_CREDIT` and `QUITUS_NATURE`). FAVORABLE → `ReservationCredit` (AE consumed for the act's TTC) + quitus reference + act `VISE_CF`; DEFAVORABLE_REJET → act back to `PROJET`; SUSPENDU_RESERVES → act stays submitted (motif required for both) |
| `budget/depense/taxe/`       | `CalculTaxe` extension point (future tax methods by need type, plan §4.4); today `TvaEtIrParametres`: TVA and IR applied to HT with the rates of table `taxes`, TTC = HT + TVA, net à payer = TTC − TVA − IR (the supplier no longer enters a TTC) |
| `budget/depense/besoin/`     | `ExpressionBesoin` + `LigneBesoin` (UC01) under `/api/v1/besoins` (paginated list, filtered by mandate scope in SQL); public read-only consultation of open needs (UC02) under `/api/v1/public/besoins`; no price, attached to a Tache (exercice/section/programme copied), a Chapitre of the same section (issuer), a beneficiary Chapitre (optional, defaults to the issuer) and a NatureEconomique; an optional `ProcedureDepense` (only active ones with a `typeActe`, i.e. 001/002/004, for now; it becomes the requested act form, `ExpressionBesoin.formeActeDemandee`); state machine in the entity; soft delete via `@SQLRestriction("supprime = false")`; lot 2a: after closing, `PATCH /{id}/attribuer` (one offer RETENUE, the others NON_RETENUE, unique partial index) or `/{id}/infructueux` (offers stay DEPOSEE); the ordonnateur reads the offers under `/{id}/soumissions` at any time |
| `notification/`         | In-app inbox under `/api/v1/notifications` (any authenticated user, own notifications only: paginated list, unread count, mark read). Written by `NotificationListener` from domain events (`ActeNotifieEvent`, `ActeAnnuleEvent`, `DecisionCfEvent`) synchronously, in the business transaction. No e-mail / real time yet (SSE planned) |
| `admin/`                | Admin-only endpoints (user creation, role listing)                                      |
| `common/`               | `BaseEntity` auditing, `BusinessException`/`ErrorCode`, `ApplicationExceptionHandler`, configs (CORS + beans in `BeansConfig`, incl. a `Clock` to inject for business dates), `reference/ReferenceGenerator` (atomic `PREFIX-YEAR-00001` numbering) |

### Module conventions

Each module: `Entity`, `XxxRepository`, `XxxService` interface + `impl/XxxServiceImpl`, `XxxController`, MapStruct
`XxxMapper`, and a single `dto/` package for requests and responses. Controllers never use repositories directly.
Read-only services are annotated `@Transactional(readOnly = true)`.

Read-only referentiel endpoints are split across several controllers that all share the prefix `/api/v1/referentiel`
(e.g. `/sections/{id}/programmes` lives in `ProgrammeController`). Programme CRUD is separate, under
`/api/v1/admin/programmes` (`ProgrammeAdminController`: exercice and section code copied from the section, 3-digit code
unique per exercice; a programme used by actions, activités, tâches, credits, needs or mandates cannot be deleted nor
change code or section, only its labels, see `ProgrammeRepository.estUtilise`); same for `/api/v1/admin/actions`,
`/api/v1/admin/activites`, `/api/v1/admin/taches` and `/api/v1/admin/matieres` (all `MANAGE_USERS`).

### Authorization (two levels)

1. *Endpoint level*: `@EnableMethodSecurity` + `@PreAuthorize("hasAuthority('<PERMISSION>')")` on controllers.
   Authorities come from `User.getAuthorities()`: the user's `Role` name (`ROLE_<RoleSysteme>`) plus
   `User.grantedPermissions` (names of `Permission` values).
2. *Data scope level*: a `Mandat` links a `User` to a `Section` (optionally a `Programme`) with a `RoleSysteme` and a set
   of `Permission`s (initialised from `RoleSysteme.getDefaultPermissions()`). Services call `MandatScopeValidator`
   (`checkAccessCredit`, `checkAccessCreditWithPermission`, `checkSectionAccess`, `getProgrammeIdsAutorises`; for
   non-credit objects `checkAccessPerimetre(sectionId, programmeId, permission)` and `perimetreCourant()` to filter lists).
   Rule: a MINISTRE mandate without a programme covers the whole section; every other mandate covers only its programme.
3. *External roles* (`RoleSysteme.isExterne()`, today only `FOURNISSEUR`) never hold a mandate
   (`Mandat.initialiserPermissionsDepuisRole` refuses them, `/admin/users` too): `UserServiceImpl.loadUserByUsername`
   grants them the role's default permissions directly.

A `@PreAuthorize` refusal returns **403** `ACCES_REFUSE_PERMISSION` (handled in `ApplicationExceptionHandler`; before,
the generic handler turned it into a 500).

### Budget state machine

Lives in the `CreditBudgetaire` entity (implements `StatutTransitionable`, `AEManageable`, `CPManageable`); each
transition calls `validerTransition(...)` and throws `BusinessException(TRANSITION_STATUT_INVALIDE)` on illegal moves.
- A credit line funds many expenses: the Dépense module consumes AE at reservation (CF visa), releases them when a
  visa'd act is cancelled, and consumes CP at ordonnancement. Statuses only block a line.
- Statuses: `DISPONIBLE`, `CANTONNE`, `SUSPENDU`, `ANNULE` (`ENGAGE`/`SOLDE` and the `engager`/`solder` routes were
  removed in V10).
- `DISPONIBLE ⇄ CANTONNE`, `DISPONIBLE ⇄ SUSPENDU` (`suspendre` / `debloquer`)
- `DISPONIBLE|CANTONNE|SUSPENDU → ANNULE`, refused while AE or CP are consumed
  (`CREDIT_ANNULATION_CREDITS_CONSOMMES`); `ANNULE` is terminal.
- `consommerAE/CP` require a `DISPONIBLE` credit (else `CREDIT_NON_CONSOMMABLE`) and an amount within the available
  balance; `libererAE/CP` refuse more than the consumed amount (allowed on a blocked credit). All amounts must be > 0.

Covered by `CreditBudgetaireTest`. Keep it in sync when adding transitions.

### Errors, auditing, auth flow

- Throw `BusinessException(ErrorCode.XXX, args...)` from services; add new codes to `ErrorCode`.
- Entities extend `BaseEntity` (UUID string id, `createdDate/By`, `lastModifiedAt/By`), filled by `JpaConfig` +
  `ApplicatorAuditoreAware`.
- Password login always returns a short-lived MFA token (never access tokens); MFA is mandatory. `firstLogin = true`:
  the response also carries the QR code (secret generated at login if missing) and `/setup-mfa` enables MFA, sets
  `firstLogin = false` and returns the tokens; afterwards `/verify` exchanges MFA token + TOTP code for access + refresh
  tokens. `firstLogin` is about MFA setup only and does not force a password change (the user changes it, when he wants, with
  `POST /api/v1/users/me/password`). `GET /api/v1/users/me` returns the same `UserContext` as the login, re-read from
  the database (`UserService.getProfil`, also used by the login so both stay identical). TOTP parameters (SHA1, 6 digits,
  30 s) live in one place in `TwoFactorAuthenticationService`, shared by the QR code and the verifier. Locked account /
  expired password at login give 401 `ERR_USER_LOCKED` / `ERR_CREDENTIALS_EXPIRED`.
- `POST /auth/refresh` (`JwtService.extraireSujetRefreshToken`): returns a new access token and the same refresh token.
  A malformed, expired or wrong-type token (access/MFA), or an account deleted, disabled or locked since login, gives
  401 `REFRESH_TOKEN_INVALIDE`; a missing token gives 400.
- `JwtFilter` authenticates **only access tokens** (`JwtService.extraireSujetAccessToken` checks signature, expiry and
  `token_type = ACCES_TOKEN`): an MFA token (password only, no TOTP) or a refresh token never opens the API. An invalid
  token or a deleted account leaves the request anonymous (protected route → 403 as without a token, public routes
  still work); never throw from the filter.

### Configuration and profiles

- `application.yaml` (common), `application-dev.yaml` (active by default), `application-prod.yaml`
  (`SPRING_PROFILES_ACTIVE=prod`).
- JWT keys: `app.security.jwt.private-key` / `public-key` are Spring `Resource`s. In dev they are
  `classpath:keys/local-only/*.pem`, which is committed to the repo and therefore **dev only**. In prod they come from
  `JWT_PRIVATE_KEY_PATH` / `JWT_PUBLIC_KEY_PATH`.
- CORS: `app.cors.allowed-origins` (comma-separated, no trailing `/`), wired into Spring Security via `.cors()` so
  preflight requests pass before authentication.
- Public routes: `/api/v1/auth/**` and Swagger (`PUBLIC_URLS` in `SecurityConfig`), plus **GET only** on
  `/api/v1/public/**` (`PUBLIC_GET_URLS`).

### Pagination

Lists that can grow return `common/pagination/PageResponse` (`content`, `page` from 0, `size`, `totalElements`,
`totalPages`), never Spring's `Page` JSON. Query params `page`, `size` (default 20, capped at 100 in `application.yaml`),
`sort=prop,asc|desc`; services restrict sortable properties with `Tris.verifier` (else 400 `TRI_INVALIDE`). Mandate
scope must be applied in the query (`MandatScopeValidator.perimetreCourant()` → `Perimetre`), not by filtering a page.

### Database (Flyway)

The schema is owned by Flyway (`src/main/resources/db/migration`); Hibernate only runs `ddl-auto: validate`.
- `V1__schema_initial.sql`: schema; `V2__donnees_referentiel_2026.sql`: 2026 reference data;
  `V3__roles_et_admin_initial.sql`: the 7 `ROLE_*` roles plus the initial super-admin `admin@gbe.cm` / `Admin@1234`
  (`first_login = true`). It is idempotent.
  `V4__contrainte_unicite_imputation_credit.sql`: unique constraint `uk_credit_imputation`.
  `V5__nature_economique_credit.sql`: adds `credit_budgetaire.nature_economique_id`. The imputation becomes
  exercice + section + programme + action + chapitre + nature économique (`UNIQUE NULLS NOT DISTINCT`). The column is
  NULL for credits created before V5, and the API requires it on creation.
  `V6__supprimer_table_engagement_orpheline.sql`: drops the orphan `engagement` table left by an abandoned draft.
  `V7__rattacher_natures_exercice_2026.sql`: links the natures économiques to the 2026 exercice.
  `V8__roles_et_permissions_depense.sql`: roles `FOURNISSEUR` / `COMPTABLE_MATIERE`, new permissions, and existing
  mandates aligned on the role defaults. **The `CHECK` constraints on `mandat.role_systeme` and
  `mandat_permissions.permission` list the enum values: adding a `RoleSysteme` or `Permission` needs a migration that
  rebuilds them** (checked by `GbeApplicationTests`).
  `V9__referentiel_matiere.sql`: table `matieres`.
  `V10__retirer_statuts_engage_solde_credit.sql`: `ENGAGE`/`SOLDE` credits become `DISPONIBLE`; rebuilds
  `credit_budgetaire_statut_check` (same rule as above: a `StatutCredit` change needs a migration).
  `V11__referentiel_activites_taches.sql`: tables `activites` and `taches` (code unique within the parent).
  `V12__liquidation_par_ordonnateur.sql`: `LIQUIDER_DEPENSE` moves from COMPTABLE to ORDONNATEUR/MINISTRE mandates.
  `V13__fournisseurs.sql`: tables `fournisseurs` (NIU unique, `user_id` unique) and `coordonnees_bancaires`.
  `V14__telephone_fournisseur.sql`: company `telephone` on `fournisseurs` (the representative's phone stays on `users`).
  `V15__expressions_besoin.sql`: `compteurs_reference`, `expressions_besoin`, `lignes_besoin`.
  `V16__soumissions.sql`: `soumissions`, `lignes_soumission`.
  `V17__attribution_besoin.sql`: `date_decision` on needs and offers, one `RETENUE` offer per need.
  `V18__taxes.sql`: table `taxes` (TVA 19.25, IR 5.5; `taxes_code_check` lists `CodeTaxe`), tax amounts on `soumissions`.
  `V19__actes_juridiques.sql`: `actes_juridiques` (one per need and per offer; CHECKs list `TypeActe` and `StatutActe`).
  `V20__controle_cf.sql`: `visas`, `reservations_credit` (one per act, linked to the credit line).
  `V21__bons_de_commande.sql`: BCA-specific data moved out of `actes_juridiques` into `bons_de_commande`.
  `V22__beneficiaire_besoin.sql`: `expressions_besoin.beneficiaire_id` (a Chapitre, defaults to the issuing chapitre).
  `V23__signature_notification_acte.sql`: signer, signature / notification / cancellation dates on `actes_juridiques`.
  `V24__notifications.sql`: table `notifications` (`notifications_type_check` lists `TypeNotification`).
  `V25__permission_signer_acte.sql`: permission `SIGNER_ACTE` (ORDONNATEUR / MINISTRE defaults, CHECK rebuilt, existing mandates and super-admin aligned).
  `V26__seuils_forme_acte.sql`: table `seuils_forme_acte` (TTC ceilings, exclusive: BCA 5 000 000, LC 50 000 000, marché none; CHECK lists `TypeActe`).
  `V27__codes_programme_sans_prefixe.sql`: programme codes lose the `60.` prefix (`60.181` → `181`); the copies in
  `actions.code_programme` and `credit_budgetaire.code_imputation` are aligned.
  `V28__codes_action_numero_seul.sql`: an action code becomes its number alone (`60.181.2 ` → `2`, unique within the
  programme), `credit_budgetaire.code_imputation` aligned.
  `V29__codes_chapitre_sans_section.sql`: a chapitre code loses its section prefix (`2033000035` → `33000035`, unique
  only within the section), `credit_budgetaire.code_imputation` aligned; 9 codes in scientific notation left as is.
  `V30__classification_fonctionnelle.sql`: the empty `classe_fonctionnelle` table becomes code + labels + exercice
  (unique code per exercice). `V31__donnees_classification_fonctionnelle_2026.sql`: 17 sample COFOG classes for 2026
  (e.g. `0112` Affaires financières et fiscales), to be completed with the official nomenclature.
  `V32__procedures_depense.sql`: table `procedures_depense` (12 official procedures, `type_acte` CHECK lists `TypeActe`)
  and `expressions_besoin.procedure_id` (nullable).
  `V33__donnees_matieres.sql`: starter catalogue of 39 matières (`FB-`, `INF-`, `MOB-`, `ENT-`, `CAR-`, `SRV-` references).
- Any entity change needs a new `V<n>__description.sql`. Never edit an applied migration.
- Pre-Flyway databases get a baseline at version 2 (`baseline-on-migrate`), so only V3+ run on them.

### Tests

- `CreditBudgetaireTest`, `MandatScopeValidatorTest`, `CreditBudgetaireServiceImplTest`, `ActiviteTacheServiceImplTest`:
  plain unit tests (Mockito, no Spring context). Surefire reports `@Nested` classes under their `@DisplayName` / `$Inner` name.
- If tests fail with « Unresolved compilation problem », an IDE (Eclipse compiler) wrote stale classes into `target/`: run `./mvnw clean test`.
- `GbeApplicationTests`: full context on a Testcontainers `postgres:17.9`. It checks the migrations, auth on protected
  routes, CORS preflight and the initial admin login. To call a protected route, build a token with
  `jwtService.generateAccessToken(email)` (no TOTP needed), e.g. the supplier end-to-end test.

### Docs

**Work in progress: the Dépense module.** The plan, its lots, the open questions and the decision log are in
`docs/module-depense.md`. Read it before working on this module, and update it (lot status, decisions, log) after each
step. Anything deliberately postponed goes in its §7 « Reporté » (with its source), never only in chat.

Functional analysis (LaTeX report, UML use-case diagrams in draw.io) is in `docs/analyse-fonctionnelle/`;
domain model/lifecycle diagram in `docs/modele-metier-et-cycle-de-vie.drawio`.
