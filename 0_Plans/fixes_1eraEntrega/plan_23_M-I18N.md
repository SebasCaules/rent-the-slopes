# [M-I18N] `messages_es/en/fr` desincronizados — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 1-2 h (depende de cuántas keys faltan).
> Dependencias: ninguna. Recomendado correr **antes** del freeze de entrega para no interrumpir mid-feature.

---

## 1. ANÁLISIS DE FALLA

Tres archivos i18n con conteos de líneas distintos:

| Archivo | Líneas |
|---|---|
| `messages.properties` (default `es`) | 848 |
| `messages_en.properties` | 901 (53 líneas extra) |
| `messages_fr.properties` | 775 (73 líneas faltantes) |

`messages_en` tiene **más** keys que el default `es`. Eso es código zombi: keys que se documentaron en inglés pero nunca se traducen al español. Spring busca primero `messages_<locale>.properties` y cae al `messages.properties` si no encuentra. Una key que SOLO existe en `messages_en` rompe en español: el render muestra el `???key???` literal.

`messages_fr` tiene **menos** keys que el default. El user con browser en `fr` ve fallbacks parciales: algunos textos en francés, otros en español, otros en `???key???`. UX rota.

**Adicional**: la cátedra PAW pide solo `es` y `en`. `messages_fr` es trabajo extra que el equipo agregó por iniciativa propia. Si lo mantienen, deben sincronizarlo. Si no lo necesitan, eliminarlo entero (incluyendo la opción "fr" en `lang-toggle.tag:9` si está hardcoded).

PAW Wiki (`concepts/Internacionalización.md`):
> *Mantener los archivos i18n en perfecta paridad. Una key faltante en cualquier locale produce fallback inesperado o el placeholder `???key???`. Usar el skill `/i18n` (alias del proyecto) para diff sistemático.*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

```bash
$ wc -l webapp/src/main/resources/i18n/messages*.properties
  848 messages.properties
  901 messages_en.properties
  775 messages_fr.properties
```

`webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag:9` (declaración de idiomas soportados):
```
supportedLangs="es:Español,en:English,fr:Français"
```

Si se elimina `fr`, esta línea también debe perder la opción `fr:Français`.

## 3. OBJETIVOS DE INTERVENCIÓN

Decidir primero: **mantener o eliminar `fr`**.

### Camino A — eliminar `fr` (recomendado)
- **Borrar** `webapp/src/main/resources/i18n/messages_fr.properties`.
- **Modificar** `webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag` para quitar `fr:Français` del atributo `supportedLangs`.
- Buscar otras referencias a `fr`/`French`/`Français` en el código y limpiarlas.
- Sincronizar `messages.properties` (es) y `messages_en.properties`: agregar al `es` las keys que están solo en `en`, o eliminar las keys huérfanas en `en`.

### Camino B — mantener `fr` (si la cátedra/grupo lo decide)
- Sincronizar los 3 archivos para que tengan exactamente las mismas keys.
- Traducir las 73 keys faltantes en `fr` (apoyarse en `en` como referencia).
- Eliminar o trasladar al `es`/`en` las keys huérfanas en `en`.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Diagnosticar diferencias

Usar el skill del proyecto `/i18n` (cubre exactamente este caso):
```
/i18n
```

Sale un diff que muestra:
- Keys solo en `es`, solo en `en`, solo en `fr`.
- Keys huérfanas (definidas pero NO usadas en JSPs/tags).
- Strings hardcoded en JSP que deberían usar `<spring:message>`.

Sin el skill, manualmente:
```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/resources/i18n

# Extraer solo las keys (parte antes del =), ordenadas
awk -F= '/^[a-zA-Z]/ {print $1}' messages.properties      | sort -u > /tmp/keys_es.txt
awk -F= '/^[a-zA-Z]/ {print $1}' messages_en.properties   | sort -u > /tmp/keys_en.txt
awk -F= '/^[a-zA-Z]/ {print $1}' messages_fr.properties   | sort -u > /tmp/keys_fr.txt

# Keys solo en EN (no en ES)
comm -23 /tmp/keys_en.txt /tmp/keys_es.txt
# Keys solo en ES (no en EN)
comm -23 /tmp/keys_es.txt /tmp/keys_en.txt
# Keys faltantes en FR vs ES
comm -23 /tmp/keys_es.txt /tmp/keys_fr.txt
```

### Paso 4.2 (Camino A) — eliminar `fr`

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# 1. Borrar el archivo
rm webapp/src/main/resources/i18n/messages_fr.properties

# 2. Buscar referencias a "fr"
grep -rn '"fr"\|fr:Français\|Locale.*\bfr\b' webapp/

# 3. Editar lang-toggle.tag para quitar fr:Français
```

En `lang-toggle.tag:9`:
```jsp
<!-- ANTES -->
<%@ attribute name="supportedLangs" required="false" type="java.lang.String" %>
<%-- default: supportedLangs="es:Español,en:English,fr:Français" --%>

<!-- DESPUÉS -->
<%-- default: supportedLangs="es:Español,en:English" --%>
```

Y donde se invoque `<paw:lang-toggle supportedLangs="...">` en otras vistas/tags, ajustar.

### Paso 4.3 (ambos caminos) — sincronizar `es` y `en`

Para cada key huérfana en `en` (no existe en `es`), decidir:
- **Si la key se usa en JSP**: agregar al `es` con la traducción.
- **Si la key NO se usa**: eliminarla del `en` también.

Para keys que solo están en `es`, agregar al `en`:
```properties
# messages_en.properties
new.key.from.es=English translation here
```

### Paso 4.4 (Camino B solamente) — traducir `fr`

Para cada key faltante en `fr`, traducir desde `en`:
```properties
# messages_fr.properties
new.key=Traduction française
```

(Apoyarse en herramientas como DeepL para draft inicial; revisar manualmente.)

### Paso 4.5 — Verificar paridad final

```bash
wc -l webapp/src/main/resources/i18n/messages*.properties
# Esperado (Camino A): es y en tienen el mismo conteo de keys (no necesariamente líneas — los comentarios no importan)
# Esperado (Camino B): es, en, fr tienen el mismo conteo de keys
```

Comparar keys (ignorando comentarios y blanks):
```bash
diff <(awk -F= '/^[a-zA-Z]/ {print $1}' webapp/src/main/resources/i18n/messages.properties | sort -u) \
     <(awk -F= '/^[a-zA-Z]/ {print $1}' webapp/src/main/resources/i18n/messages_en.properties | sort -u)
# Esperado: vacío (paridad perfecta de keys)
```

### Paso 4.6 — Buscar strings hardcoded en JSP

```bash
# Buscar strings literales en JSPs/tags fuera de <c:out>, <spring:message>, etc.
grep -rn "text=\"[A-ZÁÉÍÓÚ][a-zA-ZáéíóúñÁÉÍÓÚÑ ]\+\"" webapp/src/main/webapp/WEB-INF/

# Buscar texto crudo entre tags HTML (heurística)
grep -rEn ">[A-ZÁÉÍÓÚ][a-zA-ZáéíóúñÁÉÍÓÚÑ ]{4,}<" webapp/src/main/webapp/WEB-INF/views/
```

Para cada hit, evaluar si es texto de UI que debería i18n-zarse. Si sí, mover a `messages.properties` y reemplazar con `<spring:message code="...">` o `<spring:message code="..." var="x"/><c:out value="${x}"/>`.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Paridad de keys es ↔ en
diff <(awk -F= '/^[a-zA-Z]/ {print $1}' webapp/src/main/resources/i18n/messages.properties | sort -u) \
     <(awk -F= '/^[a-zA-Z]/ {print $1}' webapp/src/main/resources/i18n/messages_en.properties | sort -u)
# Esperado: vacío

# B. (Camino A) fr no existe
ls webapp/src/main/resources/i18n/messages_fr.properties
# Esperado: No such file

# C. (Camino B) Paridad es ↔ fr
diff <(awk -F= '/^[a-zA-Z]/ {print $1}' webapp/src/main/resources/i18n/messages.properties | sort -u) \
     <(awk -F= '/^[a-zA-Z]/ {print $1}' webapp/src/main/resources/i18n/messages_fr.properties | sort -u)

# D. lang-toggle no menciona fr (Camino A)
grep -n "fr:" webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag
# Esperado: 0 matches

# E. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Browser en `es`, abrir `/catalog` | algún `???key???` posible | sin `???key???` |
| 2 | Browser en `en`, abrir `/catalog` | sin `???key???` (en tiene más) | sin `???key???` |
| 3 | (Camino B) Browser en `fr`, abrir `/catalog` | mezcla es/fr/`???key???` | todo en fr |
| 4 | (Camino A) Browser en `fr`, abrir `/catalog` | mezcla | todo en es (fallback al default) |
| 5 | Click en lang-toggle, ver opciones | es, en, fr | (A) es, en / (B) es, en, fr |

### 5.3 Tests a agregar

Test de paridad como invariante:
```java
@Test
public void testI18nKeysParityBetweenEsAndEn() throws IOException {
    final Properties es = new Properties();
    final Properties en = new Properties();
    try (var i1 = getClass().getResourceAsStream("/i18n/messages.properties");
         var i2 = getClass().getResourceAsStream("/i18n/messages_en.properties")) {
        es.load(i1);
        en.load(i2);
    }
    final Set<Object> esKeys = es.keySet();
    final Set<Object> enKeys = en.keySet();
    Assertions.assertEquals(esKeys, enKeys,
        "i18n key sets must match. Diff: " + symmetricDiff(esKeys, enKeys));
}
```

(Opcional pero útil — falla en CI si alguien agrega key en uno solo.)

## 6. RIESGOS Y EDGE CASES

- **`messages_fr.properties` referenciado por test/CI**. Si algún test asume que `fr` existe, va a romper en Camino A. Buscar `Locale.FRENCH` o `"fr"` en tests.
- **Keys con interpolación `{0}`/`{1}`**. Verificar que las traducciones nuevas mantengan el mismo número de placeholders. Una traducción con menos `{0}` rompe en runtime con `MissingFormatArgumentException`.
- **Encoding**. Los `.properties` son ISO-8859-1 por default en Java; los acentos se escriben como `á` (`á`) o usar `nativeToAscii`. Spring puede configurarse para UTF-8 con `MessageSource.setFileEncodings("UTF-8")` — verificar `WebConfig.MessageSource`.
- **Skill `/i18n` automatiza esto**. Si está disponible, usarlo: produce diff completo en segundos y sugiere fixes.
- **Coordinación**: ningún plan depende de éste; es atómico.

## 7. DEFINICIÓN DE HECHO

- [ ] (Camino A o B decidido y aplicado).
- [ ] `diff` de keys `es` ↔ `en` retorna vacío.
- [ ] (Camino A) `messages_fr.properties` no existe; `lang-toggle.tag` no ofrece `fr`.
- [ ] (Camino B) `diff` de keys `es` ↔ `fr` retorna vacío; las traducciones son legibles.
- [ ] No hay `???key???` visibles en las páginas principales (`/catalog`, `/products/{id}`, `/dashboard/my-rents`, `/profile`).
- [ ] (Opcional) Test `testI18nKeysParityBetweenEsAndEn` existe y pasa.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
