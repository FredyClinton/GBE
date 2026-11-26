package gov.cmr.minfi.db.gbe.app.referentiel.procedure;

import gov.cmr.minfi.db.gbe.app.common.config.OpenApiTags;
import gov.cmr.minfi.db.gbe.app.referentiel.procedure.dto.ProcedureDepenseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Consultation des procédures de dépense (tout utilisateur authentifié). */
@RestController
@RequestMapping("/api/v1/referentiel/procedures-depense")
@RequiredArgsConstructor
@Tag(name = OpenApiTags.REF_PROCEDURES_DEPENSE)
public class ProcedureDepenseController {

    private final ProcedureDepenseService procedureService;

    @Operation(
        summary = "Lister les procédures de dépense",
        description = "Retourne les procédures de dépense triées par code. " +
            "choisissablePourBesoin indique celles qu'on peut choisir sur une expression de besoin (actives et produisant un acte)."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Liste des procédures")
    })
    @GetMapping
    public ResponseEntity<List<ProcedureDepenseResponse>> getProcedures(
            @Parameter(description = "Vrai : seulement les procédures actives") @RequestParam(defaultValue = "false") boolean actives) {
        return ResponseEntity.ok(procedureService.getProcedures(actives));
    }

    @Operation(
        summary = "Consulter une procédure de dépense",
        description = "Retourne une procédure de dépense."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Procédure trouvée"),
        @ApiResponse(responseCode = "404", description = "Procédure introuvable")
    })
    @GetMapping("/{procedureId}")
    public ResponseEntity<ProcedureDepenseResponse> getProcedure(@Parameter(description = "Identifiant de la procédure", required = true) @PathVariable String procedureId) {
        return ResponseEntity.ok(procedureService.getProcedure(procedureId));
    }
}
