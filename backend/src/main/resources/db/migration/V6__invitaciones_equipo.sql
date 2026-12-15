ALTER TABLE invitaciones_google ADD COLUMN nombre varchar(100);
ALTER TABLE invitaciones_google ADD COLUMN apellido varchar(100);
ALTER TABLE invitaciones_google ADD COLUMN telefono varchar(24);
ALTER TABLE invitaciones_google ADD COLUMN envio varchar(24) NOT NULL DEFAULT 'PENDIENTE';
ALTER TABLE invitaciones_google ADD COLUMN intento timestamp with time zone;
ALTER TABLE invitaciones_google ADD CONSTRAINT invitacion_empresa_id UNIQUE (empresa_id,id);

CREATE TABLE obras_invitadas (
    empresa_id bigint NOT NULL,
    invitacion_id bigint NOT NULL,
    obra_id bigint NOT NULL,
    PRIMARY KEY(invitacion_id,obra_id),
    FOREIGN KEY(empresa_id,invitacion_id) REFERENCES invitaciones_google(empresa_id,id) ON DELETE CASCADE,
    FOREIGN KEY(empresa_id,obra_id) REFERENCES obras(empresa_id,id)
);

CREATE TABLE contactos_equipo (
    empresa_id bigint NOT NULL,
    uid varchar(128) NOT NULL,
    nombre varchar(100),
    apellido varchar(100),
    telefono varchar(24),
    PRIMARY KEY(empresa_id,uid),
    FOREIGN KEY(empresa_id,uid) REFERENCES miembros_empresa(empresa_id,uid) ON DELETE CASCADE
);
