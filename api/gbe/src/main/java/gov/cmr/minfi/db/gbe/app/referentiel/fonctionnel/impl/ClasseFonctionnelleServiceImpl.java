package gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import gov.cmr.minfi.db.gbe.app.common.exception.BusinessException;
import gov.cmr.minfi.db.gbe.app.common.exception.ErrorCode;
import gov.cmr.minfi.db.gbe.app.referentiel.ReferentielMapper;
import gov.cmr.minfi.db.gbe.app.referentiel.exercice.Exercice;
import gov.cmr.minfi.db.gbe.app.referentiel.exercice.ExerciceRepository;
import gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.ClasseFonctionnelle;
import gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.ClasseFonctionnelleRepository;
import gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.ClasseFonctionnelleService;
import gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.dto.ClasseFonctionnelleRequest;
import gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.dto.ClasseFonctionnelleResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Classification fonctionnelle : code unique dans l'exercice, code de l'exercice recopié de l'exercice (jamais pris
 * dans la requête). Rattachée à rien pour l'instant : la suppression est libre.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClasseFonctionnelleServiceImpl implements ClasseFonctionnelleService {

    private final ClasseFonctionnelleRepository classeFonctionnelleRepository;
    private final ExerciceRepository exerciceRepository;
    private final ReferentielMapper referentielMapper;

    @Override
    public List<ClasseFonctionnelleResponse> getAllClassesFonctionnelles() {
        return classeFonctionnelleRepository.findAllByOrderByCodeAsc().stream()
                .map(referentielMapper::toClasseFonctionnelleResponse).toList();
    }

    @Override
    public List<ClasseFonctionnelleResponse> getClassesFonctionnellesByExercice(String exerciceId) {
        return classeFonctionnelleRepository.findByExerciceIdOrderByCodeAsc(exerciceId).stream()
                .map(referentielMapper::toClasseFonctionnelleResponse).toList();
    }

    @Override
    public ClasseFonctionnelleResponse getClasseFonctionnelle(String classeId) {
        return referentielMapper.toClasseFonctionnelleResponse(findClasse(classeId));
    }

    @Override
    @Transactional
    public ClasseFonctionnelleResponse createClasseFonctionnelle(ClasseFonctionnelleRequest request) {
        final String code = request.code().trim();
        final Exercice exercice = findExercice(request.exerciceId());
        if (classeFonctionnelleRepository.existsByCodeAndExerciceId(code, exercice.getId())) {
            throw new BusinessException(ErrorCode.CLASSE_FONCTIONNELLE_ALREADY_EXISTS, code);
        }
        final ClasseFonctionnelle classe = ClasseFonctionnelle.builder()
                .code(code)
                .libelleFr(request.libelleFr())
                .libelleEn(request.libelleEn())
                .build();
        rattacher(classe, exercice);
        classeFonctionnelleRepository.save(classe);
        log.info("Classe fonctionnelle {} créée (exercice {})", code, exercice.getAnnee());
        return referentielMapper.toClasseFonctionnelleResponse(classe);
    }

    @Override
    @Transactional
    public ClasseFonctionnelleResponse updateClasseFonctionnelle(String classeId, ClasseFonctionnelleRequest request) {
        final ClasseFonctionnelle classe = findClasse(classeId);
        final String code = request.code().trim();
        final Exercice exercice = findExercice(request.exerciceId());
        if (classeFonctionnelleRepository.existsByCodeAndExerciceIdAndIdNot(code, exercice.getId(), classeId)) {
            throw new BusinessException(ErrorCode.CLASSE_FONCTIONNELLE_ALREADY_EXISTS, code);
        }
        classe.setCode(code);
        classe.setLibelleFr(request.libelleFr());
        classe.setLibelleEn(request.libelleEn());
        rattacher(classe, exercice);
        log.info("Classe fonctionnelle {} modifiée", classeId);
        return referentielMapper.toClasseFonctionnelleResponse(classe);
    }

    @Override
    @Transactional
    public void deleteClasseFonctionnelle(String classeId) {
        classeFonctionnelleRepository.delete(findClasse(classeId));
        log.info("Classe fonctionnelle {} supprimée", classeId);
    }

    private static void rattacher(ClasseFonctionnelle classe, Exercice exercice) {
        classe.setExercice(exercice);
        classe.setCodeExercice(exercice.getCodeExercice() == null ? null : String.valueOf(exercice.getCodeExercice()));
    }

    private ClasseFonctionnelle findClasse(String classeId) {
        return classeFonctionnelleRepository.findById(classeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CLASSE_FONCTIONNELLE_NOT_FOUND, classeId));
    }

    private Exercice findExercice(String exerciceId) {
        return exerciceRepository.findById(exerciceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, exerciceId));
    }
}
