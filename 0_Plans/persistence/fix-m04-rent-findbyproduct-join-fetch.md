# Fix M-04 — `RentJpaDao.findByProduct` JOIN FETCH sin paginación

> **Audit:** H2-PERSISTENCE (`audits/2daEntrega/V5/meta/raw-agent-outputs/horizontal-H2-PERSISTENCE.md`), finding **M-04 (MEDIO)**.
> **Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:503-515`.
> **Tipo:** Bug Fix / aclaración de finding.

---

## 1. Qué dice el finding

> `RentJpaDao.findByProduct` carga la colección de bloques sin paginación con `DISTINCT` + `JOIN FETCH` (riesgo HHH000104 si crece). … si en el futuro se pagina o se ordena por algo con cardinalidad alta, el `JOIN FETCH` sobre `*ToMany` viola la regla 1+1.

Severidad asignada: **Media — preventiva; hoy no rompe.**

El código señalado:

```java
@Override
public List<Rent> findByProduct(final Long productId, final Set<RentStatus> statuses) {
    return em.createQuery(
            "SELECT DISTINCT r FROM Rent r " +
            "JOIN FETCH r.block b " +
            "JOIN FETCH r.renter u " +
            "WHERE r.product.id = :productId " +
            "AND r.status IN :statuses " +
            "ORDER BY b.blockFrom ASC",
            Rent.class)
            .setParameter("productId", productId)
            .setParameter("statuses", statuses)
            .getResultList();
}
```

---

## 2. Revisión del finding — ¿es un problema real?

**No como está descrito. La premisa técnica del finding es incorrecta.**

El finding asume que el `JOIN FETCH` es sobre una relación `*ToMany` ("carga la colección de bloques", "JOIN FETCH sobre `*ToMany`"). Verificado contra el modelo `models/src/main/java/ar/edu/itba/paw/models/Rent.java`:

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "block_id")
private Block block;          // línea 33-35  → TO-ONE

@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "renter_id")
private User renter;          // línea 37-39  → TO-ONE
```

Ambas relaciones fetcheadas (`r.block`, `r.renter`) son **`@ManyToOne`** — cada `Rent` apunta a **un** `Block` y **un** `User`. No hay ninguna colección en la query. Consecuencias:

| Riesgo afirmado | ¿Aplica? | Por qué |
|---|---|---|
| `HHH000104` ("firstResult/maxResults with collection fetch; applying in memory") | **No** | El warning solo se dispara cuando hay `setMaxResults`/`setFirstResult` **+ JOIN FETCH de una colección**. Acá no hay ninguno de los dos. |
| Multiplicación de filas por el JOIN FETCH | **No** | Los JOIN a relaciones to-one nunca multiplican filas (cardinalidad N:1). |
| Violación de la regla 1+1 | **No** | El modelo 1+1 (`docs/correcciones-cohorte.md` §4.1 #2) existe **solo** para paginar fetcheando colecciones. Sin colección fetcheada, no hay nada que violar. |
| `DISTINCT` necesario para deduplicar | **No** | Como los JOIN son to-one, no hay filas duplicadas que deduplicar → el `DISTINCT` es redundante (ver punto 3). |

**Dirección "1+1 si se pagina en el futuro":** incluso si mañana se le agregara `setMaxResults`, no haría falta el patrón 1+1, porque sigue sin haber `JOIN FETCH` de colección. Paginar fetcheando solo relaciones to-one es perfectamente válido en Hibernate y no dispara `HHH000104`. Así que la preocupación "preventiva" del finding también es endeble.

### Riesgo que sí es real (mucho más acotado)

El único punto legítimo, **distinto al que enuncia el finding**, es que el método es **no acotado**: devuelve *todos* los rents de un producto en los estados pedidos, sin límite. Pero:

- **Uso real:** se consume solo desde `RentServiceImpl.findActiveByProduct` (línea 831, con `CALENDAR_STATUSES`) y de ahí a `findActiveRentedRangesByProduct` — es decir, alimenta el **calendario** de un producto (bloqueos por reservas vivas). Ver `RentServiceImpl.java:828-841`.
- **Cardinalidad acotada por dominio:** un producto solo puede tener un número limitado de reservas vivas/futuras simultáneas; no es una lista que crezca sin techo como comentarios o likes. El propio finding lo reconoce: "la cardinalidad por producto se contiene".

Conclusión: **no hay bug.** Hay, a lo sumo, (a) un `DISTINCT` redundante y (b) la falta de un comentario que documente que el método es no-paginado a propósito, para que nadie le agregue `setMaxResults` creyendo que falta.

---

## 3. Alternativas para resolverlo

Ordenadas de menor a mayor intervención. **Recomendada: Alternativa B.**

### Alternativa A — Cerrar el finding sin tocar código

Marcar M-04 como **NO ES BUG** en `audits/2daEntrega/ESTADO.md`, citando que las relaciones fetcheadas son `@ManyToOne` (no colecciones), por lo que no hay riesgo de `HHH000104` ni violación 1+1.

- **Pro:** es la lectura técnicamente correcta; cero riesgo de regresión.
- **Contra:** deja el `DISTINCT` redundante y no documenta el contrato "no-paginado". Si otro auditor vuelve a mirar la misma query, puede re-levantar el mismo falso positivo.

### Alternativa B — Limpieza mínima + comentario de contrato (RECOMENDADA)

1. Quitar el `DISTINCT` redundante (los JOIN to-one no producen duplicados).
2. Agregar un comentario corto que fije el contrato: método de calendario, intencionalmente no-paginado, solo fetchea relaciones to-one.

```java
@Override
public List<Rent> findByProduct(final Long productId, final Set<RentStatus> statuses) {
    // Calendar query: returns ALL live rents for a product (cardinality bounded per product).
    // Intentionally NOT paginated. Both JOIN FETCH targets (block, renter) are @ManyToOne, so no
    // row multiplication and no HHH000104 risk — the 1+1 model is unnecessary here (no collection fetch).
    return em.createQuery(
            "SELECT r FROM Rent r " +
            "JOIN FETCH r.block b " +
            "JOIN FETCH r.renter " +
            "WHERE r.product.id = :productId " +
            "AND r.status IN :statuses " +
            "ORDER BY b.blockFrom ASC",
            Rent.class)
            .setParameter("productId", productId)
            .setParameter("statuses", statuses)
            .getResultList();
}
```

- **Pro:** elimina el ruido que originó el falso positivo, documenta la decisión de diseño, query marginalmente más barata (sin la pasada de dedup). Bajo riesgo.
- **Contra:** requiere re-correr los tests de `RentJpaDaoTest.findByProduct` (líneas 949, 1061) para confirmar que el orden/resultado no cambia. (No debería: sin duplicados, `DISTINCT` no cambia el resultado.)
- **Nota:** quitar el alias `u` no usado del `JOIN FETCH r.renter u` también limpia un warning menor.

### Alternativa C — Verificación empírica antes de tocar (defensa en profundidad)

Antes de quitar el `DISTINCT`, confirmar que efectivamente no hay duplicados activando `hibernate.show_sql`/log de la query en un test y comparando el conteo con y sin `DISTINCT` sobre el dataset de `populator.sql`. Si coinciden (deberían), aplicar Alternativa B.

- **Pro:** evidencia dura de que el `DISTINCT` es inocuo antes de removerlo.
- **Contra:** trabajo extra para algo que se deduce del mapeo; útil solo si se quiere blindaje total.

### Alternativa D (NO recomendada) — Migrar a 1+1 "por las dudas"

Reescribir el método al patrón 1+1 (query de IDs + fetch query). **Desaconsejada:** introduce complejidad innecesaria, una query extra, y *no resuelve ningún problema real* (no hay colección fetcheada). Sería cargo-cult del patrón 1+1 donde no aplica.

---

## 4. Plan de implementación (Alternativa B)

1. **Editar** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:503-515`:
   - Quitar `DISTINCT`.
   - Quitar el alias `u` no usado.
   - Agregar el comentario de contrato (ver Alternativa B).
2. **Correr** los tests de persistencia del método:
   ```bash
   mvn test -pl persistence -Dtest=RentJpaDaoTest
   ```
   Confirmar que `findByProduct` (tests en líneas 949 y 1061) siguen verdes — mismo contenido, mismo orden `blockFrom ASC`.
3. **Build completo** para descartar regresiones en `services` (consumidor en `RentServiceImpl.findActiveByProduct`):
   ```bash
   mvn clean test -pl persistence,services
   ```
4. **Actualizar** `audits/2daEntrega/ESTADO.md`: mover M-04 a cerrados con la nota "premisa del finding incorrecta (relaciones to-one, no colección); `DISTINCT` redundante removido + contrato documentado".

---

## 5. Verificación

- [ ] `RentJpaDaoTest.findByProduct` (×2) verdes tras el cambio.
- [ ] `mvn clean test -pl persistence,services` sin fallos.
- [ ] El calendario de producto (`/products/{id}/manage`, vía `findActiveRentedRangesByProduct`) sigue mostrando los mismos bloqueos (smoke manual opcional).
- [ ] M-04 marcado como cerrado en `ESTADO.md` con la aclaración del falso positivo.

---

## 6. Veredicto

**M-04 no es un bug.** El finding parte de una premisa equivocada (asume colección donde hay relaciones `@ManyToOne`). No hay riesgo de `HHH000104` ni de violación 1+1, ni hoy ni si se paginara. El valor de actuar es puramente higiénico: quitar un `DISTINCT` redundante y documentar que el método es no-paginado a propósito, para que el falso positivo no se vuelva a levantar. Se recomienda **Alternativa B**.
