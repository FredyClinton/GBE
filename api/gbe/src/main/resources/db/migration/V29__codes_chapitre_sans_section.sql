-- Le code d'un chapitre perd le code de sa section en préfixe : '2033000035' (section 20 + chapitre) devient
-- '33000035', comme sur le bon de commande et dans le code d'imputation :
-- codeExercice(2) + codeSection(2) + codeProgramme(3) + codeAction(1) + codeChapitre(8) + codeNature.
-- Le code seul n'est unique que dans sa section (le chapitre reste identifié par son id).
-- Cas traités :
--   - 10 caractères commençant par le code de la section : les 2 premiers caractères sont retirés ;
--   - 11 caractères commençant par '0' + code de la section (export Excel, ex. '0074711A101') : les 3 premiers.
-- Les 9 codes en notation scientifique (ex. '1,36E+07', chapitres « … de SOMALOMO ») sont laissés tels quels :
-- leur vrai code est perdu et doit être repris depuis la source du référentiel.
-- Le code d'imputation des crédits existants est aligné d'abord (même méthode que V28).
-- Idempotent : seules les lignes encore préfixées par la section sont touchées.

-- 1. Crédits : remplacer l'ancien code du chapitre par le nouveau dans le code d'imputation.
UPDATE credit_budgetaire c
SET code_imputation = replace(c.code_imputation, ch.code,
        CASE WHEN length(ch.code) = 11 THEN substring(ch.code FROM 4) ELSE substring(ch.code FROM 3) END)
FROM chapitres ch
WHERE c.chapitre_id = ch.id
  AND ch.code_section IS NOT NULL
  AND ((length(ch.code) = 10 AND left(ch.code, 2) = ch.code_section)
    OR (length(ch.code) = 11 AND left(ch.code, 3) = '0' || ch.code_section))
  AND position(ch.code IN c.code_imputation) > 0;

-- 2. Chapitres.
UPDATE chapitres
SET code = substring(code FROM 3)
WHERE code_section IS NOT NULL
  AND length(code) = 10
  AND left(code, 2) = code_section;

UPDATE chapitres
SET code = substring(code FROM 4)
WHERE code_section IS NOT NULL
  AND length(code) = 11
  AND left(code, 3) = '0' || code_section;
