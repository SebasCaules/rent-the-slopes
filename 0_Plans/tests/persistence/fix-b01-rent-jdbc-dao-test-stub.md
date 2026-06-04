# fix-b01-rent-jdbc-dao-test-stub

**Audit finding:** B-01 (ALTO) — `horizontal-H2-PERSISTENCE.md`
**Severidad:** Alta
**Esfuerzo:** mínimo (borrar un archivo)

---

## Problema

`persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java` tiene 5 líneas y no contiene ninguna clase Java ni ningún `@Test`:

```java
package ar.edu.itba.paw.persistence;

// Tests de la implementación legacy JDBC reemplazada por RentJpaDao.
// Ver RentJpaDaoTest para la suite activa.
```

Esto viola dos reglas simultáneamente:

1. **Tests comentados prohibidos** — `docs/anti-patterns.md` checklist negativo y `docs/correcciones-cohorte.md §5`.
2. **Basura commiteada prohibida** — `docs/guidelines.md` (Repository hygiene): "Tests commented out (delete them or fix them)."

Adicionalmente, Maven Surefire escanea cualquier archivo que termina en `Test.java`. Aunque en este caso el archivo no compila como clase Java (no hay `public class`), su presencia envía una señal equivocada al corrector y puede generar warnings en tiempo de build.

La suite activa de `RentDao` ya está cubierta por `RentJpaDaoTest.java` en el mismo directorio.

---

## Fix

### Paso 1 — Borrar el archivo stub

```bash
rm persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java
```

### Paso 2 — Verificar que los tests siguen pasando

```bash
mvn test -pl persistence
```

Esperado: build `BUILD SUCCESS` sin warnings de Surefire sobre `RentJdbcDaoTest`.

### Paso 3 — Confirmar que `RentJpaDaoTest` corre correctamente

```bash
mvn test -pl persistence -Dtest=RentJpaDaoTest
```

---

## Checklist de cierre

- [ ] `RentJdbcDaoTest.java` eliminado del árbol de fuentes.
- [ ] `mvn test -pl persistence` pasa sin errores ni warnings relacionados.
- [ ] `RentJpaDaoTest` sigue siendo la única clase de tests activa para `RentDao`.
