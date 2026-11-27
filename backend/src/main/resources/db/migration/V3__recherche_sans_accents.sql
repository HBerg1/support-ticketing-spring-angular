-- Recherche par titre insensible aux accents : unaccent('Écran') = 'Ecran'.
-- Extension « de confiance » depuis PostgreSQL 13 : le propriétaire de la base peut la créer.
CREATE EXTENSION IF NOT EXISTS unaccent;
