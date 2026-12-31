-- Las opciones de este grupo se cobran con su precio final (pizza entera o media), que edita la cantina. En la base
-- sigue siendo el precio del producto más el extra de la opción.
ALTER TABLE option_group ADD COLUMN sets_price boolean NOT NULL DEFAULT false;

CREATE UNIQUE INDEX option_group_sets_price ON option_group (product_id) WHERE sets_price;
