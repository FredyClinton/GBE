package gov.cmr.minfi.db.gbe.app.budget.depense.besoin;

import gov.cmr.minfi.db.gbe.app.budget.depense.engagement.TypeActe;
import gov.cmr.minfi.db.gbe.app.referentiel.procedure.ProcedureDepense;
import gov.cmr.minfi.db.gbe.app.common.audit.BaseEntity;
import gov.cmr.minfi.db.gbe.app.common.exception.BusinessException;
import gov.cmr.minfi.db.gbe.app.common.exception.ErrorCode;
import gov.cmr.minfi.db.gbe.app.referentiel.administratif.Chapitre;
import gov.cmr.minfi.db.gbe.app.referentiel.administratif.Section;
import gov.cmr.minfi.db.gbe.app.referentiel.economique.NatureEconomique;
import gov.cmr.minfi.db.gbe.app.referentiel.exercice.Exercice;
import gov.cmr.minfi.db.gbe.app.referentiel.matiere.Matiere;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.Programme;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.Tache;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Expression de besoin (UC01) : exprimée par l'ordonnateur, sans prix, puis publiée aux fournisseurs.
 * <ul>
 *   <li>BROUILLON → PUBLIEE ({@link #publier}) → EN_EVALUATION ({@link #cloturerSoumissions}, après la date limite)</li>
 *   <li>PUBLIEE → ANNULEE ({@link #annuler}) ; un BROUILLON est supprimé logiquement ({@link #supprimer})</li>
 *   <li>modifiable en BROUILLON, et en PUBLIEE tant qu'aucune soumission n'est déposée et que la date limite
 *       n'est pas passée (décision 2026-11-11)</li>
 * </ul>
 * Exercice, section et programme sont recopiés depuis la tâche.
 * Les besoins supprimés logiquement sont exclus de toutes les requêtes ({@link SQLRestriction}).
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Table(name = "expressions_besoin")
@SQLRestriction("supprime = false")
public class ExpressionBesoin extends BaseEntity {

    @Column(name = "reference", nullable = false, unique = true, length = 30)
    private String reference;

    @Column(name = "objet", nullable = false, columnDefinition = "TEXT")
    private String objet;

    @Column(name = "date_expression", nullable = false)
    private LocalDate dateExpression;

    @Column(name = "date_cloture_soumission")
    private LocalDateTime dateClotureSoumission;

    @Column(name = "date_publication")
    private LocalDateTime datePublication;

    @Column(name = "date_cloture_effective")
    private LocalDateTime dateClotureEffective;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 30)
    @Builder.Default
    private StatutExpression statut = StatutExpression.BROUILLON;

    /** Date de l'attribution (ATTRIBUEE) ou du constat d'infructuosité (INFRUCTUEUSE). */
    @Column(name = "date_decision")
    private LocalDateTime dateDecision;

    @Column(name = "motif_annulation", columnDefinition = "TEXT")
    private String motifAnnulation;

    @Column(name = "supprime", nullable = false)
    @Builder.Default
    private boolean supprime = false;

    // ── Rattachements ─────────────────────────────────
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tache_id", nullable = false, foreignKey = @ForeignKey(name = "fk_expression_besoin_tache"))
    private Tache tache;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "programme_id", nullable = false, foreignKey = @ForeignKey(name = "fk_expression_besoin_programme"))
    private Programme programme;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id", nullable = false, foreignKey = @ForeignKey(name = "fk_expression_besoin_section"))
    private Section section;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exercice_id", nullable = false, foreignKey = @ForeignKey(name = "fk_expression_besoin_exercice"))
    private Exercice exercice;

    /** Structure émettrice. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chapitre_id", nullable = false, foreignKey = @ForeignKey(name = "fk_expression_besoin_chapitre"))
    private Chapitre chapitre;

    /** Bénéficiaire (« au profit de ») : un chapitre, par défaut la structure émettrice (Q27). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "beneficiaire_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_expression_besoin_beneficiaire"))
    private Chapitre beneficiaire;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "nature_economique_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_expression_besoin_nature"))
    private NatureEconomique natureEconomique;

    /** Procédure de dépense choisie (001 BCA, 002 LC, 004 marché) ; facultative, sinon la forme suit les seuils. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "procedure_id", foreignKey = @ForeignKey(name = "fk_expression_besoin_procedure"))
    private ProcedureDepense procedure;

    @OneToMany(mappedBy = "expressionBesoin", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numeroOrdre ASC")
    @Builder.Default
    private List<LigneBesoin> lignes = new ArrayList<>();

    // ── Rattachement ──────────────────────────────────

    /** Rattache le besoin à une tâche et recopie programme, section et exercice. */
    public void rattacherA(Tache tache) {
        this.tache = tache;
        this.programme = tache.getProgramme();
        this.section = tache.getSection();
        this.exercice = tache.getExercice();
    }

    // ── Lignes ────────────────────────────────────────

    public void viderLignes() {
        this.lignes.clear();
    }

    /** Ajoute une ligne numérotée à la suite ; une matière ne figure qu'une fois. */
    public LigneBesoin ajouterLigne(Matiere matiere, BigDecimal quantite, String specifications) {
        if (lignes.stream().anyMatch(l -> l.getMatiere().getId().equals(matiere.getId()))) {
            throw new BusinessException(ErrorCode.BESOIN_MATIERE_EN_DOUBLE, matiere.getReference());
        }
        if (quantite == null || quantite.signum() <= 0) {
            throw new BusinessException(ErrorCode.MONTANT_INVALIDE);
        }
        final LigneBesoin ligne = LigneBesoin.builder()
                .numeroOrdre(lignes.size() + 1)
                .matiere(matiere)
                .quantiteDemandee(quantite)
                .specifications(specifications)
                .expressionBesoin(this)
                .build();
        lignes.add(ligne);
        return ligne;
    }

    // ── Cycle de vie ──────────────────────────────────

    /**
     * @param soumissionsDeposees vrai dès qu'une soumission existe sur ce besoin (branché au lot 1e)
     */
    public void verifierModifiable(LocalDateTime maintenant, boolean soumissionsDeposees) {
        final boolean modifiable = statut == StatutExpression.BROUILLON
                || (statut == StatutExpression.PUBLIEE && !soumissionsDeposees && isAvantDateLimite(maintenant));
        if (!modifiable) {
            throw new BusinessException(ErrorCode.BESOIN_NON_MODIFIABLE, reference, statut);
        }
    }

    /** Conditions pour être (ou rester) visible des fournisseurs. */
    public void verifierPublicable(LocalDateTime maintenant) {
        if (lignes.isEmpty()) {
            throw new BusinessException(ErrorCode.BESOIN_SANS_LIGNE);
        }
        if (!isAvantDateLimite(maintenant)) {
            throw new BusinessException(ErrorCode.BESOIN_DATE_CLOTURE_INVALIDE);
        }
    }

    // BROUILLON → PUBLIEE
    public void publier(LocalDateTime maintenant) {
        validerTransition(Set.of(StatutExpression.BROUILLON), StatutExpression.PUBLIEE,
                "Seul un besoin en BROUILLON peut être publié");
        verifierPublicable(maintenant);
        this.statut = StatutExpression.PUBLIEE;
        this.datePublication = maintenant;
    }

    // PUBLIEE → EN_EVALUATION, une fois la date limite passée
    public void cloturerSoumissions(LocalDateTime maintenant) {
        validerTransition(Set.of(StatutExpression.PUBLIEE), StatutExpression.EN_EVALUATION,
                "Seul un besoin PUBLIÉ peut être clôturé");
        if (isAvantDateLimite(maintenant)) {
            throw new BusinessException(ErrorCode.BESOIN_CLOTURE_PREMATUREE, dateClotureSoumission);
        }
        this.statut = StatutExpression.EN_EVALUATION;
        this.dateClotureEffective = maintenant;
    }

    /**
     * EN_EVALUATION → ATTRIBUEE (retenirSoumission de l'onglet 2). Le service retient l'offre choisie et écarte les
     * autres ; attribution globale à un seul prestataire (rapport, section 9).
     */
    public void attribuer(LocalDateTime maintenant) {
        validerTransition(Set.of(StatutExpression.EN_EVALUATION), StatutExpression.ATTRIBUEE,
                "Une offre ne peut être retenue qu'après la clôture des soumissions");
        this.statut = StatutExpression.ATTRIBUEE;
        this.dateDecision = maintenant;
    }

    /** EN_EVALUATION → INFRUCTUEUSE (infructueux() de l'onglet 2, « déclarer sans suite » de l'onglet 3). */
    public void declarerInfructueux(LocalDateTime maintenant) {
        validerTransition(Set.of(StatutExpression.EN_EVALUATION), StatutExpression.INFRUCTUEUSE,
                "Seul un besoin en évaluation peut être déclaré infructueux");
        this.statut = StatutExpression.INFRUCTUEUSE;
        this.dateDecision = maintenant;
    }

    // PUBLIEE → ANNULEE
    public void annuler(String motif) {
        validerTransition(Set.of(StatutExpression.PUBLIEE), StatutExpression.ANNULEE,
                "Seul un besoin PUBLIÉ peut être annulé (un brouillon se supprime)");
        this.statut = StatutExpression.ANNULEE;
        this.motifAnnulation = motif;
    }

    /** Suppression logique, réservée aux brouillons. */
    public void supprimer() {
        if (statut != StatutExpression.BROUILLON) {
            throw new BusinessException(ErrorCode.TRANSITION_STATUT_INVALIDE, statut, "supprimé",
                    "Seul un BROUILLON peut être supprimé (un besoin publié s'annule)");
        }
        this.supprime = true;
    }

    /** Publié et date limite non atteinte : les fournisseurs peuvent consulter et déposer. */
    public boolean isOuverteAuxSoumissions(LocalDateTime maintenant) {
        return statut == StatutExpression.PUBLIEE && isAvantDateLimite(maintenant);
    }

    /**
     * Forme d'acte demandée à la création de l'acte : celle de la procédure du besoin (001 BCA, 002 LC, 004 marché) ;
     * une forme différente envoyée dans la requête est refusée. Sans procédure, la forme de la requête (null : les
     * seuils décident).
     */
    public TypeActe formeActeDemandee(TypeActe formeRequete) {
        final TypeActe formeProcedure = procedure == null ? null : procedure.getTypeActe();
        if (formeProcedure == null) {
            return formeRequete;
        }
        if (formeRequete != null && formeRequete != formeProcedure) {
            throw new BusinessException(ErrorCode.FORME_ACTE_DIFFERENTE_PROCEDURE, formeRequete, formeProcedure);
        }
        return formeProcedure;
    }

    private boolean isAvantDateLimite(LocalDateTime maintenant) {
        return dateClotureSoumission != null && maintenant.isBefore(dateClotureSoumission);
    }

    private void validerTransition(Set<StatutExpression> autorises, StatutExpression cible, String message) {
        if (!autorises.contains(statut)) {
            throw new BusinessException(ErrorCode.TRANSITION_STATUT_INVALIDE, statut, cible, message);
        }
    }
}
