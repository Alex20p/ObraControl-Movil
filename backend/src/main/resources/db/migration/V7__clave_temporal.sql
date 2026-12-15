ALTER TABLE invitaciones_google ADD COLUMN clave_hash varchar(64);
CREATE UNIQUE INDEX invitacion_temporal ON invitaciones_google(clave_hash);
