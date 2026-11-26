package gov.cmr.minfi.db.gbe.app;

import gov.cmr.minfi.db.gbe.app.budget.credit.StatutCredit;
import gov.cmr.minfi.db.gbe.app.identite.iam.permission.Permission;
import gov.cmr.minfi.db.gbe.app.identite.iam.role.RoleRepository;
import gov.cmr.minfi.db.gbe.app.identite.iam.role.RoleSysteme;
import gov.cmr.minfi.db.gbe.app.referentiel.administratif.SectionRepository;
import gov.cmr.minfi.db.gbe.app.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.jayway.jsonpath.JsonPath;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Démarre l'application complète sur un PostgreSQL éphémère (Testcontainers, Docker requis) :
 * vérifie que les migrations Flyway s'appliquent et que le modèle JPA les valide (ddl-auto=validate).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class GbeApplicationTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17.9");

    private final MockMvc mockMvc;
    private final SectionRepository sectionRepository;
    private final RoleRepository roleRepository;
    private final JdbcTemplate jdbcTemplate;
    private final JwtService jwtService;

    /** Injection par constructeur ({@link TestConstructor} en mode ALL : aucune annotation d'injection). */
    GbeApplicationTests(final MockMvc mockMvc, final SectionRepository sectionRepository,
                        final RoleRepository roleRepository, final JdbcTemplate jdbcTemplate,
                        final JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.sectionRepository = sectionRepository;
        this.roleRepository = roleRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.jwtService = jwtService;
    }

    /**
     * Documentation Swagger : chaque route a un résumé et un tag déclaré dans OpenApiConfig (ordre d'affichage),
     * et toutes les routes du référentiel, consultation comme administration, sont groupées sous « Référentiel · ».
     */
    @Test
    void documentationOpenApi_routesDocumenteesEtReferentielGroupe() throws Exception {
        final String json = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        final List<String> tagsDeclares = JsonPath.read(json, "$.tags[*].name");
        assertThat(tagsDeclares).startsWith("Authentification", "Mon compte");
        assertThat(tagsDeclares.stream().filter(t -> t.startsWith("Référentiel · "))).hasSize(9);

        final Map<String, Map<String, Map<String, Object>>> paths = JsonPath.read(json, "$.paths");
        final List<String> referentielAdmin = List.of("/api/v1/admin/actions", "/api/v1/admin/activites",
                "/api/v1/admin/taches", "/api/v1/admin/matieres", "/api/v1/admin/taxes");
        paths.forEach((chemin, operations) -> operations.forEach((methode, operation) -> {
            final String route = methode.toUpperCase() + " " + chemin;
            assertThat(operation.get("summary")).as("résumé de %s", route).isNotNull();
            @SuppressWarnings("unchecked") final List<String> tags = (List<String>) operation.get("tags");
            assertThat(tags).as("tags de %s", route).hasSize(1);
            assertThat(tagsDeclares).as("tag déclaré pour %s", route).contains(tags.get(0));
            if (chemin.startsWith("/api/v1/referentiel") || referentielAdmin.stream().anyMatch(chemin::startsWith)) {
                assertThat(tags.get(0)).as("groupe de %s", route).startsWith("Référentiel · ");
            }
        }));

        // Schémas triés par domaine (ordre des tags), puis par ordre alphabétique
        final List<String> schemas = new java.util.ArrayList<>(
                JsonPath.<Map<String, Object>>read(json, "$.components.schemas").keySet());
        assertThat(schemas.indexOf("AuthenticationRequest")).isLessThan(schemas.indexOf("ChapitreResponse"));
        assertThat(schemas.indexOf("ChapitreResponse")).isLessThan(schemas.indexOf("ExpressionBesoinRequest"));
        assertThat(schemas.indexOf("ExpressionBesoinRequest")).isLessThan(schemas.indexOf("ExpressionBesoinResponse"));
        assertThat(schemas.indexOf("ExpressionBesoinResponse")).isLessThan(schemas.indexOf("ActeJuridiqueResponse"));
        assertThat(schemas.indexOf("ActeJuridiqueResponse")).isLessThan(schemas.indexOf("NotificationResponse"));
    }

    /** Renouvellement : seul un jeton de rafraîchissement valide d'un compte actif donne un nouveau jeton d'accès. */
    @Test
    void renouvellementJeton_refuseLesJetonsInvalidesEn401() throws Exception {
        final String refresh = jwtService.generateRefreshToken("admin@gbe.cm");
        mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").value(refresh));

        final long expirationInitiale = jwtService.getRefreshTokenExpiration();
        final String expire;
        try {
            jwtService.setRefreshTokenExpiration(-60_000);
            expire = jwtService.generateRefreshToken("admin@gbe.cm");
        } finally {
            jwtService.setRefreshTokenExpiration(expirationInitiale);
        }
        for (String invalide : List.of("pas-un-jwt", expire,
                jwtService.generateAccessToken("admin@gbe.cm"), jwtService.generateMfaToken("admin@gbe.cm"),
                jwtService.generateRefreshToken("inconnu@gbe.cm"))) {
            mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"refreshToken\":\"" + invalide + "\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALIDE"));
        }

        mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * Seul un jeton d'accès authentifie : un jeton MFA (mot de passe seul, sans TOTP) ou de rafraîchissement ne doit
     * pas ouvrir l'API. Un jeton invalide rend la requête anonyme : refus comme sans jeton, routes publiques intactes.
     */
    @Test
    void filtreJwt_nAccepteQueLesJetonsDAcces() throws Exception {
        final String route = "/api/v1/referentiel/sections";
        mockMvc.perform(get(route).header("Authorization", "Bearer " + jwtService.generateAccessToken("admin@gbe.cm")))
                .andExpect(status().isOk());
        for (String refuse : List.of(jwtService.generateMfaToken("admin@gbe.cm"),
                jwtService.generateRefreshToken("admin@gbe.cm"), "pas-un-jwt",
                jwtService.generateAccessToken("inconnu@gbe.cm"))) {
            mockMvc.perform(get(route).header("Authorization", "Bearer " + refuse))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/v1/public/besoins").header("Authorization", "Bearer pas-un-jwt"))
                .andExpect(status().isOk());
    }

    @Test
    void migrationsAppliquees_referentielEtRolesCharges() {
        assertThat(sectionRepository.count()).isGreaterThan(1);
        assertThat(roleRepository.findByName("ROLE_ADMIN")).isPresent();
        assertThat(roleRepository.count()).isEqualTo(RoleSysteme.values().length);
        assertThat(roleRepository.findByName("ROLE_FOURNISSEUR")).isPresent();
        assertThat(roleRepository.findByName("ROLE_COMPTABLE_MATIERE")).isPresent();
    }

    @Test
    void naturesEconomiques_rattacheesALExercice2026() {
        final Integer sansExercice = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM natures_economiques WHERE exercice_id IS NULL", Integer.class);
        final Integer sur2026 = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM natures_economiques n JOIN exercice e ON e.id = n.exercice_id
                WHERE e.annee = 2026
                """, Integer.class);
        assertThat(sansExercice).isZero();
        assertThat(sur2026).isGreaterThan(1000);
    }

    @Test
    void contraintesCheck_acceptentToutesLesValeursDesEnumerations() {
        final String roles = jdbcTemplate.queryForObject(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'mandat_role_systeme_check'",
                String.class);
        final String permissions = jdbcTemplate.queryForObject(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'mandat_permissions_permission_check'",
                String.class);
        for (RoleSysteme r : RoleSysteme.values()) {
            assertThat(roles).contains("'" + r.name() + "'");
        }
        for (Permission p : Permission.values()) {
            assertThat(permissions).contains("'" + p.name() + "'");
        }
        final String statuts = jdbcTemplate.queryForObject(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'credit_budgetaire_statut_check'",
                String.class);
        for (StatutCredit st : StatutCredit.values()) {
            assertThat(statuts).contains("'" + st.name() + "'");
        }
        assertThat(statuts).doesNotContain("'ENGAGE'", "'SOLDE'");
        final String taxes = jdbcTemplate.queryForObject(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'taxes_code_check'", String.class);
        for (gov.cmr.minfi.db.gbe.app.referentiel.taxe.CodeTaxe c : gov.cmr.minfi.db.gbe.app.referentiel.taxe.CodeTaxe.values()) {
            assertThat(taxes).contains("'" + c.name() + "'");
        }
        final String typesNotification = jdbcTemplate.queryForObject(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'notifications_type_check'",
                String.class);
        for (gov.cmr.minfi.db.gbe.app.notification.TypeNotification n
                : gov.cmr.minfi.db.gbe.app.notification.TypeNotification.values()) {
            assertThat(typesNotification).contains("'" + n.name() + "'");
        }
        final String typesActe = jdbcTemplate.queryForObject(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'seuils_forme_acte_type_check'",
                String.class);
        for (gov.cmr.minfi.db.gbe.app.budget.depense.engagement.TypeActe ta
                : gov.cmr.minfi.db.gbe.app.budget.depense.engagement.TypeActe.values()) {
            assertThat(typesActe).contains("'" + ta.name() + "'");
        }
        assertThat(jdbcTemplate.queryForList(
                "SELECT type_acte FROM seuils_forme_acte ORDER BY rang", String.class))
                .containsExactly("BON_DE_COMMANDE", "LETTRE_COMMANDE", "MARCHE_PUBLIC");
    }

    @Test
    void superAdminInitial_disposeDeToutesLesPermissions() {
        final List<String> permissions = jdbcTemplate.queryForList("""
                SELECT mp.permission FROM mandat_permissions mp
                JOIN mandat m ON m.id = mp.mandat_id JOIN users u ON u.id = m.user_id
                WHERE u.email = 'admin@gbe.cm'
                """, String.class);
        assertThat(permissions).containsExactlyInAnyOrder(
                Arrays.stream(Permission.values()).map(permission -> permission.name()).toArray(String[]::new));
    }

    @Test
    void contrainteUniciteImputationCredit_inclutLaNatureEconomique() {
        final List<String> colonnes = jdbcTemplate.queryForList("""
                SELECT a.attname
                FROM pg_constraint c
                JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = ANY (c.conkey)
                WHERE c.conname = 'uk_credit_imputation' AND c.contype = 'u'
                """, String.class);
        assertThat(colonnes).containsExactlyInAnyOrder(
                "exercice_id", "section_id", "programme_id", "action_id", "chapitre_id", "nature_economique_id");
    }

    @Test
    void fournisseur_creeParLAdmin_seConnecteSansMandat() throws Exception {
        final String admin = "Bearer " + jwtService.generateAccessToken("admin@gbe.cm");
        mockMvc.perform(post("/api/v1/admin/fournisseurs")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"raisonSociale":"SARL Test","niu":"M000000000001T","telephone":"+237222000001",
                                 "nomRepresentant":"Essomba","prenomRepresentant":"Marie",
                                 "email":"fournisseur.test@exemple.cm","telephoneRepresentant":"+237690000001",
                                 "password":"Temp@1234",
                                 "ribs":["10005 00001 01234567890 12"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ribs[0].rib").value("10005000010123456789012"))
                .andExpect(jsonPath("$.ribs[0].id").isNotEmpty());

        final String fournisseur = "Bearer " + jwtService.generateAccessToken("fournisseur.test@exemple.cm");
        mockMvc.perform(get("/api/v1/fournisseurs/moi").header("Authorization", fournisseur))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.raisonSociale").value("SARL Test"))
                .andExpect(jsonPath("$.telephone").value("+237222000001"))
                .andExpect(jsonPath("$.telephoneRepresentant").value("+237690000001"))
                .andExpect(jsonPath("$.actif").value(true));
        // Pas d'accès aux routes d'administration
        mockMvc.perform(get("/api/v1/admin/fournisseurs").header("Authorization", fournisseur))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCES_REFUSE_PERMISSION"));
        // Un agent n'a pas d'espace fournisseur
        mockMvc.perform(get("/api/v1/fournisseurs/moi").header("Authorization", admin))
                .andExpect(status().isForbidden());

        final Integer mandats = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM mandat m JOIN users u ON u.id = m.user_id
                WHERE u.email = 'fournisseur.test@exemple.cm'
                """, Integer.class);
        assertThat(mandats).isZero();
    }

    @Test
    void creationUtilisateur_avecRoleFournisseur_refusee() throws Exception {
        mockMvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + jwtService.generateAccessToken("admin@gbe.cm"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"agentId":"inconnu","email":"x@exemple.cm","password":"Temp@1234",
                                 "roleSysteme":"FOURNISSEUR","sectionId":"inconnue"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ROLE_EXTERNE_SANS_MANDAT"));
    }

    /** Crée un ordonnateur avec un mandat sur le programme et la permission EXPRIMER_BESOIN ; renvoie son jeton. */
    private String ordonnateur(String email, String telephone, String sectionId, String programmeId) {
        final String userId = UUID.randomUUID().toString();
        final String mandatId = UUID.randomUUID().toString();
        jdbcTemplate.update("""
                INSERT INTO users (id, created_date, first_name, last_name, email, phone_number, password, role_id,
                                   is_enabled, is_account_locked, credentials_expired, is_email_verified,
                                   phone_verified, first_login, mfa_enabled)
                VALUES (?, CURRENT_DATE, 'Test', 'Ordonnateur', ?, ?, 'x',
                        (SELECT id FROM roles WHERE name = 'ROLE_ORDONNATEUR'),
                        true, false, false, false, false, false, false)
                """, userId, email, telephone);
        jdbcTemplate.update("""
                INSERT INTO mandat (id, created_by, created_date, actif, start_mandat, role_systeme,
                                    section_id, programme_id, user_id)
                VALUES (?, 'TEST', CURRENT_DATE, true, CURRENT_DATE, 'ORDONNATEUR', ?, ?, ?)
                """, mandatId, sectionId, programmeId, userId);
        for (String permission : List.of("EXPRIMER_BESOIN", "ENGAGE_DEPENSE")) {
            jdbcTemplate.update("INSERT INTO mandat_permissions (mandat_id, permission) VALUES (?, ?)", mandatId, permission);
        }
        return "Bearer " + jwtService.generateAccessToken(email);
    }

    /**
     * Contrôleur financier mandaté sur un programme : hors MINISTRE, un mandat sans programme ne couvre rien
     * (règle de MandatScopeValidator ; périmètre du CF à confirmer, plan Q30).
     */
    private String controleurFinancier(String email, String telephone, String sectionId, String programmeId) {
        final String userId = UUID.randomUUID().toString();
        final String mandatId = UUID.randomUUID().toString();
        jdbcTemplate.update("""
                INSERT INTO users (id, created_date, first_name, last_name, email, phone_number, password, role_id,
                                   is_enabled, is_account_locked, credentials_expired, is_email_verified,
                                   phone_verified, first_login, mfa_enabled)
                VALUES (?, CURRENT_DATE, 'Test', 'CF', ?, ?, 'x',
                        (SELECT id FROM roles WHERE name = 'ROLE_CONTROLEUR_FINANCIER'),
                        true, false, false, false, false, false, false)
                """, userId, email, telephone);
        jdbcTemplate.update("""
                INSERT INTO mandat (id, created_by, created_date, actif, start_mandat, role_systeme,
                                    section_id, programme_id, user_id)
                VALUES (?, 'TEST', CURRENT_DATE, true, CURRENT_DATE, 'CONTROLEUR_FINANCIER', ?, ?, ?)
                """, mandatId, sectionId, programmeId, userId);
        for (String permission : List.of("VISA_CFI", "RESERVER_CREDIT", "QUITUS_NATURE")) {
            jdbcTemplate.update("INSERT INTO mandat_permissions (mandat_id, permission) VALUES (?, ?)", mandatId, permission);
        }
        return "Bearer " + jwtService.generateAccessToken(email);
    }

    private static String champ(MvcResult resultat, String chemin) throws Exception {
        return JsonPath.read(resultat.getResponse().getContentAsString(), chemin);
    }

    @Test
    void programme_crudParLAdmin_suppressionRefuseeSIlEstUtilise() throws Exception {
        final String admin = "Bearer " + jwtService.generateAccessToken("admin@gbe.cm");
        final Map<String, Object> section = jdbcTemplate.queryForMap(
                "SELECT id, code, exercice_id FROM sections WHERE exercice_id IS NOT NULL ORDER BY id LIMIT 1");

        final String id = champ(mockMvc.perform(post("/api/v1/admin/programmes").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"998\",\"libelleFr\":\"Programme test\",\"sectionId\":\"%s\"}"
                                .formatted(section.get("id"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("998"))
                .andExpect(jsonPath("$.sectionId").value(section.get("id")))
                .andReturn(), "$.id");
        assertThat(jdbcTemplate.queryForObject("SELECT exercice_id FROM programmes WHERE id = ?", String.class, id))
                .isEqualTo(section.get("exercice_id"));

        mockMvc.perform(post("/api/v1/admin/programmes").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"998\",\"libelleFr\":\"Doublon\",\"sectionId\":\"%s\"}"
                                .formatted(section.get("id"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROGRAMME_ALREADY_EXISTS"));

        mockMvc.perform(put("/api/v1/admin/programmes/{id}", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"997\",\"libelleFr\":\"Renommé\",\"sectionId\":\"%s\"}"
                                .formatted(section.get("id"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("997"))
                .andExpect(jsonPath("$.libelleFr").value("Renommé"));

        // Utilisé par une action : suppression et changement de code refusés, libellés modifiables
        mockMvc.perform(post("/api/v1/admin/actions").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codeAction\":\"1\",\"libelleFr\":\"Action test\",\"programmeId\":\"%s\",\"sectionId\":\"%s\",\"exerciceId\":\"%s\"}"
                                .formatted(id, section.get("id"), section.get("exercice_id"))))
                .andExpect(status().isCreated());
        mockMvc.perform(delete("/api/v1/admin/programmes/{id}", id).header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROGRAMME_UTILISE"));
        mockMvc.perform(put("/api/v1/admin/programmes/{id}", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"996\",\"libelleFr\":\"x\",\"sectionId\":\"%s\"}".formatted(section.get("id"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROGRAMME_UTILISE"));
        mockMvc.perform(put("/api/v1/admin/programmes/{id}", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"997\",\"libelleFr\":\"Libellé seul\",\"sectionId\":\"%s\"}".formatted(section.get("id"))))
                .andExpect(status().isOk());

        // Sans dépendance : suppression acceptée
        jdbcTemplate.update("DELETE FROM actions WHERE programme_id = ?", id);
        mockMvc.perform(delete("/api/v1/admin/programmes/{id}", id).header("Authorization", admin))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/admin/programmes/{id}", id).header("Authorization", admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void expressionBesoin_creeeEtPublieeParLOrdonnateur_dansSonPerimetre() throws Exception {
        final Map<String, Object> imputation = jdbcTemplate.queryForMap("""
                SELECT a.id AS action_id, a.programme_id, a.section_id,
                       (SELECT c.id FROM chapitres c WHERE c.section_id = a.section_id LIMIT 1) AS chapitre_id,
                       (SELECT n.id FROM natures_economiques n WHERE n.exercice_id = a.exercice_id LIMIT 1) AS nature_id
                FROM actions a
                WHERE a.section_id IS NOT NULL AND a.exercice_id IS NOT NULL
                  AND EXISTS (SELECT 1 FROM chapitres c WHERE c.section_id = a.section_id)
                ORDER BY a.id LIMIT 1
                """);
        final Map<String, Object> ailleurs = jdbcTemplate.queryForMap(
                "SELECT id AS programme_id, section_id FROM programmes WHERE section_id <> ? LIMIT 1",
                imputation.get("section_id"));

        final String admin = "Bearer " + jwtService.generateAccessToken("admin@gbe.cm");
        final String ordo = ordonnateur("ordo.besoin@minfi.cm", "+237670000001",
                (String) imputation.get("section_id"), (String) imputation.get("programme_id"));
        final String horsPerimetre = ordonnateur("ordo.ailleurs@minfi.cm", "+237670000002",
                (String) ailleurs.get("section_id"), (String) ailleurs.get("programme_id"));

        // Référentiel : activité, tâche, matière (par l'admin)
        final String activiteId = champ(mockMvc.perform(post("/api/v1/admin/activites").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"T01\",\"libelle\":\"Activité test\",\"actionId\":\"%s\"}"
                                .formatted(imputation.get("action_id"))))
                .andExpect(status().isCreated()).andReturn(), "$.id");
        final String tacheId = champ(mockMvc.perform(post("/api/v1/admin/taches").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"T01\",\"libelle\":\"Tâche test\",\"activiteId\":\"%s\"}"
                                .formatted(activiteId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.programmeId").value(imputation.get("programme_id")))
                .andReturn(), "$.id");
        final String matiereId = champ(mockMvc.perform(post("/api/v1/admin/matieres").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reference\":\"PAP-A4-TEST\",\"libelle\":\"Papier A4\"}"))
                .andExpect(status().isCreated()).andReturn(), "$.id");

        final String corps = """
                {"objet":"Fournitures de bureau","dateClotureSoumission":"2099-01-01T12:00:00",
                 "tacheId":"%s","chapitreId":"%s","natureEconomiqueId":"%s",
                 "lignes":[{"matiereId":"%s","quantiteDemandee":10,"specifications":"rames de 500 feuilles"}]}
                """.formatted(tacheId, imputation.get("chapitre_id"), imputation.get("nature_id"), matiereId);

        // Hors périmètre : création refusée
        mockMvc.perform(post("/api/v1/besoins").header("Authorization", horsPerimetre)
                        .contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCES_REFUSE_HORS_PERIMETRE"));

        final String besoinId = champ(mockMvc.perform(post("/api/v1/besoins").header("Authorization", ordo)
                        .contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("BROUILLON"))
                .andExpect(jsonPath("$.reference").value(org.hamcrest.Matchers.startsWith("EB-2026-")))
                .andExpect(jsonPath("$.lignes[0].numeroOrdre").value(1))
                .andReturn(), "$.id");

        mockMvc.perform(patch("/api/v1/besoins/{id}/publier", besoinId).header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("PUBLIEE"));
        mockMvc.perform(patch("/api/v1/besoins/{id}/cloturer", besoinId).header("Authorization", ordo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BESOIN_CLOTURE_PREMATUREE"));

        // Lecture : dans le périmètre oui, ailleurs non
        mockMvc.perform(get("/api/v1/besoins").param("statut", "PUBLIEE").param("size", "5")
                        .header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == '%s')]".formatted(besoinId)).exists())
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/besoins").header("Authorization", horsPerimetre))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/besoins").param("sort", "objet,asc").header("Authorization", ordo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TRI_INVALIDE"));
        mockMvc.perform(get("/api/v1/besoins/{id}", besoinId).header("Authorization", horsPerimetre))
                .andExpect(status().isForbidden());

        // Consultation publique (UC02) : sans jeton, recherche par mot-clé sur les matières
        mockMvc.perform(get("/api/v1/public/besoins").param("motCle", "PAPIER A4").param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == '%s')]".formatted(besoinId)).exists())
                .andExpect(jsonPath("$.content[0].tacheId").doesNotExist())
                .andExpect(jsonPath("$.content[0].lignes").doesNotExist())
                .andExpect(jsonPath("$.size").value(100));
        mockMvc.perform(get("/api/v1/public/besoins").param("motCle", "introuvable-xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/public/besoins").param("dateLimiteAvant", "2098-12-31T00:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == '%s')]".formatted(besoinId)).doesNotExist());
        mockMvc.perform(get("/api/v1/public/besoins/{id}", besoinId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reference").value(org.hamcrest.Matchers.startsWith("EB-2026-")))
                .andExpect(jsonPath("$.structureEmettrice").isNotEmpty())
                .andExpect(jsonPath("$.lignes[0].matiereLibelle").value("Papier A4"));
        // La consultation publique est en lecture seule
        mockMvc.perform(post("/api/v1/public/besoins").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());

        // Procédure de dépense : seules celles qui produisent un acte (001, 002, 004) sont acceptées pour l'instant
        final String lettreCommande = jdbcTemplate.queryForObject(
                "SELECT id FROM procedures_depense WHERE code = '002'", String.class);
        final String autorisation = jdbcTemplate.queryForObject(
                "SELECT id FROM procedures_depense WHERE code = '003'", String.class);
        mockMvc.perform(post("/api/v1/besoins").header("Authorization", ordo).contentType(MediaType.APPLICATION_JSON)
                        .content(corps.replace("\"lignes\"", "\"procedureId\":\"" + autorisation + "\",\"lignes\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROCEDURE_NON_CHOISISSABLE"));

        // Brouillon supprimé logiquement : il disparaît mais reste en base
        final String brouillonId = champ(mockMvc.perform(post("/api/v1/besoins").header("Authorization", ordo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corps.replace("\"lignes\"", "\"procedureId\":\"" + lettreCommande + "\",\"lignes\"")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.procedureCode").value("002"))
                .andExpect(jsonPath("$.procedureLibelle").value("LETTRE COMMANDE"))
                .andReturn(), "$.id");
        // Un brouillon n'est pas visible du public
        mockMvc.perform(get("/api/v1/public/besoins/{id}", brouillonId)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/besoins/{id}", brouillonId).header("Authorization", ordo))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/besoins/{id}", brouillonId).header("Authorization", ordo))
                .andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("SELECT supprime FROM expressions_besoin WHERE id = ?",
                Boolean.class, brouillonId)).isTrue();
        // Une matière utilisée par un besoin ne se supprime pas
        mockMvc.perform(delete("/api/v1/admin/matieres/{id}", matiereId).header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MATIERE_UTILISEE"));
        // V33 : catalogue de départ
        mockMvc.perform(get("/api/v1/referentiel/matieres").header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.reference == 'FB-001')].libelle")
                        .value("Papier A4 80 g, rame de 500 feuilles"));
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM matieres WHERE created_by = 'SYSTEM'",
                Integer.class)).isEqualTo(39);
        // Une procédure utilisée (même par un besoin supprimé) ne se supprime pas
        mockMvc.perform(delete("/api/v1/admin/procedures-depense/{id}", lettreCommande).header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROCEDURE_UTILISEE"));
    }

    /** Fournisseur créé par l'admin avec un RIB ; renvoie [jeton, id du RIB]. */
    private String[] fournisseurAvecRib(String niu, String email, String telephone, String rib) throws Exception {
        final String admin = "Bearer " + jwtService.generateAccessToken("admin@gbe.cm");
        final MvcResult r = mockMvc.perform(post("/api/v1/admin/fournisseurs").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"raisonSociale":"SARL %1$s","niu":"%1$s","telephone":"+237222%3$s",
                                 "nomRepresentant":"Nom","prenomRepresentant":"Prénom","email":"%2$s",
                                 "telephoneRepresentant":"+237699%3$s","password":"Temp@1234","ribs":["%4$s"]}
                                """.formatted(niu, email, telephone, rib)))
                .andExpect(status().isCreated()).andReturn();
        return new String[]{"Bearer " + jwtService.generateAccessToken(email), champ(r, "$.ribs[0].id")};
    }

    @Test
    void proceduresDepense_douzeOfficielles_crudParLAdmin() throws Exception {
        final String admin = "Bearer " + jwtService.generateAccessToken("admin@gbe.cm");

        // V32 : les 12 procédures officielles ; seules 001, 002 et 004 produisent un acte
        mockMvc.perform(get("/api/v1/referentiel/procedures-depense").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0].code").value("001"))
                .andExpect(jsonPath("$[0].typeActe").value("BON_DE_COMMANDE"))
                .andExpect(jsonPath("$[?(@.choisissablePourBesoin == true)].code")
                        .value(org.hamcrest.Matchers.containsInAnyOrder("001", "002", "004")))
                .andExpect(jsonPath("$[11].libelleFr").value("REGIE D'AVANCE"));

        final String corps = """
                {"code":"013","libelleFr":"CONVENTION","typeActe":"CONVENTION_BAIL"}
                """;
        final String id = champ(mockMvc.perform(post("/api/v1/admin/procedures-depense").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.actif").value(true))
                .andExpect(jsonPath("$.choisissablePourBesoin").value(true))
                .andReturn(), "$.id");
        mockMvc.perform(post("/api/v1/admin/procedures-depense").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROCEDURE_ALREADY_EXISTS"));
        mockMvc.perform(post("/api/v1/admin/procedures-depense").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"13\",\"libelleFr\":\"X\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/admin/procedures-depense/{id}", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(corps.replace("\"CONVENTION\"", "\"CONVENTION DE BAIL\"")
                                .replace("}", ",\"actif\":false}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.libelleFr").value("CONVENTION DE BAIL"))
                .andExpect(jsonPath("$.choisissablePourBesoin").value(false));
        mockMvc.perform(get("/api/v1/referentiel/procedures-depense").param("actives", "true").header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(12));

        // Lecture pour tout utilisateur connecté, gestion réservée à MANAGE_USERS
        final String[] frs = fournisseurAvecRib("M000000000041S", "proc.un@exemple.cm", "000041", "10005000010000000004112");
        mockMvc.perform(get("/api/v1/referentiel/procedures-depense/{id}", id).header("Authorization", frs[0]))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/admin/procedures-depense/{id}", id).header("Authorization", frs[0]))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/admin/procedures-depense/{id}", id).header("Authorization", admin))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/referentiel/procedures-depense/{id}", id).header("Authorization", admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROCEDURE_NOT_FOUND"));
    }

    @Test
    void classeFonctionnelle_crudParLAdmin_codeUniqueDansLExercice() throws Exception {
        final String admin = "Bearer " + jwtService.generateAccessToken("admin@gbe.cm");
        final String exerciceId = jdbcTemplate.queryForObject("SELECT id FROM exercice WHERE annee = 2026", String.class);
        // V31 : échantillon de classes 2026
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM classe_fonctionnelle WHERE exercice_id = ?",
                Integer.class, exerciceId)).isEqualTo(17);
        final String corps = """
                {"code":" 0160 ","libelleFr":"Services généraux des administrations publiques n.c.a.","libelleEn":"General public services n.e.c.","exerciceId":"%s"}
                """.formatted(exerciceId);

        final String id = champ(mockMvc.perform(post("/api/v1/admin/classes-fonctionnelles").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("0160"))
                .andExpect(jsonPath("$.codeExercice").value("60"))
                .andExpect(jsonPath("$.exerciceId").value(exerciceId))
                .andReturn(), "$.id");
        mockMvc.perform(post("/api/v1/admin/classes-fonctionnelles").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CLASSE_FONCTIONNELLE_ALREADY_EXISTS"));

        mockMvc.perform(get("/api/v1/referentiel/exercice/{e}/classes-fonctionnelles", exerciceId).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == '0112')].libelleFr").value("Affaires financières et fiscales"))
                .andExpect(jsonPath("$[?(@.code == '0160')]").isNotEmpty());
        mockMvc.perform(put("/api/v1/admin/classes-fonctionnelles/{id}", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(corps.replace("Services généraux", "Autres services généraux")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.libelleFr").value("Autres services généraux des administrations publiques n.c.a."));

        // Lecture pour tout utilisateur connecté, gestion réservée à MANAGE_USERS
        final String[] frs = fournisseurAvecRib("M000000000031S", "cf.un@exemple.cm", "000031", "10005000010000000003112");
        mockMvc.perform(get("/api/v1/referentiel/classes-fonctionnelles/{id}", id).header("Authorization", frs[0]))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/admin/classes-fonctionnelles/{id}", id).header("Authorization", frs[0]))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/admin/classes-fonctionnelles/{id}", id).header("Authorization", admin))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/referentiel/classes-fonctionnelles/{id}", id).header("Authorization", admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLASSE_FONCTIONNELLE_NOT_FOUND"));
    }

    @Test
    void ribs_crudParLAdminEtParLeFournisseur_limiteASesPropresRib() throws Exception {
        final String admin = "Bearer " + jwtService.generateAccessToken("admin@gbe.cm");
        final String[] frs = fournisseurAvecRib("M000000000021S", "rib.un@exemple.cm", "000021", "10005000010000000002112");
        final String[] autre = fournisseurAvecRib("M000000000022S", "rib.deux@exemple.cm", "000022", "10005000010000000002212");
        final String fournisseurId = jdbcTemplate.queryForObject(
                "SELECT fournisseur_id FROM coordonnees_bancaires WHERE id = ?", String.class, frs[1]);

        // Le fournisseur gère ses RIB
        final String nouveau = champ(mockMvc.perform(post("/api/v1/fournisseurs/moi/ribs").header("Authorization", frs[0])
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rib\":\"10005-00001-0000000003A-12\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rib").value("10005000010000000003A12"))
                .andReturn(), "$.id");
        mockMvc.perform(post("/api/v1/fournisseurs/moi/ribs").header("Authorization", frs[0])
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rib\":\"10005000010000000003A12\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RIB_ALREADY_EXISTS"));
        mockMvc.perform(put("/api/v1/fournisseurs/moi/ribs/{r}", nouveau).header("Authorization", frs[0])
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rib\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RIB_INVALIDE"));
        mockMvc.perform(put("/api/v1/fournisseurs/moi/ribs/{r}", nouveau).header("Authorization", frs[0])
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rib\":\"10005000010000000004412\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(nouveau))
                .andExpect(jsonPath("$.rib").value("10005000010000000004412"));
        mockMvc.perform(get("/api/v1/fournisseurs/moi/ribs").header("Authorization", frs[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/v1/fournisseurs/moi/ribs/{r}", nouveau).header("Authorization", frs[0]))
                .andExpect(status().isOk());

        // ... mais pas ceux d'un autre fournisseur : introuvables
        mockMvc.perform(get("/api/v1/fournisseurs/moi/ribs/{r}", nouveau).header("Authorization", autre[0]))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RIB_NOT_FOUND"));
        mockMvc.perform(put("/api/v1/fournisseurs/moi/ribs/{r}", nouveau).header("Authorization", autre[0])
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rib\":\"10005000010000000005512\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/fournisseurs/moi/ribs/{r}", nouveau).header("Authorization", autre[0]))
                .andExpect(status().isNotFound());
        // ni via l'admin sous le mauvais fournisseur
        mockMvc.perform(get("/api/v1/admin/fournisseurs/{f}/ribs/{r}", fournisseurId, autre[1]).header("Authorization", admin))
                .andExpect(status().isNotFound());

        // Rôles : un agent n'a pas d'espace fournisseur, un fournisseur n'accède pas aux routes admin
        mockMvc.perform(get("/api/v1/fournisseurs/moi/ribs").header("Authorization", admin))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/fournisseurs/{f}/ribs", fournisseurId).header("Authorization", frs[0]))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/admin/fournisseurs/{f}/ribs/{r}", fournisseurId, nouveau).header("Authorization", frs[0])
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rib\":\"10005000010000000006612\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/fournisseurs/moi/ribs")).andExpect(status().isForbidden());

        // L'admin lit et corrige
        mockMvc.perform(get("/api/v1/admin/fournisseurs/{f}/ribs", fournisseurId).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(put("/api/v1/admin/fournisseurs/{f}/ribs/{r}", fournisseurId, nouveau).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rib\":\"10005000010000000002112\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RIB_ALREADY_EXISTS"));
        mockMvc.perform(put("/api/v1/admin/fournisseurs/{f}/ribs/{r}", fournisseurId, nouveau).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rib\":\"10005000010000000007712\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rib").value("10005000010000000007712"));

        // Retrait par le fournisseur
        mockMvc.perform(delete("/api/v1/fournisseurs/moi/ribs/{r}", nouveau).header("Authorization", frs[0]))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/fournisseurs/moi/ribs").header("Authorization", frs[0]))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void soumission_deposeeParLeFournisseur_offreTotaleEtRecepisse() throws Exception {
        final Map<String, Object> imputation = jdbcTemplate.queryForMap("""
                SELECT a.id AS action_id, a.programme_id, a.section_id,
                       (SELECT c.id FROM chapitres c WHERE c.section_id = a.section_id LIMIT 1) AS chapitre_id,
                       (SELECT n.id FROM natures_economiques n WHERE n.exercice_id = a.exercice_id LIMIT 1) AS nature_id
                FROM actions a
                WHERE a.section_id IS NOT NULL AND a.exercice_id IS NOT NULL
                  AND EXISTS (SELECT 1 FROM chapitres c WHERE c.section_id = a.section_id)
                ORDER BY a.id DESC LIMIT 1
                """);
        final String admin = "Bearer " + jwtService.generateAccessToken("admin@gbe.cm");
        final String ordo = ordonnateur("ordo.soumission@minfi.cm", "+237670000011",
                (String) imputation.get("section_id"), (String) imputation.get("programme_id"));
        final String[] frs = fournisseurAvecRib("M000000000011S", "frs.un@exemple.cm", "000011",
                "10005000010000000001112");
        final String[] autre = fournisseurAvecRib("M000000000012S", "frs.deux@exemple.cm", "000012",
                "10005000010000000001213");

        // Besoin publié de deux lignes
        final String activiteId = champ(mockMvc.perform(post("/api/v1/admin/activites").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"S01\",\"libelle\":\"A\",\"actionId\":\"%s\"}"
                        .formatted(imputation.get("action_id")))).andExpect(status().isCreated()).andReturn(), "$.id");
        final String tacheId = champ(mockMvc.perform(post("/api/v1/admin/taches").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"S01\",\"libelle\":\"T\",\"activiteId\":\"%s\"}"
                        .formatted(activiteId))).andExpect(status().isCreated()).andReturn(), "$.id");
        final String m1 = champ(mockMvc.perform(post("/api/v1/admin/matieres").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reference\":\"SOU-1\",\"libelle\":\"Ramette\"}"))
                .andExpect(status().isCreated()).andReturn(), "$.id");
        final String m2 = champ(mockMvc.perform(post("/api/v1/admin/matieres").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reference\":\"SOU-2\",\"libelle\":\"Encre\"}"))
                .andExpect(status().isCreated()).andReturn(), "$.id");
        final String corpsBesoin = """
                {"objet":"Fournitures","dateClotureSoumission":"2099-01-01T12:00:00","tacheId":"%s","chapitreId":"%s",
                 "natureEconomiqueId":"%s","lignes":[{"matiereId":"%s","quantiteDemandee":10},
                 {"matiereId":"%s","quantiteDemandee":2.5}]}
                """.formatted(tacheId, imputation.get("chapitre_id"), imputation.get("nature_id"), m1, m2);
        final MvcResult besoin = mockMvc.perform(post("/api/v1/besoins").header("Authorization", ordo)
                .contentType(MediaType.APPLICATION_JSON).content(corpsBesoin)).andExpect(status().isCreated()).andReturn();
        final String besoinId = champ(besoin, "$.id");
        final String l1 = champ(besoin, "$.lignes[0].id");
        final String l2 = champ(besoin, "$.lignes[1].id");
        mockMvc.perform(patch("/api/v1/besoins/{id}/publier", besoinId).header("Authorization", ordo))
                .andExpect(status().isOk());

        final String offre = """
                {"besoinId":"%s","coordonneeBancaireId":"%s","delaiProposeJours":30,"montantProposeTTC":%s,
                 "lignes":[{"ligneBesoinId":"%s","prixUnitairePropose":3500},%s]}
                """;
        final String ligne2 = "{\"ligneBesoinId\":\"%s\",\"prixUnitairePropose\":1000.40}".formatted(l2);

        // Offre partielle refusée ; un agent n'a pas la permission SOUMISSIONNER
        mockMvc.perform(post("/api/v1/soumissions").header("Authorization", frs[0]).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"besoinId":"%s","coordonneeBancaireId":"%s","delaiProposeJours":30,"montantProposeTTC":50000,
                                 "lignes":[{"ligneBesoinId":"%s","prixUnitairePropose":3500}]}
                                """.formatted(besoinId, frs[1], l1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SOUMISSION_INCOMPLETE"));
        mockMvc.perform(post("/api/v1/soumissions").header("Authorization", ordo).contentType(MediaType.APPLICATION_JSON)
                        .content(offre.formatted(besoinId, frs[1], "50000", l1, ligne2)))
                .andExpect(status().isForbidden());
        // RIB d'un autre fournisseur refusé
        mockMvc.perform(post("/api/v1/soumissions").header("Authorization", frs[0]).contentType(MediaType.APPLICATION_JSON)
                        .content(offre.formatted(besoinId, autre[1], "50000", l1, ligne2)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RIB_NOT_FOUND"));
        // Dépôt : récépissé numéroté, horodaté, scellé ; HT et taxes calculés par le serveur (Q23). Un TTC envoyé
        // par un ancien client est ignoré (ici 100).
        final String depotIgnorantTtc = offre.formatted(besoinId, frs[1], "100", l1, ligne2);
        final MvcResult depot = mockMvc.perform(post("/api/v1/soumissions").header("Authorization", frs[0])
                        .contentType(MediaType.APPLICATION_JSON).content(depotIgnorantTtc))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(org.hamcrest.Matchers.startsWith("SO-2026-")))
                .andExpect(jsonPath("$.statut").value("DEPOSEE"))
                .andExpect(jsonPath("$.montantProposeHT").value(37501.00))
                .andExpect(jsonPath("$.tauxTva").value(19.25))
                .andExpect(jsonPath("$.montantTva").value(7218.94))
                .andExpect(jsonPath("$.montantProposeTTC").value(44719.94))
                .andExpect(jsonPath("$.tauxIr").value(5.5))
                .andExpect(jsonPath("$.montantIr").value(2062.56))
                .andExpect(jsonPath("$.montantNetAPayer").value(35438.44))
                .andExpect(jsonPath("$.rib").value("10005000010000000001112"))
                .andExpect(jsonPath("$.empreinte").value(org.hamcrest.Matchers.matchesPattern("[0-9a-f]{64}")))
                .andReturn();
        final String soumissionId = champ(depot, "$.id");
        final String empreinte = champ(depot, "$.empreinte");

        // Une seule soumission par fournisseur et par besoin
        mockMvc.perform(post("/api/v1/soumissions").header("Authorization", frs[0]).contentType(MediaType.APPLICATION_JSON)
                        .content(offre.formatted(besoinId, frs[1], "44700", l1, ligne2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SOUMISSION_DEJA_DEPOSEE"));

        // Modification avant la date limite : nouveau sceau
        mockMvc.perform(put("/api/v1/soumissions/{id}", soumissionId).header("Authorization", frs[0])
                        .contentType(MediaType.APPLICATION_JSON).content(offre.formatted(besoinId, frs[1], "44000",
                                l1, ligne2).replace("3500", "3400")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.montantProposeHT").value(36501.00))
                .andExpect(jsonPath("$.dateDerniereModification").isNotEmpty())
                .andExpect(jsonPath("$.empreinte").value(org.hamcrest.Matchers.not(empreinte)));

        // Le fournisseur ne voit que ses soumissions
        mockMvc.perform(get("/api/v1/soumissions").header("Authorization", frs[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].lignes").doesNotExist());
        mockMvc.perform(get("/api/v1/soumissions/{id}", soumissionId).header("Authorization", autre[0]))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/soumissions/{id}", soumissionId).header("Authorization", frs[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].montantTotalLigneHT").value(34000.00));

        // Une soumission déposée fige le besoin et le RIB utilisé
        mockMvc.perform(put("/api/v1/besoins/{id}", besoinId).header("Authorization", ordo)
                        .contentType(MediaType.APPLICATION_JSON).content(corpsBesoin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BESOIN_NON_MODIFIABLE"));
        final String fournisseurId = jdbcTemplate.queryForObject(
                "SELECT fournisseur_id FROM soumissions WHERE id = ?", String.class, soumissionId);
        mockMvc.perform(delete("/api/v1/admin/fournisseurs/{f}/ribs/{r}", fournisseurId, frs[1]).header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RIB_UTILISE"));
        mockMvc.perform(put("/api/v1/fournisseurs/moi/ribs/{r}", frs[1]).header("Authorization", frs[0])
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rib\":\"10005000019999999999912\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RIB_UTILISE"));
        mockMvc.perform(delete("/api/v1/fournisseurs/moi/ribs/{r}", frs[1]).header("Authorization", frs[0]))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RIB_UTILISE"));

        // Lot 2a — un second fournisseur dépose ; l'ordonnateur voit les offres à tout moment (Q14)
        final String offreAutre = champ(mockMvc.perform(post("/api/v1/soumissions").header("Authorization", autre[0])
                        .contentType(MediaType.APPLICATION_JSON).content(offre.formatted(besoinId, autre[1], "0", l1, ligne2).replace("3500", "3300")))
                .andExpect(status().isCreated()).andReturn(), "$.id");
        mockMvc.perform(get("/api/v1/besoins/{id}/soumissions", besoinId).header("Authorization", ordo)
                        .param("sort", "montantProposeTTC,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(offreAutre))
                .andExpect(jsonPath("$.content[0].fournisseurNiu").value("M000000000012S"))
                .andExpect(jsonPath("$.content[0].lignes").doesNotExist());
        mockMvc.perform(get("/api/v1/besoins/{id}/soumissions/{s}", besoinId, soumissionId).header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes.length()").value(2));

        // Attribution impossible avant la clôture ; après la date limite, clôture puis attribution globale
        final String attribution = "{\"soumissionId\":\"%s\"}".formatted(offreAutre);
        mockMvc.perform(patch("/api/v1/besoins/{id}/attribuer", besoinId).header("Authorization", ordo)
                        .contentType(MediaType.APPLICATION_JSON).content(attribution))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TRANSITION_STATUT_INVALIDE"));
        jdbcTemplate.update("UPDATE expressions_besoin SET date_cloture_soumission = now() - interval '1 hour' WHERE id = ?",
                besoinId);
        mockMvc.perform(patch("/api/v1/besoins/{id}/cloturer", besoinId).header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("EN_EVALUATION"));
        mockMvc.perform(patch("/api/v1/besoins/{id}/attribuer", besoinId).header("Authorization", frs[0])
                        .contentType(MediaType.APPLICATION_JSON).content(attribution))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/besoins/{id}/attribuer", besoinId).header("Authorization", ordo)
                        .contentType(MediaType.APPLICATION_JSON).content(attribution))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ATTRIBUEE"))
                .andExpect(jsonPath("$.dateDecision").isNotEmpty());

        // Chaque fournisseur voit la décision au statut de son offre (Q16)
        mockMvc.perform(get("/api/v1/soumissions/{id}", offreAutre).header("Authorization", autre[0]))
                .andExpect(jsonPath("$.statut").value("RETENUE"));
        mockMvc.perform(get("/api/v1/soumissions/{id}", soumissionId).header("Authorization", frs[0]))
                .andExpect(jsonPath("$.statut").value("NON_RETENUE"))
                .andExpect(jsonPath("$.dateDecision").isNotEmpty());
        // Décision définitive
        mockMvc.perform(patch("/api/v1/besoins/{id}/attribuer", besoinId).header("Authorization", ordo)
                        .contentType(MediaType.APPLICATION_JSON).content(attribution))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/v1/besoins/{id}/infructueux", besoinId).header("Authorization", ordo))
                .andExpect(status().isBadRequest());

        // Lot 2b — projet d'acte (BCA) repris de l'offre retenue ; HT 35 501 → TVA 6 833,94, IR 1 952,56
        final String exerciceCode = jdbcTemplate.queryForObject(
                "SELECT code_exercice::text FROM exercice e JOIN expressions_besoin b ON b.exercice_id = e.id WHERE b.id = ?",
                String.class, besoinId);
        final String sectionCode = jdbcTemplate.queryForObject(
                "SELECT s.code FROM sections s JOIN expressions_besoin b ON b.section_id = s.id WHERE b.id = ?",
                String.class, besoinId);
        mockMvc.perform(post("/api/v1/actes").header("Authorization", ordo).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"besoinId\":\"%s\",\"type\":\"MARCHE_PUBLIC\"}".formatted(besoinId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FORME_ACTE_NON_DISPONIBLE"));
        final MvcResult acte = mockMvc.perform(post("/api/v1/actes").header("Authorization", ordo)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"besoinId\":\"%s\"}".formatted(besoinId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(org.hamcrest.Matchers.matchesPattern(
                        "BCA-A" + exerciceCode + java.util.regex.Pattern.quote(sectionCode) + "\\d{5}")))
                .andExpect(jsonPath("$.type").value("BON_DE_COMMANDE"))
                .andExpect(jsonPath("$.statut").value("PROJET"))
                .andExpect(jsonPath("$.delaiLivraisonMois").value(1))
                .andExpect(jsonPath("$.montantTotalHT").value(35501.00))
                .andExpect(jsonPath("$.montantTva").value(6833.94))
                .andExpect(jsonPath("$.montantIr").value(1952.56))
                .andExpect(jsonPath("$.montantTTC").value(42334.94))
                .andExpect(jsonPath("$.montantNetAPayer").value(33548.44))
                .andExpect(jsonPath("$.montantEnLettres").value(
                        "quarante-deux mille trois cent trente-quatre et quatre-vingt-quatorze centimes"))
                .andExpect(jsonPath("$.fournisseurNiu").value("M000000000012S"))
                .andExpect(jsonPath("$.rib").value("10005000010000000001213"))
                .andExpect(jsonPath("$.lignes.length()").value(2))
                .andExpect(jsonPath("$.creditBudgetaireId").doesNotExist())
                .andReturn();
        final String acteId = champ(acte, "$.id");
        mockMvc.perform(post("/api/v1/actes").header("Authorization", ordo).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"besoinId\":\"%s\"}".formatted(besoinId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACTE_DEJA_CREE"));
        mockMvc.perform(put("/api/v1/actes/{id}", acteId).header("Authorization", ordo).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objet\":\"Fournitures de bureau 2026\",\"delaiLivraisonMois\":2,\"referenceDevis\":\"DEV-2026-14\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.delaiLivraisonMois").value(2))
                .andExpect(jsonPath("$.referenceDevis").value("DEV-2026-14"));
        mockMvc.perform(get("/api/v1/actes").header("Authorization", ordo).param("statut", "PROJET"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].lignes").doesNotExist());
        mockMvc.perform(get("/api/v1/actes/{id}", acteId).header("Authorization", frs[0]))
                .andExpect(status().isForbidden());

        // Envoi au CF : la ligne de crédit est déduite du besoin et doit exister (Q22)
        mockMvc.perform(patch("/api/v1/actes/{id}/soumettre", acteId).header("Authorization", ordo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CREDIT_IMPUTATION_INTROUVABLE"));
        final String exerciceId = jdbcTemplate.queryForObject(
                "SELECT exercice_id FROM expressions_besoin WHERE id = ?", String.class, besoinId);
        final String creditId = champ(mockMvc.perform(post("/api/v1/credits").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"exerciceId":"%s","sectionId":"%s","programmeId":"%s","actionId":"%s","chapitreId":"%s",
                                 "natureEconomiqueId":"%s","montantAE":1000000,"montantCP":1000000}
                                """.formatted(exerciceId, imputation.get("section_id"), imputation.get("programme_id"),
                                imputation.get("action_id"), imputation.get("chapitre_id"), imputation.get("nature_id"))))
                .andExpect(status().isCreated()).andReturn(), "$.id");
        mockMvc.perform(patch("/api/v1/actes/{id}/soumettre", acteId).header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("SOUMIS_CONTROLE"))
                .andExpect(jsonPath("$.creditBudgetaireId").value(creditId))
                .andExpect(jsonPath("$.dateSoumissionControle").isNotEmpty());
        mockMvc.perform(put("/api/v1/actes/{id}", acteId).header("Authorization", ordo).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objet\":\"Autre\",\"delaiLivraisonMois\":3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ACTE_NON_MODIFIABLE"));

        // Lot 2c — décision du CF (une seule validation, Q1)
        final String cf = controleurFinancier("cf.soumission@minfi.cm", "+237670000012",
                (String) imputation.get("section_id"), (String) imputation.get("programme_id"));
        final String visas = "/api/v1/actes/{id}/visas";
        mockMvc.perform(post(visas, acteId).header("Authorization", ordo).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"FAVORABLE\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(visas, acteId).header("Authorization", cf).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"SUSPENDU_RESERVES\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VISA_MOTIF_OBLIGATOIRE"));
        mockMvc.perform(post(visas, acteId).header("Authorization", cf).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"SUSPENDU_RESERVES\",\"observations\":\"Joindre le devis\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.acteStatut").value("SOUMIS_CONTROLE"));
        // Rejet : retour en PROJET, rien de réservé ; l'ordonnateur corrige et soumet à nouveau
        mockMvc.perform(post(visas, acteId).header("Authorization", cf).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"DEFAVORABLE_REJET\",\"observations\":\"Délai irréaliste\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.acteStatut").value("PROJET"));
        mockMvc.perform(put("/api/v1/actes/{id}", acteId).header("Authorization", ordo).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objet\":\"Fournitures de bureau 2026\",\"delaiLivraisonMois\":3}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/actes/{id}/soumettre", acteId).header("Authorization", ordo))
                .andExpect(status().isOk());
        // Visa favorable : quitus + réservation des AE pour le TTC (42 334,94) + acte VISE_CF
        mockMvc.perform(post(visas, acteId).header("Authorization", cf).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"FAVORABLE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("FAVORABLE"))
                .andExpect(jsonPath("$.typeVisa").value("ENGAGEMENT_JURIDIQUE"))
                .andExpect(jsonPath("$.referenceQuitus").value(org.hamcrest.Matchers.startsWith("QUI-2026-")))
                .andExpect(jsonPath("$.acteStatut").value("VISE_CF"));
        final Map<String, Object> ae = jdbcTemplate.queryForMap(
                "SELECT montant_ae_consomme AS consomme, montant_ae_disponible AS disponible FROM credit_budgetaire WHERE id = ?",
                creditId);
        assertThat((java.math.BigDecimal) ae.get("consomme")).isEqualByComparingTo("42334.94");
        assertThat((java.math.BigDecimal) ae.get("disponible")).isEqualByComparingTo("957665.06");
        mockMvc.perform(get("/api/v1/actes/{id}", acteId).header("Authorization", cf))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("VISE_CF"))
                .andExpect(jsonPath("$.montantReserve").value(42334.94))
                .andExpect(jsonPath("$.reservationNumero").value(org.hamcrest.Matchers.startsWith("RES-2026-")));
        mockMvc.perform(get(visas, acteId).header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[2].decision").value("FAVORABLE"));
        mockMvc.perform(post(visas, acteId).header("Authorization", cf).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"FAVORABLE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TRANSITION_STATUT_INVALIDE"));

        // Lot 2d — l'ordonnateur a reçu les trois décisions du CF dans sa boîte de notifications
        mockMvc.perform(get("/api/v1/notifications/non-lues/nombre").header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nonLues").value(3));
        mockMvc.perform(get("/api/v1/notifications").header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].type").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is("DECISION_CF"))))
                .andExpect(jsonPath("$.content[*].objetId").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(acteId))));
        mockMvc.perform(patch("/api/v1/notifications/lues").header("Authorization", ordo))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/notifications").param("nonLues", "true").header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Avant la signature, le fournisseur ne voit pas l'acte dans son espace
        mockMvc.perform(get("/api/v1/fournisseurs/moi/actes").header("Authorization", autre[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/fournisseurs/moi/actes/{id}", acteId).header("Authorization", autre[0]))
                .andExpect(status().isNotFound());

        // Signature (UC05, SIGNER_ACTE) : le CF ne signe pas ; l'ordonnateur signe et l'acte est notifié dans la même opération
        mockMvc.perform(patch("/api/v1/actes/{id}/signer", acteId).header("Authorization", cf))
                .andExpect(status().isForbidden());
        // Sans SIGNER_ACTE, l'ordonnateur (ENGAGE_DEPENSE seul) ne signe pas ; la permission accordée, il signe
        mockMvc.perform(patch("/api/v1/actes/{id}/signer", acteId).header("Authorization", ordo))
                .andExpect(status().isForbidden());
        jdbcTemplate.update("""
                INSERT INTO mandat_permissions (mandat_id, permission)
                SELECT m.id, 'SIGNER_ACTE' FROM mandat m JOIN users u ON u.id = m.user_id WHERE u.email = ?
                """, "ordo.soumission@minfi.cm");
        mockMvc.perform(patch("/api/v1/actes/{id}/signer", acteId).header("Authorization", ordo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("NOTIFIE_PRESTATAIRE"))
                .andExpect(jsonPath("$.dateSignature").isNotEmpty())
                .andExpect(jsonPath("$.dateNotification").isNotEmpty())
                .andExpect(jsonPath("$.signataireId").isNotEmpty());
        mockMvc.perform(patch("/api/v1/actes/{id}/signer", acteId).header("Authorization", ordo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TRANSITION_STATUT_INVALIDE"));

        // Espace fournisseur : l'acte notifié, sans la ligne de crédit ni la réservation ; invisible de l'autre fournisseur
        mockMvc.perform(get("/api/v1/fournisseurs/moi/actes").header("Authorization", autre[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(acteId));
        mockMvc.perform(get("/api/v1/fournisseurs/moi/actes/{id}", acteId).header("Authorization", autre[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("NOTIFIE_PRESTATAIRE"))
                .andExpect(jsonPath("$.lignes.length()").value(2))
                .andExpect(jsonPath("$.creditBudgetaireId").doesNotExist())
                .andExpect(jsonPath("$.reservationNumero").doesNotExist());
        mockMvc.perform(get("/api/v1/fournisseurs/moi/actes/{id}", acteId).header("Authorization", frs[0]))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/fournisseurs/moi/actes").header("Authorization", ordo))
                .andExpect(status().isForbidden());
        final String notificationTitulaire = champ(mockMvc.perform(get("/api/v1/notifications").header("Authorization", autre[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("ACTE_NOTIFIE"))
                .andExpect(jsonPath("$.content[0].lue").value(false))
                .andReturn(), "$.content[0].id");
        // La notification d'un autre utilisateur est introuvable ; le destinataire la marque lue
        mockMvc.perform(patch("/api/v1/notifications/{id}/lue", notificationTitulaire).header("Authorization", frs[0]))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_FOUND"));
        mockMvc.perform(patch("/api/v1/notifications/{id}/lue", notificationTitulaire).header("Authorization", autre[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lue").value(true));

        // Annulation (Q2) : motif obligatoire, réservation annulée et AE libérées, fournisseur prévenu
        mockMvc.perform(patch("/api/v1/actes/{id}/annuler", acteId).header("Authorization", ordo)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motif\":\" \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/v1/actes/{id}/annuler", acteId).header("Authorization", ordo)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motif\":\"Besoin couvert autrement\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULE"))
                .andExpect(jsonPath("$.motifAnnulation").value("Besoin couvert autrement"))
                .andExpect(jsonPath("$.reservationStatut").value("ANNULEE"));
        final Map<String, Object> aeApres = jdbcTemplate.queryForMap(
                "SELECT montant_ae_consomme AS consomme, montant_ae_disponible AS disponible FROM credit_budgetaire WHERE id = ?",
                creditId);
        assertThat((java.math.BigDecimal) aeApres.get("consomme")).isEqualByComparingTo("0");
        assertThat((java.math.BigDecimal) aeApres.get("disponible")).isEqualByComparingTo("1000000");
        mockMvc.perform(patch("/api/v1/actes/{id}/annuler", acteId).header("Authorization", ordo)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motif\":\"Deux fois\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TRANSITION_STATUT_INVALIDE"));
        mockMvc.perform(get("/api/v1/fournisseurs/moi/actes/{id}", acteId).header("Authorization", autre[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULE"));
        mockMvc.perform(get("/api/v1/notifications/non-lues/nombre").header("Authorization", autre[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nonLues").value(1));
        mockMvc.perform(get("/api/v1/notifications").param("nonLues", "true").header("Authorization", autre[0]))
                .andExpect(jsonPath("$.content[0].type").value("ACTE_ANNULE"));
    }

    @Test
    void routesProtegees_sansJeton_refusees() throws Exception {
        mockMvc.perform(get("/api/v1/referentiel/sections")).andExpect(status().isForbidden());
    }

    @Test
    void preflightCors_origineAutorisee() throws Exception {
        mockMvc.perform(options("/api/v1/referentiel/sections")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }

    @Test
    void connexionAdminInitial_premiereConnexion() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@gbe.cm\",\"password\":\"Admin@1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstLogin").value(true));
    }

    /** GET /users/me : profil et mandats valides relus en base ; refusé sans jeton. */
    @Test
    void profil_me() throws Exception {
        final Map<String, Object> programme = jdbcTemplate.queryForMap(
                "SELECT id AS programme_id, section_id FROM programmes ORDER BY id LIMIT 1");
        final String jeton = ordonnateur("ordo.profil@minfi.cm", "+237670000099",
                (String) programme.get("section_id"), (String) programme.get("programme_id"));

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", jeton))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ordo.profil@minfi.cm"))
                .andExpect(jsonPath("$.role").value("ORDONNATEUR"))
                .andExpect(jsonPath("$.mandats.length()").value(1))
                .andExpect(jsonPath("$.mandats[0].programmeId").value(programme.get("programme_id")))
                .andExpect(jsonPath("$.mandats[0].sectionId").value(programme.get("section_id")))
                .andExpect(jsonPath("$.mandats[0].permissions").value(
                        org.hamcrest.Matchers.containsInAnyOrder("EXPRIMER_BESOIN", "ENGAGE_DEPENSE")));

        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isForbidden());
    }

    /** Compte verrouillé ou mot de passe expiré : 401 typé au login (avant : 500 du gestionnaire générique). */
    @Test
    void connexion_compteVerrouilleOuMotDePasseExpire_401() throws Exception {
        // bcrypt(Admin@1234), même hash que le super-admin de V3
        final String hash = "$2a$10$7TxRVM4bA3S5DwNwmAG6Qe6oQ205pgCf77XcAecqL4jik3/Ptg4U6";
        final String insertion = """
                INSERT INTO users (id, created_date, first_name, last_name, email, phone_number, password, role_id,
                                   is_enabled, is_account_locked, credentials_expired, is_email_verified,
                                   phone_verified, first_login, mfa_enabled)
                VALUES (?, CURRENT_DATE, 'Test', 'Connexion', ?, ?, ?,
                        (SELECT id FROM roles WHERE name = 'ROLE_AGENT'),
                        true, ?, ?, false, false, true, false)
                """;
        jdbcTemplate.update(insertion, UUID.randomUUID().toString(), "verrouille@test.cm", "+237699000101", hash,
                true, false);
        jdbcTemplate.update(insertion, UUID.randomUUID().toString(), "expire@test.cm", "+237699000102", hash,
                false, true);

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"verrouille@test.cm\",\"password\":\"Admin@1234\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_USER_LOCKED"));
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"expire@test.cm\",\"password\":\"Admin@1234\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_CREDENTIALS_EXPIRED"));
        // E-mail inconnu : même réponse qu'un mauvais mot de passe (pas de 404 qui révélerait les comptes existants)
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"inconnu@test.cm\",\"password\":\"Admin@1234\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }
}
