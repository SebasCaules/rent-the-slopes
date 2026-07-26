# Explicación del refactor — para entender el modelo y los cambios

> Documento de acompañamiento (lenguaje llano) para entender **qué** estamos cambiando, **por qué hay varias
> clases de modelo**, y **qué se implementó hasta ahora**. El detalle técnico paso a paso vive en
> `00-index.md` + `01..07-*.md`.

---

## 1. Qué estamos cambiando y por qué

**Antes** (lo que había):
- Los puntos de retiro eran **por producto**: cada publicación tenía su propia lista de textos libres
  ("Centro", "Aeropuerto").
- El **horario de disponibilidad** vivía como una columna en la tabla `products` (un override por producto,
  con fallback al horario del perfil del usuario).

**Ahora** (a dónde vamos):
- Los puntos de retiro son un **catálogo por usuario**: los cargás una vez en tu perfil, cada uno con su
  propio horario.
- Al publicar/editar un producto, **elegís cuáles** de tus puntos de retiro ofrecés en esa publicación.
- El horario ya **no** está en `products`: es una propiedad de cada punto de retiro.

> Analogía: el catálogo es como tu lista de "direcciones guardadas". Después, en cada publicación, **tildás**
> cuáles de esas direcciones ofrecés.

---

## 2. El modelo de datos (por qué parecen "muchos modelos")

En realidad son **2 tablas** y **2 entidades de verdad** + **1 clase auxiliar** que no es un modelo, es un
detalle técnico de JPA.

```
users                      (ya existía — no es nueva)
  └─ tiene muchos →  user_delivery_spots   = el CATÁLOGO de puntos de retiro del usuario
                          id, user_id, description, availability_from, availability_to, active

products                   (ya existía)
  └─ ofrece algunos →  delivery_spots_per_product  = la TABLA PUENTE (qué ofrece cada producto)
                          product_id, delivery_spot_id, active
```

Clases Java:

| Clase Java | ¿Qué representa? | ¿Es una tabla? |
|---|---|---|
| **`PickupSpot`** | Un punto de retiro del catálogo de un usuario (con su horario) | Sí → `user_delivery_spots` |
| **`ProductPickupSpot`** | "El producto X ofrece el punto Y" (una fila de la relación) | Sí → `delivery_spots_per_product` |
| **`ProductPickupSpotId`** | **NO es un modelo.** Es solo la "llave" de dos partes de la tabla puente | No, clase auxiliar |

### ¿Por qué hace falta `ProductPickupSpot` (la entidad puente)?

Porque la relación producto↔punto es **muchos-a-muchos**:
- un producto ofrece **varios** puntos,
- un punto puede ser ofrecido por **varios** productos.

Un muchos-a-muchos **siempre** necesita una tabla intermedia ("puente"). Normalmente JPA la maneja sola con
un `@ManyToMany`… **pero** nosotros le agregamos la columna `active` (para el soft delete: tildar/destildar
sin borrar), y un `@ManyToMany` simple **no puede llevar columnas extra**. Por eso la puente tiene que ser su
**propia entidad** (`ProductPickupSpot`), con la columna `active` adentro.

### ¿Y por qué existe `ProductPickupSpotId`?

Porque la tabla puente **no tiene un `id` propio**: su clave primaria es la **pareja**
`(product_id, delivery_spot_id)`. Cuando la clave es de dos columnas, JPA necesita una clase que represente
esa pareja. Eso es `ProductPickupSpotId`: no tiene lógica, solo guarda los dos ids para que Hibernate sepa
identificar cada fila. Es 100% un requisito técnico, no un concepto del negocio.

> **Resumen mental:** conceptos del negocio = **2** (un punto de retiro, y la relación producto–punto). La
> tercera clase es solo la "etiqueta de dos partes" que pide JPA.

### Ejemplo concreto

El provider 1 carga en su catálogo:

```
PickupSpot id=1: "Centro",     10:00–18:00
PickupSpot id=2: "Aeropuerto", 09:00–20:00
```

Sus productos ofrecen:

```
ProductPickupSpot: producto 1 ↔ spot 1  (active=true)  → "el producto 1 ofrece el Centro"
ProductPickupSpot: producto 1 ↔ spot 2  (active=true)  → "el producto 1 ofrece el Aeropuerto"
ProductPickupSpot: producto 2 ↔ spot 1  (active=true)  → "el producto 2 ofrece solo el Centro"
```

Si el provider **destilda** el Aeropuerto del producto 1, esa fila pasa a `active=false` (no se borra). Si
después lo vuelve a tildar, esa **misma** fila vuelve a `active=true`.

---

## 3. Detalle de lo implementado hasta ahora

### Etapa 01 — Base de datos (✅ implementada)

**3 migraciones nuevas** (corren en PostgreSQL, en producción):

- **`V48`** — Borra la tabla vieja `product_delivery_spots` y crea **`user_delivery_spots`** (el catálogo).
  Además "siembra" un punto por cada usuario con perfil completo (address + horario), copiando esos datos.
- **`V49`** — Crea la tabla puente **`delivery_spots_per_product`** (clave compuesta + `active`) y conecta
  cada producto existente al punto sembrado de su dueño.
- **`V50`** — Borra las columnas `availability_from/to` de `products`.

**`schema.sql`** (esquema para los tests con HSQLDB): le saqué el availability de `products` y reemplacé la
tabla vieja por las dos nuevas.

**`populator.sql`** (datos de prueba): reemplacé los inserts viejos por el catálogo del provider 1 (4 puntos,
uno inactivo) + la puente (productos 1 y 2 con sus tildes, una inactiva).

### Etapa 02 — Modelos (✅ implementada)

- **`ProductDeliverySpot.java` → renombrado a `PickupSpot.java`**: ahora es "por usuario" (`@ManyToOne User`,
  mapea `user_delivery_spots`), con su horario (`availabilityFrom/To`), su flag `active`, y métodos de
  dominio (`deactivate()`, `updateDetails(...)`).
- **`ProductPickupSpot.java` (nuevo)**: la entidad puente, con dos `@ManyToOne` (a `Product` y a `PickupSpot`)
  y la columna `active`.
- **`ProductPickupSpotId.java` (nuevo)**: la clase de la clave compuesta (la "etiqueta de dos partes").
- **`Product.java` (editado)**: le saqué los campos de availability (ya no van ahí) y renombré la lista
  interna `deliverySpots` → `pickupSpots` (ahora son los puntos que ofrece la publicación).

**Verificación:** el módulo `models` compila limpio. El resto del proyecto todavía **no** compila (archivos en
`persistence`/`services`/`webapp` que usan los nombres viejos) — es esperado y se arregla en las próximas
etapas.

> **Nota sobre el build entre etapas:** el proyecto usa `hibernate.hbm2ddl.auto = validate`, que valida cada
> entidad contra el esquema al arrancar. Por eso el esquema (Etapa 01) y las entidades (Etapa 02) tienen que
> moverse juntos, y el build no vuelve a verde hasta que los DAOs (03) y servicios (04) se actualizan. Es
> normal que `mvn test` quede en rojo en el medio del refactor.

---

## 4. Qué falta (planificado, todavía no implementado)

- **Etapa 03** — los DAOs (`PickupSpotJpaDao` para el catálogo, `ProductPickupSpotJpaDao` para la puente, con
  JPQL) + tests de persistencia.
- **Etapa 04** — los servicios (gestión del catálogo, asignar puntos a productos, el guard de "no borrar el
  último punto") + tests.
- **Etapa 05** — los forms y validaciones.
- **Etapa 06** — los controllers y las vistas (perfil, publicar/editar, detalle).
- **Etapa 07** — el "muro" de onboarding para usuarios con perfil a medias.
