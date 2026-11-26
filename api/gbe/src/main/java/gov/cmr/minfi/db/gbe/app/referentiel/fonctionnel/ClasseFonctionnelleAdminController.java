package gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel;

import gov.cmr.minfi.db.gbe.app.common.config.OpenApiTags;
import gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.dto.ClasseFonctionnelleRequest;
import gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.dto.ClasseFonctionnelleResponse;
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

/** Gestion de la classification fonctionnelle. Même permission que les autres référentiels. */
@RestController
@RequestMapping("/api/v1/admin/classes-fonctionnelles")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('MANAGE_USERS')")
@Tag(name = OpenApiTags.REF_CLASSES_FONCTIONNELLES)
public class ClasseFonctionnelleAdminController {

    private final ClasseFonctionnelleService classeFonctionnelleService;

    @Operation(
        summary = "Créer une classe fonctionnelle",
        description = "Ajoute une classe à la classification fonctionnelle d'un exercice : code unique dans l'exercice et libellés. " +
            "Le code de l'exercice est recopié de l'exercice."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Classe fonctionnelle créée"),
        @ApiResponse(responseCode = "400", description = "Code déjà utilisé dans l'exercice ou données invalides"),
        @ApiResponse(responseCode = "403", description = "Permission MANAGE_USERS manquante"),
        @ApiResponse(responseCode = "404", description = "Exercice introuvable")
    })
    @PostMapping
    public ResponseEntity<ClasseFonctionnelleResponse> createClasseFonctionnelle(@Valid @RequestBody ClasseFonctionnelleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(classeFonctionnelleService.createClasseFonctionnelle(request));
    }

    @Operation(
        summary = "Modifier une classe fonctionnelle",
        description = "Met à jour le code, les libellés et l'exercice d'une classe fonctionnelle."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Classe fonctionnelle modifiée"),
        @ApiResponse(responseCode = "400", description = "Code déjà utilisé dans l'exercice ou données invalides"),
        @ApiResponse(responseCode = "403", description = "Permission MANAGE_USERS manquante"),
        @ApiResponse(responseCode = "404", description = "Classe fonctionnelle ou exercice introuvable")
    })
    @PutMapping("/{classeId}")
    public ResponseEntity<ClasseFonctionnelleResponse> updateClasseFonctionnelle(@Parameter(description = "Identifiant de la classe fonctionnelle", required = true) @PathVariable String classeId, @Valid @RequestBody ClasseFonctionnelleRequest request) {
        return ResponseEntity.ok(classeFonctionnelleService.updateClasseFonctionnelle(classeId, request));
    }

    @Operation(
        summary = "Supprimer une classe fonctionnelle",
        description = "Retire une classe de la classification fonctionnelle."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Classe fonctionnelle supprimée"),
        @ApiResponse(responseCode = "403", description = "Permission MANAGE_USERS manquante"),
        @ApiResponse(responseCode = "404", description = "Classe fonctionnelle introuvable")
    })
    @DeleteMapping("/{classeId}")
    public ResponseEntity<Void> deleteClasseFonctionnelle(@Parameter(description = "Identifiant de la classe fonctionnelle", required = true) @PathVariable String classeId) {
        classeFonctionnelleService.deleteClasseFonctionnelle(classeId);
        return ResponseEntity.noContent().build();
    }
}
