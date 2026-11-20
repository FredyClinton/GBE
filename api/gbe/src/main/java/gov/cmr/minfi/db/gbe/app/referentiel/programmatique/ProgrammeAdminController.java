package gov.cmr.minfi.db.gbe.app.referentiel.programmatique;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import gov.cmr.minfi.db.gbe.app.common.config.OpenApiTags;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.dto.ProgrammeRequest;
import gov.cmr.minfi.db.gbe.app.referentiel.programmatique.dto.ProgrammeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Gestion (CRUD) des programmes. Les listes sont exposées en lecture par {@link ProgrammeController}.
 */
@RestController
@RequestMapping("/api/v1/admin/programmes")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('MANAGE_USERS')")
@Tag(name = OpenApiTags.REF_PROGRAMMES_ACTIONS)
public class ProgrammeAdminController {

	private final ProgrammeService programmeService;

	@Operation(
		summary = "Créer un programme",
		description = "Crée un programme dans une section. "
			+ "L'exercice et le code de section sont recopiés depuis la section ; le code (3 chiffres) est unique par exercice."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "201", description = "Programme créé"),
		@ApiResponse(responseCode = "400", description = "Données invalides, code déjà pris dans l'exercice (PROGRAMME_ALREADY_EXISTS) ou section sans exercice"),
		@ApiResponse(responseCode = "403", description = "Permission MANAGE_USERS manquante"),
		@ApiResponse(responseCode = "404", description = "Section introuvable")
	})
	@PostMapping
	public ResponseEntity<ProgrammeResponse> createProgramme(@Valid @RequestBody ProgrammeRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(programmeService.createProgramme(request));
	}

	@Operation(
		summary = "Consulter un programme",
		description = "Retourne un programme (administration)."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Programme trouvé"),
		@ApiResponse(responseCode = "403", description = "Permission MANAGE_USERS manquante"),
		@ApiResponse(responseCode = "404", description = "Programme introuvable")
	})
	@GetMapping("/{programmeId}")
	public ResponseEntity<ProgrammeResponse> getProgramme(
			@Parameter(description = "Identifiant du programme", required = true) @PathVariable String programmeId) {
		return ResponseEntity.ok(programmeService.getProgramme(programmeId));
	}

	@Operation(
		summary = "Modifier un programme",
		description = "Met à jour un programme. "
			+ "Un programme utilisé (actions, crédits, besoins, mandats) ne peut changer que de libellés."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Programme modifié"),
		@ApiResponse(responseCode = "400", description = "Données invalides, code déjà pris (PROGRAMME_ALREADY_EXISTS) ou changement de code / section d'un programme utilisé (PROGRAMME_UTILISE)"),
		@ApiResponse(responseCode = "403", description = "Permission MANAGE_USERS manquante"),
		@ApiResponse(responseCode = "404", description = "Programme ou section introuvable")
	})
	@PutMapping("/{programmeId}")
	public ResponseEntity<ProgrammeResponse> updateProgramme(
			@Parameter(description = "Identifiant du programme", required = true) @PathVariable String programmeId,
			@Valid @RequestBody ProgrammeRequest request) {
		return ResponseEntity.ok(programmeService.updateProgramme(programmeId, request));
	}

	@Operation(
		summary = "Supprimer un programme",
		description = "Supprime un programme qui n'est pas utilisé. "
			+ "Refusé s'il a des actions, activités, tâches, crédits, besoins ou mandats."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "204", description = "Programme supprimé"),
		@ApiResponse(responseCode = "400", description = "Le programme est utilisé (PROGRAMME_UTILISE)"),
		@ApiResponse(responseCode = "403", description = "Permission MANAGE_USERS manquante"),
		@ApiResponse(responseCode = "404", description = "Programme introuvable")
	})
	@DeleteMapping("/{programmeId}")
	public ResponseEntity<Void> deleteProgramme(
			@Parameter(description = "Identifiant du programme", required = true) @PathVariable String programmeId) {
		programmeService.deleteProgramme(programmeId);
		return ResponseEntity.noContent().build();
	}
}
