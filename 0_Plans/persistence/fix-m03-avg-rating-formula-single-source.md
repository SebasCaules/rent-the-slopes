# fix-m03-avg-rating-formula-single-source

**Audit:** H2-PERSISTENCE · **Finding:** M-03 (MEDIO)
**Severidad:** Media — divergencia silenciosa si alguien cambia una expresión y olvida la otra.

---

## Problema

La fórmula `AVG(rating * 1.0)` existe en **dos sitios independientes** sin ningún vínculo entre ellos:

| Lugar | Tipo de query | Líneas |
|---|---|---|
| `ProductJpaDao.AVG_RATING_SUBQUERY` | Native SQL correlated subquery | `:46-49` |
| `ReviewJpaDao.findRatingSummariesByProductIds` | JPQL GROUP BY | `:132` |

Ambas usan `* 1.0` por la misma razón técnica: la columna `rating` es `SMALLINT`, y sin la coerción HSQLDB trunca el promedio a entero. Si algún día cambia el tipo de la columna (p.ej. a `NUMERIC`) o se requiere redondeo distinto, hay que actualizar los dos sitios. No hay ningún mecanismo que lo recuerde.

La fuente primaria de la regla cátedra: `docs/domain-and-layering.md` "Single Source of Truth — Every business rule must have a single authoritative implementation."

---

## Análisis de opciones

### Opción A — `@Formula` en `Product` (descartada)

El audit sugiere centralizar en `@Formula("(SELECT COALESCE(AVG(...), 0) FROM ...)")` en `Product`.  
**Ya fue intentado y reemplazado** (`Product.java:114-118`): el equipo migró de dos `@Formula` correlacionados a `setRatingSummary()` hidratado por batch en servicio, precisamente para evitar N+1. Revertir sería regresión de performance.

### Opción B — Constante compartida (elegida)

Los dos strings de SQL no son idénticos (uno es native SQL con alias de tabla, el otro es JPQL con navegación de entidad), pero **la expresión de agregación** sí es la misma: `AVG(<campo> * 1.0)`.

Fix mínimo y auditable: extraer una constante de documentación `RATING_FLOAT_AVG_COMMENT` en la misma clase auxiliar donde ya vive el conocimiento (`ReviewJpaDao`), y añadir una referencia cruzada en `ProductJpaDao` que explicite el vínculo.

---

## Implementación

### Paso 1 — Constante con explicación en `ReviewJpaDao`

En `ReviewJpaDao.java`, antes del método `findRatingSummariesByProductIds`, añadir:

```java
// AVG(rating * 1.0) — the "* 1.0" coerces SMALLINT to floating-point so HSQLDB does not
// truncate the average to an integer. PostgreSQL does not need it but it is harmless.
// ProductJpaDao.AVG_RATING_SUBQUERY uses the same idiom for the same reason; both must
// be updated together if the `rating` column type changes.
private static final String JPQL_RATING_AVG = "AVG(r.rating * 1.0)";
```

Reemplazar el literal en la query:

```java
// antes
"SELECT r.rent.product.id, AVG(r.rating * 1.0), COUNT(r) " +

// después
"SELECT r.rent.product.id, " + JPQL_RATING_AVG + ", COUNT(r) " +
```

### Paso 2 — Comentario de referencia cruzada en `ProductJpaDao`

Encima de `AVG_RATING_SUBQUERY`:

```java
// "* 1.0" coerces SMALLINT to float — same rationale as ReviewJpaDao.JPQL_RATING_AVG.
// Both must be updated together if the `rating` column type changes.
private static final String AVG_RATING_SUBQUERY =
        "(SELECT COALESCE(AVG(rv.rating * 1.0), 0)"
        + "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id"
        + "  WHERE rt.product_id = p.id)";
```

### Paso 3 — Verificación

```bash
# Confirmar que solo existen los dos usos esperados (ninguno sin comentario)
grep -rn "rating \* 1\.0" --include="*.java" .
# Debe devolver exactamente:
#   persistence/.../ProductJpaDao.java:<linea>
#   persistence/.../ReviewJpaDao.java:<linea>

# Build limpio para asegurar que no hay errores de compilación
mvn clean package -pl persistence -am -q
```

---

## Archivos modificados

| Archivo | Cambio |
|---|---|
| `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java` | Extraer literal a constante `JPQL_RATING_AVG` con comentario explicativo |
| `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java` | Añadir comentario de referencia cruzada sobre `AVG_RATING_SUBQUERY` |

---

## Notas

- Sin cambios en tests (no se modifica comportamiento, solo estructura interna).
- El fix no es un refactor de queries — las queries producen exactamente el mismo SQL/JPQL que antes.
- Si en el futuro se cambia `rating` a `NUMERIC` o `FLOAT`, el comentario en `ProductJpaDao` apunta al lugar correcto para el segundo cambio.
