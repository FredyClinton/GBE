package gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel;

import gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.dto.ClasseFonctionnelleRequest;
import gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.dto.ClasseFonctionnelleResponse;

import java.util.List;

public interface ClasseFonctionnelleService {

    List<ClasseFonctionnelleResponse> getAllClassesFonctionnelles();

    List<ClasseFonctionnelleResponse> getClassesFonctionnellesByExercice(String exerciceId);

    ClasseFonctionnelleResponse getClasseFonctionnelle(String classeId);

    ClasseFonctionnelleResponse createClasseFonctionnelle(ClasseFonctionnelleRequest request);

    ClasseFonctionnelleResponse updateClasseFonctionnelle(String classeId, ClasseFonctionnelleRequest request);

    void deleteClasseFonctionnelle(String classeId);
}
