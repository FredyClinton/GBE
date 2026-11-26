package gov.cmr.minfi.db.gbe.app.referentiel.procedure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProcedureDepenseRepository extends JpaRepository<ProcedureDepense, String> {

    List<ProcedureDepense> findAllByOrderByCodeAsc();

    List<ProcedureDepense> findByActifTrueOrderByCodeAsc();

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, String id);

    /** En SQL natif pour compter aussi les besoins supprimés logiquement (@SQLRestriction), qui gardent leur clé. */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM expressions_besoin WHERE procedure_id = :id)", nativeQuery = true)
    boolean estUtilisee(@Param("id") String procedureId);
}
