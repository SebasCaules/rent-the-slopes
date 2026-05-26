# [S4] `services/pom.xml` depende de `persistence` directo — CRÍTICA

> Auditor: General Audit V2. Severidad: **CRÍTICA**. Tiempo estimado: 30-60 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

`services/pom.xml:42-48` declara **dos** dependencias al módulo de persistencia:

```xml
<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence-contracts</artifactId>
</dependency>

<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence</artifactId>             <!-- VIOLACIÓN -->
</dependency>
```

El propósito del split `persistence-contracts` ↔ `persistence` documentado en `docs/setup.md` es:
> `services` may import: `service-contracts`, **`persistence-contracts`**, `models`. Must NOT import: persistence implementations.

Tener la dep de `persistence` compile-time anula esta garantía estructural. Hoy compila — y nada impide que mañana un `@Autowired UserJpaDao userDao` (clase concreta, no interfaz) en un service compile y rompa el contrato. La cátedra revisa la layer boundary table.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/pom.xml:42-48`:
```xml
<dependencies>
    <dependency>
        <groupId>ar.edu.itba.paw</groupId>
        <artifactId>service-contracts</artifactId>
    </dependency>
    <dependency>
        <groupId>ar.edu.itba.paw</groupId>
        <artifactId>persistence-contracts</artifactId>
    </dependency>
    <dependency>                                     <!-- LÍNEAS 45-48: borrar -->
        <groupId>ar.edu.itba.paw</groupId>
        <artifactId>persistence</artifactId>
    </dependency>
    <!-- ... -->
</dependencies>
```

## 3. OBJETIVOS DE INTERVENCIÓN

1. Borrar la dependencia `persistence` del `services/pom.xml`.
2. Correr `mvn clean compile` y arreglar cualquier `import` roto en `services/src/main/java`. Si hay imports de `ar.edu.itba.paw.persistence.SomethingJpaDao` o `SomethingJdbcDao`, son violaciones de capa que hay que reescribir para usar la interfaz desde `persistence-contracts`.
3. Verificar que `webapp/pom.xml` sí mantiene la dep `persistence` con scope `runtime` (es correcto que webapp la tenga runtime para que el WAR se ensamble).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — `services/pom.xml`

ANTES:
```xml
<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence-contracts</artifactId>
</dependency>
<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence</artifactId>
</dependency>
```

DESPUÉS:
```xml
<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence-contracts</artifactId>
</dependency>
<!-- (sin <dependency> de persistence) -->
```

### Paso 4.2 — Build y reparar imports

```bash
mvn clean compile
```

Si falla, leer los errores de import. Para cada uno:
- Identificar la clase importada (probablemente `SomethingJpaDao`).
- Reemplazar por la interfaz correspondiente desde `persistence-contracts` (probablemente `SomethingDao`).
- Actualizar el `@Autowired` o constructor del service.

### Paso 4.3 — Verificar webapp/pom.xml

`webapp/pom.xml` debería tener (es lo correcto):

```xml
<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence</artifactId>
    <scope>runtime</scope>
</dependency>
```

Si está con scope `compile` o sin scope, cambiarlo a `runtime`. Esto fuerza que `webapp` no pueda hacer `new UserJpaDao(...)` directamente (ya que el classpath de compilación no la ve), respetando DI estricta.

### Paso 4.4 — Verificar test scope (si aplica)

Si `services/src/test/` necesita `persistence` para algún test integrador, agregarla solo con scope `test`:

```xml
<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence</artifactId>
    <scope>test</scope>
</dependency>
```

(Pero **esto debería ser muy raro** — los service tests usan Mockito puro y no tocan la persistence concreta.)

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# 1. services/pom.xml ya no tiene persistence (solo persistence-contracts)
grep -A 1 "persistence" services/pom.xml | head -10
# (esperado: solo `persistence-contracts`)

# 2. Build limpio desde root
mvn clean install -DskipTests

# 3. Tests pasan
mvn test
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Intentar `import ar.edu.itba.paw.persistence.UserJpaDao` en un service | ✅ compila | ❌ no compila |
| 2 | `mvn dependency:tree -pl services` | persistence presente | persistence ausente |

### 5.3 Tests a agregar

Ninguno requerido. Este fix es estructural.

## 6. RIESGOS Y EDGE CASES

- **Si algún test de `services/src/test/` carga el `EntityManagerFactory`**, agregar `persistence` con scope `test`.
- **Si algún service tenía `import ar.edu.itba.paw.persistence.X`** (clase concreta), esto es una violación que estaba escondida. El compile error la expone — arreglarla migrando a la interfaz.

## 7. DEFINICIÓN DE HECHO

- [ ] `services/pom.xml` sin la dep `persistence` (solo `persistence-contracts`).
- [ ] `mvn clean install -DskipTests` verde.
- [ ] `mvn test` verde.
- [ ] `mvn dependency:tree -pl services` confirma que `persistence` no es dep directa.
- [ ] Imports rotos (si los hubo) reescritos para usar interfaces de `persistence-contracts`.
