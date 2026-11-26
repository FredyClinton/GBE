package gov.cmr.minfi.db.gbe.app.identite.fournisseur;

import gov.cmr.minfi.db.gbe.app.identite.fournisseur.dto.CoordonneeBancaireResponse;
import gov.cmr.minfi.db.gbe.app.identite.fournisseur.dto.FournisseurResponse;
import gov.cmr.minfi.db.gbe.app.identite.fournisseur.dto.RibRequest;
import gov.cmr.minfi.db.gbe.app.common.config.OpenApiTags;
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

import java.util.List;

/** Espace du fournisseur connecté. */
@RestController
@RequestMapping("/api/v1/fournisseurs")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_FOURNISSEUR')")
@Tag(name = OpenApiTags.ESPACE_FOURNISSEUR)
public class FournisseurController {

    private final FournisseurService fournisseurService;

    @Operation(
        summary = "Consulter son profil fournisseur",
        description = "Retourne la fiche du fournisseur rattaché au compte connecté, avec ses RIB à choisir lors d'une soumission."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Profil du fournisseur"),
        @ApiResponse(responseCode = "403", description = "Le compte connecté n'a pas le rôle ROLE_FOURNISSEUR"),
        @ApiResponse(responseCode = "404", description = "Aucun fournisseur rattaché au compte")
    })
    @GetMapping("/moi")
    public ResponseEntity<FournisseurResponse> getMonProfil() {
        return ResponseEntity.ok(fournisseurService.getMonProfil());
    }

    @Operation(
        summary = "Lister ses RIB",
        description = "Retourne les RIB du fournisseur connecté, à choisir lors d'une soumission."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "RIB du fournisseur connecté"),
        @ApiResponse(responseCode = "403", description = "Le compte connecté n'a pas le rôle ROLE_FOURNISSEUR"),
        @ApiResponse(responseCode = "404", description = "Aucun fournisseur rattaché au compte")
    })
    @GetMapping("/moi/ribs")
    public ResponseEntity<List<CoordonneeBancaireResponse>> listerMesRibs() {
        return ResponseEntity.ok(fournisseurService.listerMesRibs());
    }

    @Operation(
        summary = "Consulter un de ses RIB",
        description = "Retourne un RIB du fournisseur connecté. " +
            "Le RIB d'un autre fournisseur est introuvable (404)."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "RIB"),
        @ApiResponse(responseCode = "403", description = "Le compte connecté n'a pas le rôle ROLE_FOURNISSEUR"),
        @ApiResponse(responseCode = "404", description = "RIB introuvable pour ce fournisseur, ou aucun fournisseur rattaché au compte")
    })
    @GetMapping("/moi/ribs/{ribId}")
    public ResponseEntity<CoordonneeBancaireResponse> getMonRib(@Parameter(description = "Identifiant du RIB (coordonnée bancaire)", required = true) @PathVariable String ribId) {
        return ResponseEntity.ok(fournisseurService.getMonRib(ribId));
    }

    @Operation(
        summary = "Ajouter un RIB",
        description = "Ajoute un RIB au fournisseur connecté : 23 caractères (banque 5 chiffres, guichet 5 chiffres, compte 11 caractères, clé 2 chiffres), espaces et tirets retirés."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "RIB ajouté"),
        @ApiResponse(responseCode = "400", description = "RIB invalide ou déjà enregistré"),
        @ApiResponse(responseCode = "403", description = "Le compte connecté n'a pas le rôle ROLE_FOURNISSEUR"),
        @ApiResponse(responseCode = "404", description = "Aucun fournisseur rattaché au compte")
    })
    @PostMapping("/moi/ribs")
    public ResponseEntity<CoordonneeBancaireResponse> ajouterMonRib(@Valid @RequestBody RibRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fournisseurService.ajouterMonRib(request));
    }

    @Operation(
        summary = "Modifier un de ses RIB",
        description = "Corrige la valeur d'un RIB du fournisseur connecté. " +
            "Refusé si le RIB est utilisé par une soumission : il entre dans son empreinte et sert au paiement."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "RIB modifié"),
        @ApiResponse(responseCode = "400", description = "RIB invalide, déjà enregistré, ou utilisé par une soumission (RIB_UTILISE)"),
        @ApiResponse(responseCode = "403", description = "Le compte connecté n'a pas le rôle ROLE_FOURNISSEUR"),
        @ApiResponse(responseCode = "404", description = "RIB introuvable pour ce fournisseur, ou aucun fournisseur rattaché au compte")
    })
    @PutMapping("/moi/ribs/{ribId}")
    public ResponseEntity<CoordonneeBancaireResponse> modifierMonRib(@Parameter(description = "Identifiant du RIB (coordonnée bancaire)", required = true) @PathVariable String ribId, @Valid @RequestBody RibRequest request) {
        return ResponseEntity.ok(fournisseurService.modifierMonRib(ribId, request));
    }

    @Operation(
        summary = "Retirer un de ses RIB",
        description = "Retire un RIB du fournisseur connecté, sauf s'il est utilisé par une soumission."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "RIB retiré"),
        @ApiResponse(responseCode = "400", description = "RIB utilisé par une soumission (RIB_UTILISE)"),
        @ApiResponse(responseCode = "403", description = "Le compte connecté n'a pas le rôle ROLE_FOURNISSEUR"),
        @ApiResponse(responseCode = "404", description = "RIB introuvable pour ce fournisseur, ou aucun fournisseur rattaché au compte")
    })
    @DeleteMapping("/moi/ribs/{ribId}")
    public ResponseEntity<Void> retirerMonRib(@Parameter(description = "Identifiant du RIB (coordonnée bancaire)", required = true) @PathVariable String ribId) {
        fournisseurService.retirerMonRib(ribId);
        return ResponseEntity.noContent().build();
    }
}
