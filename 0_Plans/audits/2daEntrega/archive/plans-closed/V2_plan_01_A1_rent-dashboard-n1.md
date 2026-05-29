# [A1] N+1 en dashboard de rents — ALTA

> Severidad: **ALTA**. Tiempo: 1-2 h.

## Problema

`Rent` declara `product/block/renter` como `@ManyToOne(LAZY)` (`models/Rent.java:28-38`). `RentJpaDao.fetchByIds` (`RentJpaDao.java:417-421`) los carga sin `JOIN FETCH`. Luego `RentServiceImpl.assembleRentData:411-431` invoca `RentData.of(rent)` que accede a `rent.getProduct().getImages()`, `rent.getBlock().getBlockFrom()`, `rent.getRenter().getName()` — 3 selects por rent. Dashboard con 12 rents = 36+ queries extra.

## Fix

`RentJpaDao.fetchByIds`:
```java
em.createQuery(
    "SELECT r FROM Rent r " +
    "JOIN FETCH r.product p " +
    "JOIN FETCH r.block b " +
    "JOIN FETCH r.renter u " +
    "WHERE r.id IN :ids", Rent.class)
    .setParameter("ids", ids)
    .getResultList();
```

Si Hibernate se queja de "duplicate fetch" con paginación, usar `JOIN FETCH` solo en este endpoint (que es 1+1 con IDs ya paginados aparte) y no en queries paginadas directamente (patrón documentado en `wiki/concepts/hibernate-jpa.md`).

Si `product.images` se sigue lazy-cargando (es `@OneToMany`), considerar agregar `JOIN FETCH p.images` o aceptar el N+1 sobre imágenes (1 por rent) si el dashboard solo muestra la primera imagen (ya hay batch en `ProductService.findByIds`).

## Verificación

- `mvn test -pl persistence -Dtest=RentJpaDaoTest`
- Habilitar `org.hibernate.SQL=DEBUG` en `logback-test.xml`, cargar dashboard con 12 rents, contar queries (esperado: < 5).

## Justificación

- `docs/anti-patterns.md` §"N+1 queries"
- `docs/hibernate-migration.md` §"Fetching"
- `wiki/concepts/hibernate-jpa.md` §"Lazy/Eager + JOIN FETCH"
