# 02 — Modelo (`ProductDeliverySpot`, `Product`)

> **Pre-requisito:** sub-plan 01 (columna `active` en BD).
> **Acoplado con 03 + 04:** el cambio de modelo rompe los writes hasta que el DAO + servicio están en su lugar. Implementar/mergear juntos.
> Contexto: [`00-index.md`](00-index.md).

## `models/.../ProductDeliverySpot.java`

- Agregar campo:
  ```java
  @Column(name = "active", nullable = false)
  private boolean active = true;   // primitivo: null no tiene significado
  ```
- Constructor `(Product, String)` deja `active = true` (default del campo).
- Métodos de dominio:
  ```java
  public boolean isActive()   { return active; }
  public void deactivate()    { this.active = false; }
  ```
  (No hace falta `reactivate()`: con la estrategia *insertar-siempre* nunca se reactiva una fila inactiva — una location que vuelve es una fila nueva.)

## `models/.../Product.java`

- `deliverySpots`: de `@OneToMany(mappedBy="product", cascade=ALL, orphanRemoval=true, fetch=LAZY)` a **`@Transient`** (espeja `images`):
  ```java
  @Transient
  private List<ProductDeliverySpot> deliverySpots = new ArrayList<>();
  ```
- Borrar el comentario del `@OneToMany` (orphanRemoval / "must mutate same instance").
- `getDeliverySpots()`: sin cambios de firma; devuelve la lista inmodificable. El servicio la hidrata con **solo activos** (igual que `getImages()`), así que no se filtra en el getter.
- Agregar setter de hidratación (igual que `setImages`):
  ```java
  // Used only by the service layer to hydrate the @Transient delivery spots.
  // The field is @Transient, so this never triggers a DB write.
  public void setDeliverySpots(final List<ProductDeliverySpot> deliverySpots) {
      this.deliverySpots = deliverySpots;
  }
  ```
- **Eliminar** `replaceDeliverySpots(List<String>)` (el reconcile se mueve al servicio, sub-plan 04).

## Impacto inmediato (se resuelve en 03/04)

- `ProductServiceImpl` deja de compilar en los 3 call sites de `replaceDeliverySpots` (`:236`, `:318`, `:725`) → se reemplazan en el sub-plan 04.
- `BaseProductFormController:48` sigue usando `getDeliverySpots()` (OK, no cambia).

## Verificación

No compila aislado (esperado). La verificación real es al cerrar 02+03+04 con `mvn clean test`.
