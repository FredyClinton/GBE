package gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel;

import gov.cmr.minfi.db.gbe.app.common.audit.BaseEntity;
import gov.cmr.minfi.db.gbe.app.referentiel.exercice.Exercice;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Classe de la classification fonctionnelle (ex. « 0112 » dans l'imputation imprimée).
 * Code unique dans son exercice ; le code de l'exercice est recopié de l'exercice, comme pour les natures économiques.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Table(name = "classe_fonctionnelle")
public class ClasseFonctionnelle extends BaseEntity {

    @Column(name = "code", nullable = false, length = 10)
    private String code;

    @Column(name = "libelle_fr", nullable = false, columnDefinition = "TEXT")
    private String libelleFr;

    @Column(name = "libelle_en", columnDefinition = "TEXT")
    private String libelleEn;

    @Column(name = "code_exercice")
    private String codeExercice;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exercice_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_classe_fonctionnelle_exercice"))
    private Exercice exercice;
}
