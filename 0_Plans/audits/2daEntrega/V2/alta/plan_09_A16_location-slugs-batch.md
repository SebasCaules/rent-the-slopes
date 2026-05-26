# [A16] N+1 en `CatalogController.resolveLocationSlugs` — ALTA

> Severidad: **ALTA**. Tiempo: 30-60 min.

## Problema

`CatalogController.java:145-153` invoca `locationService.findBySlug` 1 vez por slug en un loop. Si el filtro tiene N locations, son N queries.

## Fix

Agregar método batch en `LocationService` y `LocationDao`:

```java
// LocationService
List<Location> findBySlugs(Set<String> slugs);
```

```java
// LocationJpaDao
@Override
public List<Location> findBySlugs(final Collection<String> slugs) {
    if (slugs == null || slugs.isEmpty()) return Collections.emptyList();
    return em.createQuery("FROM Location l WHERE l.slug IN :slugs", Location.class)
        .setParameter("slugs", slugs)
        .getResultList();
}
```

```java
// CatalogController.resolveLocationSlugs (refactor)
private List<Location> resolveLocationSlugs(final Set<String> slugs) {
    return locationService.findBySlugs(slugs);
}
```

## Archivos afectados

- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:145-153`
- `service-contracts/.../LocationService.java`
- `services/.../LocationServiceImpl.java`
- `persistence-contracts/.../LocationDao.java`
- `persistence/.../LocationJpaDao.java`

## Verificación

- Habilitar `org.hibernate.SQL=DEBUG`, cargar `/catalog?location=a&location=b&location=c`, contar queries de locations (esperado: 1).

## Justificación

- `docs/anti-patterns.md` §"N+1 queries / JOINs en Java"
- `docs/guidelines.md` §"Data Access & Performance"
