# Prompt — Plan de tests unitarios de servicios

> Pegale esto a Claude Code en una sesión limpia. El objetivo de esta primera fase es **producir un plan**, no implementar tests todavía. El plan se entrega como un archivo markdown en `0_Plans/plan_service-test.md`.

---

## Contexto que tenés que leer ANTES de tocar nada

Leé estos archivos en este orden, sin saltearte ninguno:

1. `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md` — reglas vigentes de la cátedra y convenciones del equipo. Especial atención a la sección **8. UNIT TESTING**.
2. `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/0_Plans/directives_1era-entrega.md` — directrices detalladas de la 1era entrega. Sección **6. Tests** es la fuente de verdad para este trabajo.
3. `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/testing-practices.md` — convenciones de testing del proyecto.
4. `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java` — **referencia de estilo**. 629 líneas, JUnit 5 + Mockito, AAA, sin `verify`/`spy`. Todo lo que escribas tiene que parecerse a esto.
5. La estructura de `services/src/main/java/ar/edu/itba/paw/services/` (ya verificada — ver inventario abajo).

Si necesitás más contexto sobre algún patrón específico (ownership, paginación, validación), buscá la página correspondiente en `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/`.

---

## Inventario verificado del repo

### 12 ServiceImpl en `services/src/main/java/ar/edu/itba/paw/services/`

```
BlockServiceImpl
EmailServiceImpl
EmailVerificationServiceImpl
FavoriteServiceImpl
ImageServiceImpl
PasswordResetServiceImpl
PriceServiceImpl
ProductImageServiceImpl
ProductServiceImpl
RentServiceImpl
ReviewServiceImpl
UserServiceImpl
```

### 11 Tests existentes en `services/src/test/java/ar/edu/itba/paw/services/`

Todos los anteriores **excepto `PriceServiceImplTest`** (no existe — hay que crearlo desde cero).

---

## Objetivo de esta tarea

Producir un **plan completo** en `0_Plans/plan_service-test.md` que describa cómo vamos a llevar todos los tests de servicios a un estado consistente, completo y alineado con las directivas de cátedra. **No implementes tests todavía** — el plan se aprueba primero, después se ejecuta en otra sesión.

---

## Lineamientos obligatorios para el plan (y para los tests cuando se implementen)

### Estilo y estructura
- **Una cosa por test.** Si hay varios escenarios, **un test por escenario**. Si el nombre del test usa "and" / "y", probablemente sean dos tests.
- **Tests determinísticos.** Sin dependencias de orden de ejecución, sin `Random` sin seed, sin `Instant.now()` sin clock inyectable.
- **Estructura AAA** explícita con comentarios:
  ```java
  @Test
  public void approvePendingRent_returnsRentInApprovedStatus() {
      // ARRANGE
      ...

      // EXERCISE
      Rent result = rentService.approve(RENT_ID);

      // ASSERT
      Assertions.assertEquals(RentStatus.APPROVED, result.getStatus());
  }
  ```
- **Una sola llamada al método bajo test en EXERCISE.** Si tu test necesita llamar dos veces al método, son dos tests.
- **JUnit 5** (`org.junit.jupiter`). El proyecto ya usa Jupiter — ver `ProductServiceImplTest`.
- **Mockito con `@ExtendWith(MockitoExtension.class)` + `@Mock` + `@InjectMocks`.** Mismo patrón que `ProductServiceImplTest`.
- **Sin base de datos.** Mockear los DAOs y otros services. Si te encontrás necesitando una BD, está mal el approach (eso son tests de integración, otra capa).

### Reglas DURAS de cátedra (de `directives_1era-entrega.md` §6)

- **PROHIBIDO `Mockito.verify(...)`.** Testea implementación, no comportamiento. Si tu test necesita "fue llamado X veces", reformulá: ¿qué resultado/estado observable produjo eso?
- **PROHIBIDO `Mockito.spy(...)`.** Conviertís el SUT en un mock parcial; estás testeando el código alrededor del método, no el método.
- **PROHIBIDO `Mockito.InOrder`** — derivado de la prohibición de `verify`.
- **Permitido y deseable:**
  - `Mockito.when(...).thenReturn(...)` — stubear dependencias.
  - `Mockito.when(...).thenThrow(...)` — simular fallas.
  - `Mockito.any()`, `Mockito.eq(...)`, etc. — matchers para los stubs.
  - `Mockito.mock(...)` para objetos auxiliares dentro del test.
  - Asserts sobre el **valor retornado** y sobre **excepciones lanzadas** (`Assertions.assertThrows(...)`).
- **Métodos `void`:** antes de pelearte con cómo testearlo, preguntate si **realmente tiene que ser `void`**. En general en services se puede refactorizar a `boolean` o devolviendo el objeto modificado. Si decidís refactorizar, **dejá un comentario en el plan** y NO lo hagas en esta fase — primero acordamos.
- **Nunca tests sin asserts.** Un test sin assert siempre pasa.

### Qué se testea / qué no

- **Services con lógica real:** orquestaciones, validaciones de negocio, ramas con `if`/`switch`, ownership checks, combinación de varios DAOs. → **Sí, prioridad.**
- **Services pasamanos** (un solo método del DAO, sin lógica): **no** hace falta testearlos. Identificalos en el plan y marcalos como "skip — pasamanos".
- **Lo que NO se testea acá:** acceso real a BD (eso es la capa DAO, otro módulo), templates de mail (HTML rendering), JSPs.

### Cobertura esperada por método

- Happy path.
- Cada rama de `if` / `switch` / `try`.
- **Inputs nulos o inválidos** (cuando el método los acepta — si están bloqueados por validación de form, no acá).
- **Listas vacías** cuando el método las recibe o las puede devolver.
- **Recursos inexistentes** → `ResourceNotFoundException`.
- **Permisos** → `ForbiddenException` (ownership: owner OK, no-owner bloqueado, anónimo bloqueado).
- **Validaciones de negocio** que vivan en el service (ej. `InvalidSizeForCategoryException`).
- **Excepciones esperadas** del DAO propagadas correctamente o transformadas.

---

## Estructura obligatoria del plan

El archivo `0_Plans/plan_service-test.md` tiene que contener exactamente estas secciones, en este orden:

### 1. Resumen ejecutivo
- 5–10 líneas. Cuántos services, cuántos tests existen hoy, cuántos hay que crear desde cero, cuántos hay que refactorizar, estimación grosera del orden de magnitud (líneas / archivos).

### 2. Inventario y estado por servicio

Una tabla:

| # | Service | Test existe | Métodos públicos | Métodos con lógica real | Test refactor needed | Prioridad |
|---|---|---|---|---|---|---|
| 1 | BlockServiceImpl | sí | N | M | sí/no | alta/media/baja |
| 2 | ... | | | | | |

Después de la tabla, **un párrafo por service** describiendo:
- Su responsabilidad (1 línea).
- DAOs / services de los que depende.
- Si tiene lógica de ownership / validaciones / orquestaciones que requieren cobertura especial.

### 3. Análisis de los tests existentes

Para cada uno de los 11 tests existentes, identificá:
- **Smells concretos** (con `archivo:línea` cuando aplique):
  - Tests que testean más de una cosa (varios `EXERCISE` o múltiples asserts no relacionados).
  - **Uso de `Mockito.verify(...)` o `Mockito.spy(...)`** → marcar como BLOQUEANTE para refactor (rompe la regla dura de cátedra).
  - Tests sin asserts.
  - Asserts débiles (`assertNotNull` cuando deberíamos chequear el contenido).
  - Nombres poco claros (`test1`, `testCreate`, etc. — el nombre debe describir el escenario y el resultado esperado).
  - Falta de comentarios `// ARRANGE`, `// EXERCISE`, `// ASSERT`.
  - Asserts importantes faltantes (no se chequea el estado clave del retorno).
- **Cobertura faltante**: qué métodos / ramas / casos borde no están cubiertos.

Reportá esto como una lista por service. Sé específico — esto es lo que después se va a fixear.

### 4. Plan de tests por servicio

Para cada service, un bloque con:

```markdown
#### NombreServiceImpl

**Tests a crear (nuevos):**
- `metodo_escenario_resultadoEsperado()`
- ...

**Tests a refactorizar (existentes):**
- `nombreActualDelTest()` — qué problema tiene + cómo se reescribe (1 línea)
- ...

**Tests a eliminar (redundantes / mal planteados):**
- `nombre()` — por qué se va

**Métodos `void` candidatos a refactor:**
- `void apruebaXxx()` — recomendación: devolver `Xxx` / devolver `boolean` / dejar como void y validar side effect.
```

Cada test propuesto debe tener un nombre explícito en el formato:
`metodo_condicionInicial_resultadoEsperado()` — ej. `approve_pendingRent_returnsRentInApprovedStatus`, `findById_nonExistentId_throwsResourceNotFound`.

### 5. Orden de ejecución recomendado

Un grafo de dependencias / orden sugerido para ir tachando de a uno. Empezar por los services más independientes y subir hacia los más complejos (típicamente `RentServiceImpl` y `UserServiceImpl` son los más enredados — dejarlos para el final).

### 6. Definition of Done

Checklist verificable:
- [ ] Existe `XxxServiceImplTest` para cada `XxxServiceImpl` que tenga lógica real.
- [ ] Todos los tests pasan: `mvn -pl services -am test` → BUILD SUCCESS.
- [ ] Cero `Mockito.verify(...)` en `services/src/test/`. (`grep -rn "Mockito.verify\|\.verify(" services/src/test`).
- [ ] Cero `Mockito.spy(...)` en `services/src/test/`.
- [ ] Cero `InOrder` en `services/src/test/`.
- [ ] Cero tests sin al menos un `Assertions.assertXxx(...)` o `Assertions.assertThrows(...)`.
- [ ] Todos los tests siguen el patrón AAA con comentarios `// ARRANGE`, `// EXERCISE`, `// ASSERT`.
- [ ] Cada test tiene **un solo** llamado al método bajo test en la sección EXERCISE.
- [ ] Cobertura mínima por método: happy path + cada rama + nulls/empty + ownership cuando aplique.
- [ ] Nombres en formato `metodo_condicion_resultado()`.
- [ ] Imports y estilo consistentes con `ProductServiceImplTest`.

### 7. Riesgos y comportamiento ambiguo

Lista de cosas que detectaste explorando que necesitan decisión humana antes de implementar:
- Métodos `void` que probablemente convenga refactorizar (con recomendación).
- Comportamiento ambiguo: si X no existe, ¿el método tira excepción o devuelve `Optional.empty()`? Si hay inconsistencias entre services, listalas.
- DAOs no obvios o services interno-de-otro-service que generan dependencias enredadas.

### 8. Lo que NO está incluido en este plan

- Tests de DAOs (otra capa, otro plan).
- Tests de controllers.
- Refactor de código productivo (salvo `void → boolean` con aprobación previa).
- Tests de integración con BD real.

---

## Reglas duras para esta sesión

- **No escribas tests todavía.** Solo el plan.
- **No modifiques código productivo.** Si ves un bug evidente, mencionalo en la sección "Riesgos" del plan, no lo arregles.
- **No agregues `Mockito.verify` ni `spy` ni `InOrder` al plan** — son violaciones a las reglas de cátedra (ver `directives_1era-entrega.md` §6.3).
- **Si un service no tiene lógica real** (es pasamanos), no inventes tests para llenar — marcalo como skip y explicá por qué.
- **Si encontrás que un test existente ya viola alguna regla dura** (verify/spy/sin-asserts), listalo en §3 con `archivo:línea` para fixearlo después.

---

## Reporte al final de tu turno

Cuando termines, devolveme:

1. **Path absoluto** del plan creado: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/0_Plans/plan_service-test.md`.
2. **Resumen en 3 bullets:**
   - Cuántos services analizaste y cuántos tienen tests hoy.
   - Cuántos tests **nuevos** hay que crear (nombre del archivo) y cuántos **refactorizar** (nombre del archivo).
   - Cantidad de violaciones a reglas duras encontradas en tests existentes (`verify`, `spy`, sin asserts, etc.) — número, no detalle.
3. **Bloqueantes / decisiones pendientes:** lista corta de cosas que necesitás resolver con el humano antes de pasar a implementación (típicamente: refactorizaciones `void → boolean`, comportamientos ambiguos, services que dudás si son "pasamanos" o tienen lógica).
