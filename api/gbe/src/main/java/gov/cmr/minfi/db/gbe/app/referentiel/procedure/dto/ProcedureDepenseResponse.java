package gov.cmr.minfi.db.gbe.app.referentiel.procedure.dto;

import gov.cmr.minfi.db.gbe.app.budget.depense.engagement.TypeActe;

public record ProcedureDepenseResponse(
        String id,
        String code,
        String libelleFr,
        String libelleEn,
        TypeActe typeActe,
        boolean actif,
        boolean choisissablePourBesoin
) {}
