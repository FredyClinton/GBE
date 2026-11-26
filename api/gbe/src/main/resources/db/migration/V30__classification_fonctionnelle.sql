-- Classification fonctionnelle (le « 0112 » de l'imputation imprimée, Q28) : un code, des libellés et l'exercice,
-- comme les natures économiques, les activités et les tâches. Pas de hiérarchie division / groupe / classe.
-- La table classe_fonctionnelle (V1) était vide et reliée à rien : elle est reprise à ce format.
-- Le code est unique dans son exercice. Le rattachement (action ou ligne de crédit) viendra plus tard.

ALTER TABLE classe_fonctionnelle DROP CONSTRAINT IF EXISTS uk4l4x1uepwi87xviyx7p3tg3bk;
ALTER TABLE classe_fonctionnelle DROP COLUMN IF EXISTS code_classe;
ALTER TABLE classe_fonctionnelle RENAME COLUMN code_complet TO code;
ALTER TABLE classe_fonctionnelle ALTER COLUMN code TYPE character varying(10);
ALTER TABLE classe_fonctionnelle ALTER COLUMN libelle_fr TYPE text;
ALTER TABLE classe_fonctionnelle ALTER COLUMN libelle_en TYPE text;
ALTER TABLE classe_fonctionnelle ALTER COLUMN libelle_en DROP NOT NULL;
ALTER TABLE classe_fonctionnelle ADD COLUMN code_exercice character varying(255);
ALTER TABLE classe_fonctionnelle ADD COLUMN exercice_id character varying(255) NOT NULL;
ALTER TABLE classe_fonctionnelle
    ADD CONSTRAINT fk_classe_fonctionnelle_exercice FOREIGN KEY (exercice_id) REFERENCES exercice (id);
ALTER TABLE classe_fonctionnelle
    ADD CONSTRAINT uk_classe_fonctionnelle_code_exercice UNIQUE (code, exercice_id);
