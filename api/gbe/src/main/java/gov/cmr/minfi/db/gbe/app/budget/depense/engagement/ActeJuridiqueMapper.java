package gov.cmr.minfi.db.gbe.app.budget.depense.engagement;

import org.mapstruct.InheritConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import gov.cmr.minfi.db.gbe.app.budget.depense.engagement.dto.ActeJuridiqueResponse;
import gov.cmr.minfi.db.gbe.app.budget.depense.soumission.LigneSoumission;
import gov.cmr.minfi.db.gbe.app.budget.depense.soumission.dto.LigneSoumissionResponse;

/**
 * Sans {@code uses} : un mapper qui en utilise un autre est généré avec un constructeur {@code @Autowired}.
 * La conversion des lignes d'offre est donc déclarée ici ({@link #toLigne}), avec les mêmes règles que
 * {@code SoumissionMapper.toResponse(LigneSoumission)}.
 */
@Mapper(componentModel = "spring")
public interface ActeJuridiqueMapper {

    @Mapping(target = "delaiLivraisonMois", source = "bonDeCommande.delaiLivraisonMois")
    @Mapping(target = "referenceDevis", source = "bonDeCommande.referenceDevis")
    @Mapping(target = "besoinId", source = "expressionBesoin.id")
    @Mapping(target = "besoinReference", source = "expressionBesoin.reference")
    @Mapping(target = "soumissionId", source = "soumission.id")
    @Mapping(target = "soumissionNumero", source = "soumission.numero")
    @Mapping(target = "structureEmettriceCode", source = "expressionBesoin.chapitre.codeComplet")
    @Mapping(target = "structureEmettriceLibelle", source = "expressionBesoin.chapitre.libelleFr")
    @Mapping(target = "beneficiaireCode", source = "expressionBesoin.beneficiaire.codeComplet")
    @Mapping(target = "beneficiaireLibelle", source = "expressionBesoin.beneficiaire.libelleFr")
    @Mapping(target = "exerciceCode", source = "expressionBesoin.exercice.codeExercice")
    @Mapping(target = "sectionCode", source = "expressionBesoin.section.codeSection")
    @Mapping(target = "programmeNumero", source = "expressionBesoin.programme.numero")
    @Mapping(target = "programmeLibelle", source = "expressionBesoin.programme.libelleFr")
    @Mapping(target = "actionNumero", source = "expressionBesoin.tache.action.numero")
    @Mapping(target = "actionLibelle", source = "expressionBesoin.tache.action.libelleFr")
    @Mapping(target = "activiteCode", source = "expressionBesoin.tache.activite.code")
    @Mapping(target = "activiteLibelle", source = "expressionBesoin.tache.activite.libelle")
    @Mapping(target = "tacheCode", source = "expressionBesoin.tache.code")
    @Mapping(target = "tacheLibelle", source = "expressionBesoin.tache.libelle")
    @Mapping(target = "natureEconomiqueCode", source = "expressionBesoin.natureEconomique.code")
    @Mapping(target = "natureEconomiqueLibelle", source = "expressionBesoin.natureEconomique.libelleFr")
    @Mapping(target = "creditBudgetaireId", source = "creditBudgetaire.id")
    @Mapping(target = "reservationNumero", source = "reservation.numero")
    @Mapping(target = "montantReserve", source = "reservation.montant")
    @Mapping(target = "reservationStatut", source = "reservation.statut")
    @Mapping(target = "signataireId", source = "signataire.id")
    @Mapping(target = "signataireNom", expression = "java(nomSignataire(acte))")
    @Mapping(target = "fournisseurId", source = "soumission.fournisseur.id")
    @Mapping(target = "fournisseurNiu", source = "soumission.fournisseur.niu")
    @Mapping(target = "fournisseurRaisonSociale", source = "soumission.fournisseur.raisonSociale")
    @Mapping(target = "fournisseurAdresse", source = "soumission.fournisseur.adresse")
    @Mapping(target = "fournisseurTelephone", source = "soumission.fournisseur.telephone")
    @Mapping(target = "rib", source = "soumission.coordonneeBancaire.rib")
    @Mapping(target = "lignes", source = "soumission.lignes")
    ActeJuridiqueResponse toResponse(ActeJuridique acte);

    /** Pour les listes : sans les lignes (pas de chargement supplémentaire). */
    @InheritConfiguration(name = "toResponse")
    @Mapping(target = "lignes", ignore = true)
    ActeJuridiqueResponse toResume(ActeJuridique acte);

    /** Espace fournisseur : sans la ligne de crédit ni la réservation (données internes à l'administration). */
    @InheritConfiguration(name = "toResponse")
    @Mapping(target = "creditBudgetaireId", ignore = true)
    @Mapping(target = "reservationNumero", ignore = true)
    @Mapping(target = "montantReserve", ignore = true)
    @Mapping(target = "reservationStatut", ignore = true)
    @Mapping(target = "signataireId", ignore = true)
    ActeJuridiqueResponse toActeFournisseur(ActeJuridique acte);

    /** Pour les listes de l'espace fournisseur : sans les lignes. */
    @InheritConfiguration(name = "toActeFournisseur")
    @Mapping(target = "lignes", ignore = true)
    ActeJuridiqueResponse toActeFournisseurResume(ActeJuridique acte);

    /** Ligne de l'offre retenue, recopiée dans l'acte (mêmes règles que SoumissionMapper). */
    @Mapping(target = "ligneBesoinId", source = "ligneBesoin.id")
    @Mapping(target = "matiereReference", source = "ligneBesoin.matiere.reference")
    @Mapping(target = "matiereLibelle", source = "ligneBesoin.matiere.libelle")
    @Mapping(target = "quantiteDemandee", source = "ligneBesoin.quantiteDemandee")
    LigneSoumissionResponse toLigne(LigneSoumission ligne);

    default String nomSignataire(ActeJuridique acte) {
        return acte.getSignataire() == null ? null
                : acte.getSignataire().getFirstName() + " " + acte.getSignataire().getLastName();
    }
}
