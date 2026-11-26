-- Catalogue de départ des matières (biens et services courants d'une administration).
-- Données d'exemple, à compléter ou corriger par l'admin (CRUD /api/v1/admin/matieres).
-- Référence = famille + numéro : FB fournitures de bureau, INF informatique, MOB mobilier, ENT entretien,
-- CAR carburant et véhicules, SRV services.
-- Idempotent : une référence déjà présente est ignorée.

INSERT INTO matieres (id, created_by, created_date, reference, libelle)
SELECT gen_random_uuid()::text, 'SYSTEM', CURRENT_DATE, m.reference, m.libelle
FROM (VALUES
    ('FB-001', 'Papier A4 80 g, rame de 500 feuilles'),
    ('FB-002', 'Papier A3 80 g, rame de 500 feuilles'),
    ('FB-003', 'Stylo à bille bleu'),
    ('FB-004', 'Stylo à bille rouge'),
    ('FB-005', 'Crayon à papier HB'),
    ('FB-006', 'Chemise cartonnée'),
    ('FB-007', 'Classeur à levier dos 8 cm'),
    ('FB-008', 'Agrafeuse de bureau'),
    ('FB-009', 'Agrafes 24/6, boîte de 1000'),
    ('FB-010', 'Registre courrier arrivée / départ'),
    ('FB-011', 'Enveloppe kraft A4'),
    ('FB-012', 'Bloc-notes A5'),
    ('INF-001', 'Ordinateur de bureau (unité centrale et écran)'),
    ('INF-002', 'Ordinateur portable'),
    ('INF-003', 'Imprimante laser monochrome'),
    ('INF-004', 'Cartouche de toner pour imprimante laser'),
    ('INF-005', 'Onduleur 1000 VA'),
    ('INF-006', 'Clé USB 32 Go'),
    ('INF-007', 'Disque dur externe 1 To'),
    ('INF-008', 'Photocopieur multifonction'),
    ('MOB-001', 'Bureau de travail'),
    ('MOB-002', 'Fauteuil de bureau'),
    ('MOB-003', 'Chaise visiteur'),
    ('MOB-004', 'Armoire de rangement métallique'),
    ('MOB-005', 'Climatiseur split 1,5 CV'),
    ('ENT-001', 'Savon liquide, bidon de 5 L'),
    ('ENT-002', 'Eau de javel, bidon de 5 L'),
    ('ENT-003', 'Papier hygiénique, paquet de 12 rouleaux'),
    ('ENT-004', 'Balai et serpillière'),
    ('CAR-001', 'Carburant super (litre)'),
    ('CAR-002', 'Gasoil (litre)'),
    ('CAR-003', 'Pneumatique pour véhicule léger'),
    ('CAR-004', 'Vidange et entretien de véhicule'),
    ('SRV-001', 'Maintenance du parc informatique'),
    ('SRV-002', 'Nettoyage des locaux'),
    ('SRV-003', 'Gardiennage des locaux'),
    ('SRV-004', 'Restauration (pause-café, séminaire)'),
    ('SRV-005', 'Location de salle de réunion'),
    ('SRV-006', 'Impression et reprographie de documents')
) AS m (reference, libelle)
ON CONFLICT ON CONSTRAINT uk_matiere_reference DO NOTHING;
