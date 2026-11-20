package gov.cmr.minfi.db.gbe.app.referentiel.programmatique;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProgrammeRepository extends JpaRepository<Programme, String> {
	List<Programme> findBySectionId(String sectionId);

	default List<Programme> findBySectionIdAndActifTrue(String sectionId) {
		return findBySectionId(sectionId);
	}

	/** Programmes d'un exercice */
	List<Programme> findByExerciceId(String exerciceId);

	/** Programmes d'une section pour un exercice donné */
	List<Programme> findBySectionIdAndExerciceId(String sectionId, String exerciceId);

	Optional<Programme> findByCode(String code);

	boolean existsByCodeAndExerciceId(String code, String exerciceId);

	boolean existsByCodeAndExerciceIdAndIdNot(String code, String exerciceId, String id);

	/**
	 * Vrai si une ligne référence le programme (clé étrangère ou copie de son code / de sa section).
	 * En SQL natif pour compter aussi les besoins supprimés logiquement (@SQLRestriction), qui gardent leur clé.
	 */
	@Query(value = """
			SELECT EXISTS (SELECT 1 FROM actions WHERE programme_id = :id)
			    OR EXISTS (SELECT 1 FROM activites WHERE programme_id = :id)
			    OR EXISTS (SELECT 1 FROM taches WHERE programme_id = :id)
			    OR EXISTS (SELECT 1 FROM credit_budgetaire WHERE programme_id = :id)
			    OR EXISTS (SELECT 1 FROM expressions_besoin WHERE programme_id = :id)
			    OR EXISTS (SELECT 1 FROM mandat WHERE programme_id = :id)
			""", nativeQuery = true)
	boolean estUtilise(@Param("id") String programmeId);
}
