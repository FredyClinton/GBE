package gov.cmr.minfi.db.gbe.app.budget.depense.besoin;

import gov.cmr.minfi.db.gbe.app.budget.depense.besoin.dto.BesoinOuvertResponse;
import gov.cmr.minfi.db.gbe.app.budget.depense.besoin.dto.ExpressionBesoinResponse;
import gov.cmr.minfi.db.gbe.app.budget.depense.besoin.dto.LigneBesoinResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ExpressionBesoinMapper {

    @Mapping(target = "tacheId", source = "tache.id")
    @Mapping(target = "tacheCode", source = "tache.code")
    @Mapping(target = "tacheLibelle", source = "tache.libelle")
    @Mapping(target = "programmeId", source = "programme.id")
    @Mapping(target = "sectionId", source = "section.id")
    @Mapping(target = "exerciceId", source = "exercice.id")
    @Mapping(target = "chapitreId", source = "chapitre.id")
    @Mapping(target = "chapitreCode", source = "chapitre.codeComplet")
    @Mapping(target = "beneficiaireId", source = "beneficiaire.id")
    @Mapping(target = "beneficiaireCode", source = "beneficiaire.codeComplet")
    @Mapping(target = "beneficiaireLibelle", source = "beneficiaire.libelleFr")
    @Mapping(target = "natureEconomiqueId", source = "natureEconomique.id")
    @Mapping(target = "natureEconomiqueCode", source = "natureEconomique.code")
    @Mapping(target = "natureEconomiqueLibelle", source = "natureEconomique.libelleFr")
    @Mapping(target = "procedureId", source = "procedure.id")
    @Mapping(target = "procedureCode", source = "procedure.code")
    @Mapping(target = "procedureLibelle", source = "procedure.libelleFr")
    ExpressionBesoinResponse toResponse(ExpressionBesoin besoin);

    /** Pour les listes : sans les lignes ni les libellés des référentiels (pas de chargement supplémentaire). */
    @Mapping(target = "tacheId", source = "tache.id")
    @Mapping(target = "tacheCode", source = "tache.code")
    @Mapping(target = "tacheLibelle", source = "tache.libelle")
    @Mapping(target = "programmeId", source = "programme.id")
    @Mapping(target = "sectionId", source = "section.id")
    @Mapping(target = "exerciceId", source = "exercice.id")
    @Mapping(target = "chapitreId", source = "chapitre.id")
    @Mapping(target = "chapitreCode", ignore = true)
    @Mapping(target = "beneficiaireId", source = "beneficiaire.id")
    @Mapping(target = "beneficiaireCode", ignore = true)
    @Mapping(target = "beneficiaireLibelle", ignore = true)
    @Mapping(target = "natureEconomiqueId", source = "natureEconomique.id")
    @Mapping(target = "natureEconomiqueCode", ignore = true)
    @Mapping(target = "natureEconomiqueLibelle", ignore = true)
    @Mapping(target = "procedureId", source = "procedure.id")
    @Mapping(target = "procedureCode", ignore = true)
    @Mapping(target = "procedureLibelle", ignore = true)
    @Mapping(target = "lignes", ignore = true)
    ExpressionBesoinResponse toResume(ExpressionBesoin besoin);

    @Mapping(target = "sectionLibelle", source = "section.libelleFr")
    @Mapping(target = "structureEmettrice", source = "chapitre.libelleFr")
    @Mapping(target = "beneficiaire", source = "beneficiaire.libelleFr")
    @Mapping(target = "natureEconomiqueCode", source = "natureEconomique.code")
    @Mapping(target = "natureEconomiqueLibelle", source = "natureEconomique.libelleFr")
    BesoinOuvertResponse toBesoinOuvert(ExpressionBesoin besoin);

    /** Pour les listes publiques : sans les lignes. */
    @Mapping(target = "sectionLibelle", source = "section.libelleFr")
    @Mapping(target = "structureEmettrice", source = "chapitre.libelleFr")
    @Mapping(target = "beneficiaire", source = "beneficiaire.libelleFr")
    @Mapping(target = "natureEconomiqueCode", source = "natureEconomique.code")
    @Mapping(target = "natureEconomiqueLibelle", source = "natureEconomique.libelleFr")
    @Mapping(target = "lignes", ignore = true)
    BesoinOuvertResponse toBesoinOuvertResume(ExpressionBesoin besoin);

    @Mapping(target = "matiereId", source = "matiere.id")
    @Mapping(target = "matiereReference", source = "matiere.reference")
    @Mapping(target = "matiereLibelle", source = "matiere.libelle")
    LigneBesoinResponse toResponse(LigneBesoin ligne);
}
