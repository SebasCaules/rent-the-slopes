# [S1] Catálogo no filtra por `provider.enabled` — CRÍTICA

> Auditor: General Audit V4. Severidad: **CRÍTICA**. Tiempo estimado: 2-3 h.
> Dependencias: ninguna (pero la opción B se apoya en el patrón de snapshot de status ya existente para `UNDER_REVIEW`).

---

## 1. ANÁLISIS DE FALLA

El proyecto tiene un flujo de moderación que **desactiva usuarios**: `UserServiceImpl.deactivateUser` pone `User.enabled = false`, invocado desde `ReportServiceImpl` cuando un admin resuelve un reporte con `USER_DEACTIVATED`. La intención es sacar de circulación a un usuario abusivo (estafador, spammer).

Pero el catálogo público (`ProductJpaDao.buildWhereClause`) solo filtra `WHERE p.status = 'ACTIVE'`. **No hay JOIN ni filtro a `users.enabled`.** Tampoco la vista de detalle del producto ni `createRent` chequean `provider.enabled`. Resultado: los productos de un usuario desactivado **siguen apareciendo en el catálogo y siguen siendo reservables**. La desactivación por moderación queda funcionalmente evadida.

Vector concreto: un admin desactiva a un estafador reportado por 5 usuarios. Sus 10 publicaciones siguen listadas, visibles en el detalle, y un sexto usuario puede reservarlas e iniciar el flujo de pago. La acción de moderación no tuvo efecto sobre la superficie pública.

No es un IDOR clásico (no se accede a un recurso ajeno por id manipulado), pero es una **fuga de visibilidad de recursos que deberían estar ocultos + un agujero funcional de seguridad/abuse**: anula el propósito de la herramienta de moderación. Por eso CRÍTICA.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:346-385`:
```java
private static String buildWhereClause(final CatalogCriteria criteria, final List<Object> params) {
    final StringBuilder where = new StringBuilder(" WHERE p.status = ?");
    params.add(ProductStatus.ACTIVE.name());
    // location, category, gender, condition, currency, query, fechas...
    // NUNCA filtra por el estado enabled del provider
    return where.toString();
}
```

`services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java` — `deactivateUser` setea `enabled=false` pero **no** toca los productos del usuario.

## 3. OBJETIVOS DE INTERVENCIÓN

Decidir entre dos estrategias (recomendada: B, cierra todos los flujos):

**Opción A — filtro en la query del catálogo (mínimo):**
- `ProductJpaDao.buildWhereClause` + el count query: agregar `AND EXISTS (SELECT 1 FROM users u WHERE u.id = p.provider_id AND u.enabled = TRUE)`.
- Cubre catálogo, pero NO el detalle directo (`/products/{id}`) ni `createRent`.

**Opción B — cascada en la moderación (robusta):**
- `UserServiceImpl.deactivateUser`: cascadear los productos `ACTIVE` del usuario a `PAUSED` con snapshot del status previo (reusar el patrón de `status_before_review` que ya existe para `UNDER_REVIEW`).
- `UserServiceImpl.reactivateUser`: restaurar los productos a su status previo.
- Como el catálogo ya filtra `status=ACTIVE` y `createRent` ya valida estado, esto cierra el agujero en todos los flujos sin tocar queries.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 (Opción A) — filtro en la query

`ProductJpaDao.java` — `buildWhereClause`:
ANTES:
```java
final StringBuilder where = new StringBuilder(" WHERE p.status = ?");
params.add(ProductStatus.ACTIVE.name());
```
DESPUÉS:
```java
final StringBuilder where = new StringBuilder(
      " WHERE p.status = ?"
    + " AND EXISTS (SELECT 1 FROM users u WHERE u.id = p.provider_id AND u.enabled = TRUE)");
params.add(ProductStatus.ACTIVE.name());
```
Aplicar el **mismo** `EXISTS` al count query (`countQuery`) para que `totalCount` sea consistente con el contenido.

### Paso 4.2 (Opción B) — cascada en moderación

**Learn by Doing:** Esta decisión (qué status reciben los productos al desactivar, cómo se restauran, si se distingue PAUSED-por-moderación de PAUSED-por-el-usuario) es una decisión de diseño de dominio. Ver sección de implementación abajo.

`UserServiceImpl.deactivateUser`:
```java
@Transactional
public void deactivateUser(final Long targetUserId, final Long adminId, final String reason) {
    // ... lógica existente (enabled=false, audit log) ...
    // TODO(human): cascadear los productos ACTIVE del usuario a PAUSED con snapshot,
    //              decidiendo cómo distinguirlos de las pausas voluntarias del usuario
    //              para poder restaurarlos correctamente en reactivateUser.
}
```

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos
```bash
grep -n "enabled = TRUE\|provider.enabled\|u.enabled" persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java   # opción A
grep -n "deactivateUser" services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java   # opción B
mvn test -pl persistence -Dtest=ProductJpaDaoTest
```

### 5.2 Pruebas manuales
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Admin desactiva user con productos ACTIVE; ir al catálogo | productos visibles | productos NO visibles |
| 2 | Intentar reservar un producto de user desactivado (POST directo) | rent creado | rechazado |
| 3 | Reactivar al user | (n/a) | productos vuelven a estar visibles |

### 5.3 Tests a agregar (`ProductJpaDaoTest`)
- `testFindByCriteriaWhenProviderDisabledExcludesProducts` — populator con un user `enabled=false` que tiene un producto ACTIVE; el resultado del catálogo no lo incluye; `totalCount` lo excluye.
- (Opción B) `UserServiceImplTest.testDeactivateUserPausesActiveProducts` / `testReactivateUserRestoresProducts`.

## 6. RIESGOS Y EDGE CASES

- **Opción A:** el `EXISTS` debe ir también en el count query o `totalCount` diverge del contenido (ver hallazgo A2 de H2 sobre joins inconsistentes count vs ids). Verificar que no rompa la paginación 1+1.
- **Opción B:** distinguir un producto pausado por moderación de uno pausado voluntariamente por el usuario, para no reactivar algo que el usuario quería pausado. El snapshot de status previo lo resuelve.
- Un producto ya `PAUSED`/`DELETED` de un user desactivado no cambia (solo los `ACTIVE`).

## 7. DEFINICIÓN DE HECHO
- [ ] Productos de usuarios `enabled=false` no aparecen en el catálogo (test verde).
- [ ] (Opción B) no se pueden reservar; se restauran al reactivar.
- [ ] `totalCount` consistente con el contenido.
- [ ] `mvn clean compile` y `mvn test` pasan.
