package gov.cmr.minfi.db.gbe.app.referentiel.programmatique.impl;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import gov.cmr.minfi.db.gbe.app.common.exception.BusinessException;
import gov.cmr.minfi.db.gbe.app.common.exception.ErrorCode;
import gov.cmr.minfi.db.gbe.app.referentiel.ReferentielMapper;
import gov.cmr.minfi.db.gbe.app.referentiel.administratif.Section;
import gov.cmr.minfi.db.gbe.app.referentiel.administratif.SectionRepository;
import gov.cmr.minfi.db.gbe.app.referentiel.exercice.Exercice;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.Programme;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.ProgrammeRepository;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.ProgrammeService;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.dto.ProgrammeRequest;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.dto.ProgrammeResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Programmes : l'exercice et le code de section sont recopiés depuis la section, jamais pris dans la requête.
 * Un programme utilisé (actions, activités, tâches, crédits, besoins, mandats) garde son code et sa section, car ils
 * sont recopiés ailleurs (actions.code_programme, credit_budgetaire.code_imputation…), et ne peut pas être supprimé ;
 * seuls ses libellés restent modifiables.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProgrammeServiceImpl implements ProgrammeService {

    private final ProgrammeRepository programmeRepository;
    private final SectionRepository sectionRepository;
    private final ReferentielMapper referentielMapper;

    @Override
    public List<ProgrammeResponse> getAllProgrammes() {
        return programmeRepository.findAll().stream().map(referentielMapper::toProgrammeResponse).toList();
    }

    @Override
    public List<ProgrammeResponse> getProgrammesBySection(String sectionId) {
        return programmeRepository.findBySectionId(sectionId).stream().map(referentielMapper::toProgrammeResponse).toList();
    }

    @Override
    public List<ProgrammeResponse> getProgrammesByExercice(String exerciceId) {
        return programmeRepository.findByExerciceId(exerciceId).stream().map(referentielMapper::toProgrammeResponse).toList();
    }

    @Override
    public ProgrammeResponse getProgramme(String programmeId) {
        return referentielMapper.toProgrammeResponse(findProgramme(programmeId));
    }

    @Override
    @Transactional
    public ProgrammeResponse createProgramme(ProgrammeRequest request) {
        final String code = request.code().trim();
        final Section section = findSection(request.sectionId());
        final Exercice exercice = exerciceDe(section);
        if (programmeRepository.existsByCodeAndExerciceId(code, exercice.getId())) {
            throw new BusinessException(ErrorCode.PROGRAMME_ALREADY_EXISTS, code);
        }
        final Programme programme = Programme.builder()
                .code(code)
                .numero(code)
                .libelleFr(request.libelleFr())
                .libelleEn(request.libelleEn())
                .build();
        rattacher(programme, section, exercice);
        programmeRepository.save(programme);
        log.info("Programme {} créé dans la section {}", code, section.getCodeSection());
        return referentielMapper.toProgrammeResponse(programme);
    }

    @Override
    @Transactional
    public ProgrammeResponse updateProgramme(String programmeId, ProgrammeRequest request) {
        final Programme programme = findProgramme(programmeId);
        final String code = request.code().trim();
        final boolean changeStructure = !code.equals(programme.getCode())
                || programme.getSection() == null
                || !Objects.equals(programme.getSection().getId(), request.sectionId());

        if (changeStructure) {
            if (programmeRepository.estUtilise(programmeId)) {
                throw new BusinessException(ErrorCode.PROGRAMME_UTILISE, programme.getCode());
            }
            final Section section = findSection(request.sectionId());
            final Exercice exercice = exerciceDe(section);
            if (programmeRepository.existsByCodeAndExerciceIdAndIdNot(code, exercice.getId(), programmeId)) {
                throw new BusinessException(ErrorCode.PROGRAMME_ALREADY_EXISTS, code);
            }
            programme.setCode(code);
            programme.setNumero(code);
            rattacher(programme, section, exercice);
        }
        programme.setLibelleFr(request.libelleFr());
        programme.setLibelleEn(request.libelleEn());
        programmeRepository.save(programme);
        log.info("Programme {} modifié", programmeId);
        return referentielMapper.toProgrammeResponse(programme);
    }

    @Override
    @Transactional
    public void deleteProgramme(String programmeId) {
        final Programme programme = findProgramme(programmeId);
        if (programmeRepository.estUtilise(programmeId)) {
            throw new BusinessException(ErrorCode.PROGRAMME_UTILISE, programme.getCode());
        }
        programmeRepository.delete(programme);
        log.info("Programme {} supprimé", programmeId);
    }

    private static void rattacher(Programme programme, Section section, Exercice exercice) {
        programme.setSection(section);
        programme.setCodeSection(section.getCodeSection());
        programme.setExercice(exercice);
        programme.setCodeExercice(exercice.getCodeExercice() == null ? null : String.valueOf(exercice.getCodeExercice()));
    }

    private static Exercice exerciceDe(Section section) {
        if (section.getExercice() == null) {
            throw new BusinessException(ErrorCode.SECTION_SANS_EXERCICE, section.getCodeSection());
        }
        return section.getExercice();
    }

    private Programme findProgramme(String programmeId) {
        return programmeRepository.findById(programmeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROGRAMME_NOT_FOUND, programmeId));
    }

    private Section findSection(String sectionId) {
        return sectionRepository.findById(sectionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, sectionId));
    }
}
