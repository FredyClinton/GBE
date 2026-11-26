package gov.cmr.minfi.db.gbe.app.referentiel.procedure.dto;

import gov.cmr.minfi.db.gbe.app.budget.depense.engagement.TypeActe;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ProcedureDepenseRequest(
        @NotBlank @Pattern(regexp = "\\s*\\d{3}\\s*", message = "le code d'une procédure compte 3 chiffres")
        @Schema(example = "002") String code,
        @NotBlank @Schema(example = "LETTRE COMMANDE") String libelleFr,
        String libelleEn,
        @Schema(description = "Forme d'acte produite ; vide pour une procédure sans acte (pas encore choisissable sur un besoin)")
        TypeActe typeActe,
        @Schema(description = "Procédure proposée au choix ; vrai par défaut") Boolean actif
) {}
