-- El módulo genérico /api/menus (tabla menus) era un resto de una versión anterior: los menús reales son los de
-- cada turno de mesa (menus_mesa, platos_mesa). Los permisos menus.* se mantienen: protegen los platos de mesa.
DROP TABLE IF EXISTS menus;
