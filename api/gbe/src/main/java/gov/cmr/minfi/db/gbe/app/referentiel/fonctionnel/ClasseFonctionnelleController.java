package gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel;

import gov.cmr.minfi.db.gbe.app.common.config.OpenApiTags;
import gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel.dto.ClasseFonctionnelleResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Consultation de la classification fonctionnelle (tout utilisateur authentifié). */
@RestController
@RequestMapping("/api/v1/referentiel")
@RequiredArgsConstructor
@Tag(name = OpenApiTags.REF_CLASSES_FONCTIONNELLES)
public class ClasseFonctionnelleController {

    private final ClasseFonctionnelleService classeFonctionnelleService;

    @Operation(
        summary = "Lister les classes fonctionnelles",
        description = "Retourne toutes les classes de la classification fonctionnelle, triées par code, tous exercices confondus."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Liste des classes fonctionnelles")
    })
    @GetMapping("/classes-fonctionnelles")
    public ResponseEntity<List<ClasseFonctionnelleResponse>> getAllClassesFonctionnelles() {
        return ResponseEntity.ok(classeFonctionnelleService.getAllClassesFonctionnelles());
    }

    @Operation(
        summary = "Lister les classes fonctionnelles d'un exercice",
        description = "Retourne les classes fonctionnelles d'un exercice, triées par code."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Classes fonctionnelles de l'exercice (liste vide si aucune)")
    })
    @GetMapping("/exercice/{exerciceId}/classes-fonctionnelles")
    public ResponseEntity<List<ClasseFonctionnelleResponse>> getClassesFonctionnellesByExercice(@Parameter(description = "Identifiant de l'exercice", required = true) @PathVariable String exerciceId) {
        return ResponseEntity.ok(classeFonctionnelleService.getClassesFonctionnellesByExercice(exerciceId));
    }

    @Operation(
        summary = "Consulter une classe fonctionnelle",
        description = "Retourne une classe de la classification fonctionnelle."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Classe fonctionnelle trouvée"),
        @ApiResponse(responseCode = "404", description = "Classe fonctionnelle introuvable")
    })
    @GetMapping("/classes-fonctionnelles/{classeId}")
    public ResponseEntity<ClasseFonctionnelleResponse> getClasseFonctionnelle(@Parameter(description = "Identifiant de la classe fonctionnelle", required = true) @PathVariable String classeId) {
        return ResponseEntity.ok(classeFonctionnelleService.getClasseFonctionnelle(classeId));
    }
}
