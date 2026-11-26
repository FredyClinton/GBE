-- Échantillon de classes fonctionnelles pour l'exercice 2026, d'après la nomenclature COFOG
-- (division 2 chiffres + groupe 1 + classe 1, ex. 0112 = 01.1.2 « Affaires financières et fiscales »).
-- Données de démarrage, à compléter ou remplacer par la nomenclature officielle (CRUD /api/v1/admin/classes-fonctionnelles).
-- Idempotent : une classe déjà présente dans l'exercice est ignorée.

INSERT INTO classe_fonctionnelle (id, created_by, created_date, code, libelle_fr, libelle_en, code_exercice, exercice_id)
SELECT gen_random_uuid()::text, 'SYSTEM', CURRENT_DATE, c.code, c.libelle_fr, c.libelle_en,
       e.code_exercice::text, e.id
FROM exercice e
CROSS JOIN (VALUES
    ('0111', 'Organes exécutifs et législatifs', 'Executive and legislative organs'),
    ('0112', 'Affaires financières et fiscales', 'Financial and fiscal affairs'),
    ('0113', 'Affaires étrangères', 'External affairs'),
    ('0131', 'Services généraux de personnel', 'General personnel services'),
    ('0133', 'Autres services généraux', 'Other general services'),
    ('0210', 'Défense militaire', 'Military defence'),
    ('0310', 'Services de police', 'Police services'),
    ('0330', 'Tribunaux', 'Law courts'),
    ('0340', 'Administration pénitentiaire', 'Prisons'),
    ('0411', 'Tutelle de l''économie générale, des échanges et de l''emploi', 'General economic and commercial affairs'),
    ('0421', 'Agriculture', 'Agriculture'),
    ('0451', 'Transports routiers', 'Road transport'),
    ('0731', 'Services hospitaliers généraux', 'General hospital services'),
    ('0740', 'Services de santé publique', 'Public health services'),
    ('0912', 'Enseignement primaire', 'Primary education'),
    ('0921', 'Enseignement secondaire du premier cycle', 'Lower-secondary education'),
    ('1040', 'Famille et enfants', 'Family and children')
) AS c (code, libelle_fr, libelle_en)
WHERE e.annee = 2026
ON CONFLICT ON CONSTRAINT uk_classe_fonctionnelle_code_exercice DO NOTHING;
