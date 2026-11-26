package gov.cmr.minfi.db.gbe.app.identite.fournisseur;

import gov.cmr.minfi.db.gbe.app.identite.fournisseur.dto.CoordonneeBancaireResponse;
import gov.cmr.minfi.db.gbe.app.identite.fournisseur.dto.CreateFournisseurRequest;
import gov.cmr.minfi.db.gbe.app.identite.fournisseur.dto.FournisseurResponse;
import gov.cmr.minfi.db.gbe.app.identite.fournisseur.dto.RibRequest;
import gov.cmr.minfi.db.gbe.app.identite.fournisseur.dto.UpdateFournisseurRequest;

import java.util.List;

public interface FournisseurService {

    FournisseurResponse createFournisseur(CreateFournisseurRequest request);

    List<FournisseurResponse> getAllFournisseurs();

    FournisseurResponse getFournisseur(String fournisseurId);

    FournisseurResponse updateFournisseur(String fournisseurId, UpdateFournisseurRequest request);

    FournisseurResponse ajouterRib(String fournisseurId, RibRequest request);

    FournisseurResponse retirerRib(String fournisseurId, String coordonneeBancaireId);

    List<CoordonneeBancaireResponse> listerRibs(String fournisseurId);

    CoordonneeBancaireResponse getRib(String fournisseurId, String coordonneeBancaireId);

    /** Refusé si le RIB est utilisé par une soumission (il entre dans son empreinte). */
    CoordonneeBancaireResponse modifierRib(String fournisseurId, String coordonneeBancaireId, RibRequest request);

    /** Fiche du fournisseur connecté. */
    FournisseurResponse getMonProfil();

    // ── RIB du fournisseur connecté (il ne voit et ne touche que les siens) ──

    List<CoordonneeBancaireResponse> listerMesRibs();

    CoordonneeBancaireResponse getMonRib(String coordonneeBancaireId);

    CoordonneeBancaireResponse ajouterMonRib(RibRequest request);

    CoordonneeBancaireResponse modifierMonRib(String coordonneeBancaireId, RibRequest request);

    void retirerMonRib(String coordonneeBancaireId);
}
