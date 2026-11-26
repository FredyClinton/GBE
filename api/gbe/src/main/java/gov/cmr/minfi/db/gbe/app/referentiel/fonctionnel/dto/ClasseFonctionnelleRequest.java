package gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Création / modification d'une classe fonctionnelle ; le code de l'exercice est recopié de l'exercice. */
public record ClasseFonctionnelleRequest(
        @NotBlank @Size(max = 10) @Schema(description = "Code de la classe fonctionnelle", example = "0112") String code,
        @NotBlank String libelleFr,
        String libelleEn,
        @NotBlank String exerciceId
) {}
