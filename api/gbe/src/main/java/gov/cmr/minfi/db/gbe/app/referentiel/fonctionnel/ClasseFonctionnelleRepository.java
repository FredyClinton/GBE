package gov.cmr.minfi.db.gbe.app.referentiel.fonctionnel;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClasseFonctionnelleRepository extends JpaRepository<ClasseFonctionnelle, String> {

    List<ClasseFonctionnelle> findAllByOrderByCodeAsc();

    List<ClasseFonctionnelle> findByExerciceIdOrderByCodeAsc(String exerciceId);

    boolean existsByCodeAndExerciceId(String code, String exerciceId);

    boolean existsByCodeAndExerciceIdAndIdNot(String code, String exerciceId, String id);
}
