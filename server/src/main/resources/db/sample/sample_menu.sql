-- Carta, precios, envío, horarios, teléfono y aviso de ejemplo. No son datos del club.
UPDATE shop SET is_open = true, delivery_fee_cents = 120000, phone = '+54 9 11 0000-0000',
    notice = 'Esta es una carta de ejemplo.' WHERE id = 1;

INSERT INTO shop_shift (weekday, opens_at, closes_at)
SELECT weekday, '11:00'::time, '15:00'::time FROM generate_series(1, 7) AS weekday
UNION ALL
-- Viernes y sábado, hasta después de medianoche.
SELECT weekday, '19:00', CASE WHEN weekday IN (5, 6) THEN '01:00'::time ELSE '00:00' END
FROM generate_series(1, 7) AS weekday;

INSERT INTO category (id, name, position) VALUES
    ('platos', 'Platos', 0),
    ('pizzas', 'Pizzas', 1),
    ('para-picar', 'Para picar', 2),
    ('bebidas', 'Bebidas', 3);

INSERT INTO product (id, category_id, name, description, price_cents, position) VALUES
    ('mila', 'platos', 'Milanesa napolitana', 'De carne, con jamón, muzza y guarnición.', 980000, 0),
    ('ravioli', 'platos', 'Ravioles caseros', 'De ricota y verdura con salsa fileto.', 830000, 1),
    ('pollo', 'platos', 'Pollo al limón', 'Cuarto de pollo al horno con guarnición.', 790000, 2),
    ('bife', 'platos', 'Bife a caballo', 'Con dos huevos fritos y guarnición.', 1050000, 3),
    ('pizza', 'pizzas', 'Muzzarella', 'Salsa de tomate, muzza, aceitunas y orégano.', 750000, 4),
    ('nape', 'pizzas', 'Napolitana', 'Rodajas de tomate, muzza, ajo y perejil.', 840000, 5),
    ('emp', 'para-picar', 'Empanada de carne', 'Al horno, con huevo y verdeo. Por unidad.', 160000, 6),
    ('fritas', 'para-picar', 'Papas fritas', 'Porción para compartir.', 430000, 7),
    ('cola', 'bebidas', 'Gaseosa cola', 'Botella de 1,5 litros.', 350000, 8),
    ('agua', 'bebidas', 'Agua sin gas', 'Botella de 500 ml.', 160000, 9);

INSERT INTO option_group (product_id, id, name, position, sets_price) VALUES
    ('mila', 'guarnicion', 'Guarnición', 0, false),
    ('mila', 'tamano', 'Tamaño', 1, true),
    ('pollo', 'guarnicion', 'Guarnición', 0, false),
    ('bife', 'guarnicion', 'Guarnición', 0, false),
    ('ravioli', 'tamano', 'Tamaño', 0, true),
    ('pizza', 'tamano', 'Tamaño', 0, true),
    ('nape', 'tamano', 'Tamaño', 0, true);

INSERT INTO option (product_id, group_id, id, name, extra_cents, position) VALUES
    ('mila', 'guarnicion', 'papas-fritas', 'Papas fritas', 0, 0),
    ('mila', 'guarnicion', 'ensalada', 'Ensalada mixta', 0, 1),
    ('mila', 'guarnicion', 'pure', 'Puré de papas', 50000, 2),
    ('mila', 'tamano', 'individual', 'Individual', 0, 0),
    ('mila', 'tamano', 'compartir', 'Para compartir', 550000, 1),
    ('pollo', 'guarnicion', 'papas-fritas', 'Papas fritas', 0, 0),
    ('pollo', 'guarnicion', 'ensalada', 'Ensalada mixta', 0, 1),
    ('pollo', 'guarnicion', 'pure', 'Puré de papas', 50000, 2),
    ('bife', 'guarnicion', 'papas-fritas', 'Papas fritas', 0, 0),
    ('bife', 'guarnicion', 'ensalada', 'Ensalada mixta', 0, 1),
    ('bife', 'guarnicion', 'pure', 'Puré de papas', 50000, 2),
    ('ravioli', 'tamano', 'individual', 'Individual', 0, 0),
    ('ravioli', 'tamano', 'compartir', 'Para compartir', 550000, 1),
    ('pizza', 'tamano', 'chica', 'Chica · 4 porciones', 0, 0),
    ('pizza', 'tamano', 'grande', 'Grande · 8 porciones', 320000, 1),
    ('nape', 'tamano', 'chica', 'Chica · 4 porciones', 0, 0),
    ('nape', 'tamano', 'grande', 'Grande · 8 porciones', 320000, 1);
