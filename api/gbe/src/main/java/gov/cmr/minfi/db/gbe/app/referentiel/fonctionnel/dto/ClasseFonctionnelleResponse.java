package gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.dto;

public record ClasseFonctionnelleResponse(
        String id,
        String code,
        String libelleFr,
        String libelleEn,
        String codeExercice,
        String exerciceId
) {}
