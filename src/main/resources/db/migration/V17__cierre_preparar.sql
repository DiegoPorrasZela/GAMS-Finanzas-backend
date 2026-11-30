-- Cierre de la transición (1 de 2). Prepara la base para quitar usuario.nombre sin romper nada:
-- el código anterior todavía puede estar corriendo mientras Render publica la versión nueva.

-- 1. Nombre de usuario para cualquier cuenta que no lo tenga (la creó la versión anterior de la app):
--    lo que va antes de la @ del correo, solo con caracteres permitidos, más el id para que sea único.
UPDATE usuario
SET nombre_usuario = COALESCE(NULLIF(left(regexp_replace(lower(split_part(email, '@', 1)), '[^a-z0-9._]', '', 'g'), 40), ''),
                              'usuario') || '_' || id
WHERE nombre_usuario IS NULL;

-- 2. Datos personales para cualquier cuenta que no los tenga: el nombre completo va en "nombres"
--    (la persona puede repartirlo entre nombres y apellidos en "Mi perfil")
INSERT INTO datos_personales (usuario_id, nombres, usuario_registro)
SELECT u.id, left(u.nombre, 80), 'sistema'
FROM usuario u
WHERE NOT EXISTS (SELECT 1 FROM datos_personales d WHERE d.usuario_id = u.id);

-- 3. Desde ahora toda cuenta tiene nombre de usuario: con él se inicia sesión
ALTER TABLE usuario ALTER COLUMN nombre_usuario SET NOT NULL;

-- 4. usuario.nombre deja de ser obligatorio: el código nuevo ya no lo escribe (el nombre vive en
--    datos_personales). La columna se elimina en V18, cuando ya no quede código que la use.
ALTER TABLE usuario ALTER COLUMN nombre DROP NOT NULL;
