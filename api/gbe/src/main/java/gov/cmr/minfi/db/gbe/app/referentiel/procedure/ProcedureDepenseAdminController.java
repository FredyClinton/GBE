package gov.cmr.minfi.db.gbe.app.referentiel.procedure;

import gov.cmr.minfi.db.gbe.app.common.config.OpenApiTags;
import gov.cmr.minfi.db.gbe.app.referentiel.procedure.dto.ProcedureDepenseRequest;
import gov.cmr.minfi.db.gbe.app.referentiel.procedure.dto.ProcedureDepenseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Gestion des procédures de dépense. Même permission que les autres référentiels. */
@RestController
@RequestMapping("/api/v1/admin/procedures-depense")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('MANAGE_USERS')")
@Tag(name = OpenApiTags.REF_PROCEDURES_DEPENSE)
public class ProcedureDepenseAdminController {

    private final ProcedureDepenseService procedureService;

    @Operation(
        summary = "Créer une procédure de dépense",
        description = "Ajoute une procédure : code unique à 3 chiffres, libellés, forme d'acte produite (facultative) et activité (vraie par défaut)."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Procédure créée"),
        @ApiResponse(responseCode = "400", description = "Code déjà utilisé ou données invalides"),
        @ApiResponse(responseCode = "403", description = "Permission MANAGE_USERS manquante")
    })
    @PostMapping
    public ResponseEntity<ProcedureDepenseResponse> createProcedure(@Valid @RequestBody ProcedureDepenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(procedureService.createProcedure(request));
    }

    @Operation(
        summary = "Modifier une procédure de dépense",
        description = "Met à jour une procédure. " +
            "Une procédure utilisée par un besoin garde son code et sa forme d'acte : seuls ses libellés et son activité changent."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Procédure modifiée"),
        @ApiResponse(responseCode = "400", description = "Code déjà utilisé, données invalides, ou procédure utilisée (PROCEDURE_UTILISEE)"),
        @ApiResponse(responseCode = "403", description = "Permission MANAGE_USERS manquante"),
        @ApiResponse(responseCode = "404", description = "Procédure introuvable")
    })
    @PutMapping("/{procedureId}")
    public ResponseEntity<ProcedureDepenseResponse> updateProcedure(@Parameter(description = "Identifiant de la procédure", required = true) @PathVariable String procedureId, @Valid @RequestBody ProcedureDepenseRequest request) {
        return ResponseEntity.ok(procedureService.updateProcedure(procedureId, request));
    }

    @Operation(
        summary = "Supprimer une procédure de dépense",
        description = "Supprime une procédure qu'aucun besoin n'utilise. " +
            "Une procédure utilisée se désactive (actif = false) au lieu d'être supprimée."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Procédure supprimée"),
        @ApiResponse(responseCode = "400", description = "Procédure utilisée par un besoin (PROCEDURE_UTILISEE)"),
        @ApiResponse(responseCode = "403", description = "Permission MANAGE_USERS manquante"),
        @ApiResponse(responseCode = "404", description = "Procédure introuvable")
    })
    @DeleteMapping("/{procedureId}")
    public ResponseEntity<Void> deleteProcedure(@Parameter(description = "Identifiant de la procédure", required = true) @PathVariable String procedureId) {
        procedureService.deleteProcedure(procedureId);
        return ResponseEntity.noContent().build();
    }
}
