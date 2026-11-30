-- Nombre de usuario: con él se inicia sesión (el correo se sigue guardando para recuperar la contraseña).
-- Formato: minúsculas, números, punto o guion bajo; de 3 a 50 caracteres. Se guarda siempre en minúsculas,
-- así "Diego" y "diego" son el mismo usuario.
--
-- Se agrega permitiendo NULL a propósito: la base es la misma en local y en producción, y hasta que se
-- despliegue este cambio, producción puede seguir creando cuentas sin nombre de usuario. La aplicación
-- completa esos casos al vuelo, y una migración final lo volverá obligatorio.
ALTER TABLE usuario
    ADD COLUMN nombre_usuario VARCHAR(50),
    ADD CONSTRAINT uq_usuario_nombre_usuario UNIQUE (nombre_usuario),
    ADD CONSTRAINT ck_usuario_nombre_usuario CHECK (nombre_usuario ~ '^[a-z0-9._]{3,50}$');

-- Las cuentas que ya existen reciben uno a partir de su correo (ana.torres@gams.pe -> ana.torres).
-- Las tildes y la ñ se cambian por su letra simple; si el resultado ya está en uso, se le agrega un número.
DO $$
DECLARE
    cuenta     RECORD;
    raiz       TEXT;
    candidato  TEXT;
    numero     INTEGER;
BEGIN
    FOR cuenta IN SELECT id, email FROM usuario WHERE nombre_usuario IS NULL ORDER BY id LOOP
        raiz := TRANSLATE(LOWER(SPLIT_PART(cuenta.email, '@', 1)), 'áéíóúüñ', 'aeiouun');
        raiz := LEFT(REGEXP_REPLACE(raiz, '[^a-z0-9._]', '', 'g'), 45);
        IF LENGTH(raiz) < 3 THEN
            raiz := 'usuario';
        END IF;

        candidato := raiz;
        numero := 1;
        WHILE EXISTS (SELECT 1 FROM usuario WHERE nombre_usuario = candidato) LOOP
            numero := numero + 1;
            candidato := raiz || numero;
        END LOOP;

        UPDATE usuario SET nombre_usuario = candidato WHERE id = cuenta.id;
    END LOOP;
END $$;
