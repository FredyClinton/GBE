package gov.cmr.minfi.db.gbe.app.referentiel.programmatique.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Création / modification d'un programme. L'exercice et le code de section sont recopiés depuis la section ;
 * le numéro du programme est son code.
 */
public record ProgrammeRequest(
        @NotBlank @Pattern(regexp = "\\s*\\d{3}\\s*", message = "le code d'un programme compte 3 chiffres") String code,
        @NotBlank String libelleFr,
        String libelleEn,
        @NotBlank String sectionId
) {}
