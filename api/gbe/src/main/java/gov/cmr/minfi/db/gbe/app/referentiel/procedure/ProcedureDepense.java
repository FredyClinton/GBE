package gov.cmr.minfi.db.gbe.app.referentiel.procedure;

import gov.cmr.minfi.db.gbe.app.budget.depense.engagement.TypeActe;
import gov.cmr.minfi.db.gbe.app.common.audit.BaseEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Procédure (type) de dépense : 001 Bon de commande, 002 Lettre commande, 004 Marché… (12 procédures officielles).
 * {@link #typeActe} relie la procédure à la forme d'acte qu'elle produit ; sans forme d'acte, la procédure ne peut
 * pas encore être choisie sur un besoin (circuits sans mise en concurrence à venir).
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Table(name = "procedures_depense")
public class ProcedureDepense extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 3)
    private String code;

    @Column(name = "libelle_fr", nullable = false, columnDefinition = "TEXT")
    private String libelleFr;

    @Column(name = "libelle_en", columnDefinition = "TEXT")
    private String libelleEn;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_acte", length = 30)
    private TypeActe typeActe;

    @Column(name = "actif", nullable = false)
    @Builder.Default
    private boolean actif = true;

    /** Peut être choisie sur une expression de besoin : active et produisant un acte. */
    public boolean estChoisissablePourBesoin() {
        return actif && typeActe != null;
    }
}
