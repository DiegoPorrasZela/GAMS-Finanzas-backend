-- Cierre de la transición (2 de 2). El nombre de la persona vive solo en datos_personales (nombres y apellidos).
-- Guardarlo también en usuario sería una copia que podría contradecirse (3FN).
-- Es seguro: V17 ya completó los datos personales de todas las cuentas, y desde el cambio anterior ninguna versión
-- de la app lee ni escribe esta columna.
ALTER TABLE usuario DROP COLUMN nombre;
