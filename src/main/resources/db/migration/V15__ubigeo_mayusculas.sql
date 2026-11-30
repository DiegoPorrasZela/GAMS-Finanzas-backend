-- Corrige las mayúsculas de algunos nombres del ubigeo cargados en V14.
-- V14 ponía en minúscula todos los artículos ("Villa el Salvador"). Lo correcto: el artículo va en minúscula
-- solo justo después de "de" ("Puerto de la Cruz"); si no, es parte del nombre propio ("Villa El Salvador").
-- (V14 no se modifica: ya está aplicada y Flyway detectaría el cambio.)

UPDATE distrito SET nombre = 'Villa El Salvador' WHERE codigo_ubigeo = '150142'; -- antes: Villa el Salvador
UPDATE distrito SET nombre = 'La Yarada Los Palos' WHERE codigo_ubigeo = '230111'; -- antes: La Yarada los Palos
