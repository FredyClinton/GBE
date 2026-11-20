package gov.cmr.minfi.db.gbe.app.referentiel.programmatique.impl;

import gov.cmr.minfi.db.gbe.app.common.exception.BusinessException;
import gov.cmr.minfi.db.gbe.app.common.exception.ErrorCode;
import gov.cmr.minfi.db.gbe.app.referentiel.ReferentielMapper;
import gov.cmr.minfi.db.gbe.app.referentiel.administratif.Section;
import gov.cmr.minfi.db.gbe.app.referentiel.administratif.SectionRepository;
import gov.cmr.minfi.db.gbe.app.referentiel.exercice.Exercice;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.Programme;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.ProgrammeRepository;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.dto.ProgrammeRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProgrammeServiceImplTest {

    private static final Exercice EXERCICE = Exercice.builder().id("E2026").codeExercice(60).build();
    private static final Section SECTION = Section.builder().id("S").codeSection("15").exercice(EXERCICE).build();
    private static final Section AUTRE_SECTION = Section.builder().id("S2").codeSection("17").exercice(EXERCICE).build();

    @Mock private ProgrammeRepository programmeRepository;
    @Mock private SectionRepository sectionRepository;
    @Mock private ReferentielMapper referentielMapper;
    @InjectMocks private ProgrammeServiceImpl service;

    private static Programme programme() {
        return Programme.builder().id("P").code("181").numero("181").libelleFr("Ancien")
                .section(SECTION).codeSection("15").exercice(EXERCICE).codeExercice("60").build();
    }

    private static ErrorCode code(Runnable r) {
        try {
            r.run();
        } catch (BusinessException e) {
            return e.getErrorCode();
        }
        throw new AssertionError("BusinessException attendue");
    }

    @Test
    void creation_recopieExerciceEtCodeDeLaSection() {
        when(sectionRepository.findById("S")).thenReturn(Optional.of(SECTION));

        service.createProgramme(new ProgrammeRequest(" 999 ", "Programme test", "Test", "S"));

        final ArgumentCaptor<Programme> captor = ArgumentCaptor.forClass(Programme.class);
        verify(programmeRepository).save(captor.capture());
        final Programme p = captor.getValue();
        assertThat(p.getCode()).isEqualTo("999");
        assertThat(p.getNumero()).isEqualTo("999");
        assertThat(p.getSection()).isSameAs(SECTION);
        assertThat(p.getCodeSection()).isEqualTo("15");
        assertThat(p.getExercice()).isSameAs(EXERCICE);
        assertThat(p.getCodeExercice()).isEqualTo("60");
    }

    @Test
    void creation_codeDejaPrisDansLExercice_refusee() {
        when(sectionRepository.findById("S")).thenReturn(Optional.of(SECTION));
        when(programmeRepository.existsByCodeAndExerciceId("181", "E2026")).thenReturn(true);

        assertThat(code(() -> service.createProgramme(new ProgrammeRequest("181", "x", null, "S"))))
                .isEqualTo(ErrorCode.PROGRAMME_ALREADY_EXISTS);
        verify(programmeRepository, never()).save(any());
    }

    @Test
    void creation_sectionSansExercice_refusee() {
        when(sectionRepository.findById("S0")).thenReturn(Optional.of(Section.builder().id("S0").codeSection("99").build()));

        assertThat(code(() -> service.createProgramme(new ProgrammeRequest("999", "x", null, "S0"))))
                .isEqualTo(ErrorCode.SECTION_SANS_EXERCICE);
    }

    @Test
    void modification_programmeUtilise_libellesSeulementAcceptes() {
        final Programme p = programme();
        when(programmeRepository.findById("P")).thenReturn(Optional.of(p));
        when(programmeRepository.estUtilise("P")).thenReturn(true);

        service.updateProgramme("P", new ProgrammeRequest("181", "Nouveau", "New", "S"));

        assertThat(p.getLibelleFr()).isEqualTo("Nouveau");
        assertThat(p.getLibelleEn()).isEqualTo("New");
        verify(programmeRepository).save(p);
    }

    @Test
    void modification_programmeUtilise_changementDeCodeOuSection_refuse() {
        when(programmeRepository.findById("P")).thenReturn(Optional.of(programme()));
        when(programmeRepository.estUtilise("P")).thenReturn(true);

        assertThat(code(() -> service.updateProgramme("P", new ProgrammeRequest("182", "x", null, "S"))))
                .isEqualTo(ErrorCode.PROGRAMME_UTILISE);
        assertThat(code(() -> service.updateProgramme("P", new ProgrammeRequest("181", "x", null, "S2"))))
                .isEqualTo(ErrorCode.PROGRAMME_UTILISE);
        verify(programmeRepository, never()).save(any());
    }

    @Test
    void modification_programmeLibre_changeDeSection() {
        final Programme p = programme();
        when(programmeRepository.findById("P")).thenReturn(Optional.of(p));
        when(sectionRepository.findById("S2")).thenReturn(Optional.of(AUTRE_SECTION));

        service.updateProgramme("P", new ProgrammeRequest("182", "x", null, "S2"));

        assertThat(p.getCode()).isEqualTo("182");
        assertThat(p.getSection()).isSameAs(AUTRE_SECTION);
        assertThat(p.getCodeSection()).isEqualTo("17");
    }

    @Test
    void suppression_programmeUtilise_refusee() {
        when(programmeRepository.findById("P")).thenReturn(Optional.of(programme()));
        when(programmeRepository.estUtilise("P")).thenReturn(true);

        assertThat(code(() -> service.deleteProgramme("P"))).isEqualTo(ErrorCode.PROGRAMME_UTILISE);
        verify(programmeRepository, never()).delete(any());
    }

    @Test
    void programmeInconnu_404() {
        when(programmeRepository.findById("X")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteProgramme("X"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PROGRAMME_NOT_FOUND);
    }
}
