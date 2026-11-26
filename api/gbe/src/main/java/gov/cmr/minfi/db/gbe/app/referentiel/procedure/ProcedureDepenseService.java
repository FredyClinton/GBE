package gov.cmr.minfi.db.gbe.app.referentiel.procedure;

import gov.cmr.minfi.db.gbe.app.referentiel.procedure.dto.ProcedureDepenseRequest;
import gov.cmr.minfi.db.gbe.app.referentiel.procedure.dto.ProcedureDepenseResponse;

import java.util.List;

public interface ProcedureDepenseService {

    /** @param activesSeulement vrai : seulement les procédures proposées au choix */
    List<ProcedureDepenseResponse> getProcedures(boolean activesSeulement);

    ProcedureDepenseResponse getProcedure(String procedureId);

    ProcedureDepenseResponse createProcedure(ProcedureDepenseRequest request);

    /** Une procédure utilisée par un besoin garde son code et sa forme d'acte ; libellés et activité restent modifiables. */
    ProcedureDepenseResponse updateProcedure(String procedureId, ProcedureDepenseRequest request);

    /** Refusé si un besoin l'utilise : la désactiver à la place. */
    void deleteProcedure(String procedureId);
}
