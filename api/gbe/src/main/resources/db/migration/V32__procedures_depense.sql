-- Procédures (types) de dépense : les 12 procédures officielles, gérables par l'admin.
-- type_acte relie une procédure à la forme d'acte qu'elle produit (001 → BCA, 002 → LC, 004 → marché) : seules ces
-- procédures peuvent être choisies sur une expression de besoin pour l'instant ; les autres circuits viendront plus tard.
-- Le CHECK sur type_acte liste TypeActe : un changement de l'enum demande une migration qui le reconstruit.

CREATE TABLE IF NOT EXISTS procedures_depense (
    id                 character varying(255) NOT NULL,
    created_by         character varying(255) NOT NULL,
    created_date       date                   NOT NULL,
    last_modified_date timestamp(6) without time zone,
    last_midified_by   character varying(255),
    code               character varying(3)   NOT NULL,
    libelle_fr         text                   NOT NULL,
    libelle_en         text,
    type_acte          character varying(30),
    actif              boolean                NOT NULL DEFAULT true,
    CONSTRAINT procedures_depense_pkey PRIMARY KEY (id),
    CONSTRAINT uk_procedure_depense_code UNIQUE (code),
    CONSTRAINT procedures_depense_type_acte_check
        CHECK (type_acte IN ('BON_DE_COMMANDE', 'LETTRE_COMMANDE', 'MARCHE_PUBLIC', 'CONVENTION_BAIL'))
);

INSERT INTO procedures_depense (id, created_by, created_date, code, libelle_fr, type_acte)
SELECT gen_random_uuid()::text, 'SYSTEM', CURRENT_DATE, p.code, p.libelle_fr, p.type_acte
FROM (VALUES
    ('001', 'BON COMMANDE/ENGAGEMENT', 'BON_DE_COMMANDE'),
    ('002', 'LETTRE COMMANDE', 'LETTRE_COMMANDE'),
    ('003', 'AUTORISATION DEPENSE', NULL),
    ('004', 'MARCHE', 'MARCHE_PUBLIC'),
    ('005', 'DPS STRUCTURE', NULL),
    ('006', 'DPS CONTRIBUABLE', NULL),
    ('007', 'MISSION INTERIEUR', NULL),
    ('008', 'MISSION EXTERIEUR', NULL),
    ('009', 'PRIMES', NULL),
    ('010', 'FRAIS DE RELEVE', NULL),
    ('011', 'MISE A DISPOSITION', NULL),
    ('012', 'REGIE D''AVANCE', NULL)
) AS p (code, libelle_fr, type_acte)
ON CONFLICT ON CONSTRAINT uk_procedure_depense_code DO NOTHING;

-- Procédure choisie sur le besoin : facultative (besoins existants, et sans procédure la forme suit les seuils).
ALTER TABLE expressions_besoin ADD COLUMN IF NOT EXISTS procedure_id character varying(255);
ALTER TABLE expressions_besoin
    ADD CONSTRAINT fk_expression_besoin_procedure FOREIGN KEY (procedure_id) REFERENCES procedures_depense (id);
CREATE INDEX IF NOT EXISTS idx_expression_besoin_procedure ON expressions_besoin (procedure_id);
