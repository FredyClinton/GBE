package gov.cmr.minfi.db.gbe.app.referentiel.programmatique;

import java.util.List;

import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.dto.ProgrammeRequest;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.dto.ProgrammeResponse;

public interface ProgrammeService {

    List<ProgrammeResponse> getAllProgrammes();

    List<ProgrammeResponse> getProgrammesBySection(String sectionId);

    List<ProgrammeResponse> getProgrammesByExercice(String exerciceId);

    ProgrammeResponse getProgramme(String programmeId);

    ProgrammeResponse createProgramme(ProgrammeRequest request);

    ProgrammeResponse updateProgramme(String programmeId, ProgrammeRequest request);

    void deleteProgramme(String programmeId);
}
