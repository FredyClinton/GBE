package gov.cmr.minfi.db.gbe.app.referentiel.matiere;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MatiereRepository extends JpaRepository<Matiere, String> {

    List<Matiere> findAllByOrderByReferenceAsc();

    boolean existsByReference(String reference);

    boolean existsByReferenceAndIdNot(String reference, String id);

    /** Vrai si une ligne de besoin la référence (y compris d'un besoin supprimé logiquement). */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM lignes_besoin WHERE matiere_id = :id)", nativeQuery = true)
    boolean estUtilisee(@Param("id") String matiereId);
}
