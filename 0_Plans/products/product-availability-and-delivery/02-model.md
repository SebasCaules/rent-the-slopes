# Plan 02 — Modelo

> **Feature:** Product availability override + delivery spots
> **Fase:** 2 de 5 — entidad `ProductDeliverySpot` + campos y métodos de dominio en `Product`.
> **Pre-requisito:** Plan 01 completo (schema con las columnas y la tabla).
> **Output:** `mvn compile -pl models` en verde; Hibernate valida el mapeo contra el schema.

---

## Archivos a crear / modificar

| Archivo | Acción |
|---------|--------|
| `models/.../ProductDeliverySpot.java` | **Crear** |
| `models/.../Product.java` | Modificar — +2 campos + `@OneToMany` + getters + métodos de dominio |

---

## 1. Nueva entidad `ProductDeliverySpot.java`

Ruta: `models/src/main/java/ar/edu/itba/paw/models/ProductDeliverySpot.java`

```java
package ar.edu.itba.paw.models;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

@Entity
@Table(name = "product_delivery_spots")
public class ProductDeliverySpot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "description", nullable = false, length = 200)
    private String description;

    protected ProductDeliverySpot() {
        // Hibernate
    }

    public ProductDeliverySpot(final Product product, final String description) {
        this.product     = product;
        this.description = description;
    }

    public Long getId()            { return id; }
    public String getDescription() { return description; }
}
```

**Puntos clave:**
- Constructor sin-args `protected` (requerido por Hibernate).
- `@ManyToOne(fetch = LAZY)` hacia `Product` — default LAZY obligatorio (`docs/correcciones-cohorte.md`, EAGER en cascada es error grave).
- FK mapeada con la **entidad** `Product`, no con `Long productId` pelado.
- Sin setter de `description` ni de `product` — la entidad es inmutable desde fuera. La única forma de cambiar los spots es vía `Product.replaceDeliverySpots`.

---

## 2. `Product.java` — campos + relación + métodos de dominio

Ruta: `models/src/main/java/ar/edu/itba/paw/models/Product.java`

### 2a. Imports (verificar que estén o agregarlos)

```java
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.persistence.CascadeType;
import javax.persistence.OneToMany;
```

### 2b. Campos nuevos

```java
@Column(name = "availability_from")
private LocalTime availabilityFrom;

@Column(name = "availability_to")
private LocalTime availabilityTo;

@OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
private List<ProductDeliverySpot> deliverySpots = new ArrayList<>();
```

### 2c. Getters

```java
public LocalTime getAvailabilityFrom() { return availabilityFrom; }
public LocalTime getAvailabilityTo()   { return availabilityTo; }

public List<ProductDeliverySpot> getDeliverySpots() {
    return Collections.unmodifiableList(deliverySpots);
}
```

> `getDeliverySpots` devuelve una vista inmutable: ninguna capa superior puede mutar la colección por referencia (`docs/anti-patterns.md` — listas mutables pasadas entre capas).

### 2d. Métodos de dominio (la mutación vive en el modelo, la invoca el service)

```java
public void setAvailabilityOverride(final LocalTime from, final LocalTime to) {
    this.availabilityFrom = from;
    this.availabilityTo   = to;
}

public void replaceDeliverySpots(final List<String> descriptions) {
    this.deliverySpots.clear();   // orphanRemoval borra las filas viejas en el flush
    for (final String desc : descriptions) {
        this.deliverySpots.add(new ProductDeliverySpot(this, desc));
    }
}
```

**Puntos clave:**
- `replaceDeliverySpots` opera sobre la **misma** colección managed: `clear()` + `add(...)` → Hibernate emite los DELETE de los huérfanos y los INSERT nuevos en el flush. No reasignar la lista (`this.deliverySpots = new ArrayList<>(...)` rompe `orphanRemoval`).
- No exponer setters JavaBean sueltos de `availabilityFrom`/`availabilityTo`: el par se setea junto vía `setAvailabilityOverride` (refuerza la invariante "ambos o ninguno", aunque la validación dura está en el form).

### 2e. Ojo con `ProductServiceImpl.rebuild` / copia de shell

Si `ProductServiceImpl` tiene un método que reconstruye/copia un `Product` (patrón visto con `rating`/`ratingCount` `@Formula` en `plan_product-card-rating.md`), verificar que **no** pise `availabilityFrom`/`availabilityTo`/`deliverySpots` con valores vacíos al rehidratar. Si copia campo por campo, agregar estos tres a la copia.

---

## Verificación

```bash
mvn compile -pl models -q
mvn test -pl persistence -q   # hbm2ddl=validate confirma que el mapeo matchea el schema de la Fase 1
```

Si `hbm2ddl.auto` está en `validate`, un mismatch entre el `@Column`/`@Table` y el `schema.sql` rompe el arranque del contexto de test — buena señal de que el mapeo quedó alineado.

> **Siguiente paso:** [Plan 03 — Servicio](03-service.md).
