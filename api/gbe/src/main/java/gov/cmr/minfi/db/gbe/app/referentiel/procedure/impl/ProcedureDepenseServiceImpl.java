package gov.cmr.minfi.db.gbe.app.referentiel.procedure.impl;

import gov.cmr.minfi.db.gbe.app.common.exception.BusinessException;
import gov.cmr.minfi.db.gbe.app.common.exception.ErrorCode;
import gov.cmr.minfi.db.gbe.app.referentiel.ReferentielMapper;
import gov.cmr.minfi.db.gbe.app.referentiel.procedure.ProcedureDepense;
import gov.cmr.minfi.db.gbe.app.referentiel.procedure.ProcedureDepenseRepository;
import gov.cmr.minfi.db.gbe.app.referentiel.procedure.ProcedureDepenseService;
import gov.cmr.minfi.db.gbe.app.referentiel.procedure.dto.ProcedureDepenseRequest;
import gov.cmr.minfi.db.gbe.app.referentiel.procedure.dto.ProcedureDepenseResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProcedureDepenseServiceImpl implements ProcedureDepenseService {

    private final ProcedureDepenseRepository procedureRepository;
    private final ReferentielMapper referentielMapper;

    @Override
    public List<ProcedureDepenseResponse> getProcedures(boolean activesSeulement) {
        return (activesSeulement ? procedureRepository.findByActifTrueOrderByCodeAsc()
                : procedureRepository.findAllByOrderByCodeAsc())
                .stream().map(referentielMapper::toProcedureDepenseResponse).toList();
    }

    @Override
    public ProcedureDepenseResponse getProcedure(String procedureId) {
        return referentielMapper.toProcedureDepenseResponse(findProcedure(procedureId));
    }

    @Override
    @Transactional
    public ProcedureDepenseResponse createProcedure(ProcedureDepenseRequest request) {
        final String code = request.code().trim();
        if (procedureRepository.existsByCode(code)) {
            throw new BusinessException(ErrorCode.PROCEDURE_ALREADY_EXISTS, code);
        }
        final ProcedureDepense procedure = ProcedureDepense.builder()
                .code(code)
                .libelleFr(request.libelleFr())
                .libelleEn(request.libelleEn())
                .typeActe(request.typeActe())
                .actif(request.actif() == null || request.actif())
                .build();
        procedureRepository.save(procedure);
        log.info("Procédure de dépense {} créée", code);
        return referentielMapper.toProcedureDepenseResponse(procedure);
    }

    @Override
    @Transactional
    public ProcedureDepenseResponse updateProcedure(String procedureId, ProcedureDepenseRequest request) {
        final ProcedureDepense procedure = findProcedure(procedureId);
        final String code = request.code().trim();
        final boolean changeStructure = !code.equals(procedure.getCode()) || request.typeActe() != procedure.getTypeActe();
        if (changeStructure) {
            if (procedureRepository.estUtilisee(procedureId)) {
                throw new BusinessException(ErrorCode.PROCEDURE_UTILISEE, procedure.getCode());
            }
            if (procedureRepository.existsByCodeAndIdNot(code, procedureId)) {
                throw new BusinessException(ErrorCode.PROCEDURE_ALREADY_EXISTS, code);
            }
            procedure.setCode(code);
            procedure.setTypeActe(request.typeActe());
        }
        procedure.setLibelleFr(request.libelleFr());
        procedure.setLibelleEn(request.libelleEn());
        if (request.actif() != null) {
            procedure.setActif(request.actif());
        }
        log.info("Procédure de dépense {} modifiée", procedureId);
        return referentielMapper.toProcedureDepenseResponse(procedure);
    }

    @Override
    @Transactional
    public void deleteProcedure(String procedureId) {
        final ProcedureDepense procedure = findProcedure(procedureId);
        if (procedureRepository.estUtilisee(procedureId)) {
            throw new BusinessException(ErrorCode.PROCEDURE_UTILISEE, procedure.getCode());
        }
        procedureRepository.delete(procedure);
        log.info("Procédure de dépense {} supprimée", procedure.getCode());
    }

    private ProcedureDepense findProcedure(String procedureId) {
        return procedureRepository.findById(procedureId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROCEDURE_NOT_FOUND, procedureId));
    }
}
