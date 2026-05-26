# [I1/I2/I3] Drift de bundles i18n — ALTA

> Severidad: **ALTA**. Tiempo: 1-2 h (puramente traducción).

## Problema

- **I1:** 10 keys de `admin/locations` ausentes en `messages_en.properties` y `messages_fr.properties` — UI de admin rota para usuarios no-ES.
- **I2:** 11 keys `email.location-approved/rejected.*` ausentes en EN y FR — los emails fallan dentro de `@Async` con `NoSuchMessageException` (interactúa con S7 que silenciaba esto).
- **I3:** 13 keys ausentes en FR: `myHistory.*`, `navbar.notification`, `admin.tabs.notification`. La memoria del proyecto dice explícitamente "siempre traducir al francés".

## Fix

1. Listar las keys faltantes:
```bash
cut -d'=' -f1 webapp/src/main/resources/i18n/messages.properties | sort > /tmp/default.txt
cut -d'=' -f1 webapp/src/main/resources/i18n/messages_en.properties | sort > /tmp/en.txt
cut -d'=' -f1 webapp/src/main/resources/i18n/messages_fr.properties | sort > /tmp/fr.txt

comm -23 /tmp/default.txt /tmp/en.txt > /tmp/missing_en.txt
comm -23 /tmp/default.txt /tmp/fr.txt > /tmp/missing_fr.txt
```

2. Para cada key faltante, copiar la línea del default y traducir el valor.

3. Verificar `messages_fr.properties` tiene 19 keys huérfanas (I4) — pueden borrarse o mantenerse como "futuro uso". Borrar las que son leftovers reales (footer.howToPublish, manage.status.payment_*, etc.).

## Verificación

```bash
diff <(cut -d'=' -f1 webapp/src/main/resources/i18n/messages.properties | sort) \
     <(cut -d'=' -f1 webapp/src/main/resources/i18n/messages_en.properties | sort)
# (idealmente: 0 diferencias para keys core)

diff <(cut -d'=' -f1 webapp/src/main/resources/i18n/messages.properties | sort) \
     <(cut -d'=' -f1 webapp/src/main/resources/i18n/messages_fr.properties | sort)
# (idealmente: 0 diferencias)
```

Test manual: cambiar locale a EN, navegar a `/admin/locations`, confirmar que todos los textos están traducidos. Idem para FR.

## Justificación

- `docs/views-and-jsp.md` §"i18n"
- Memoria del proyecto: "siempre traducir al francés también"
- I2 cierra una causa concreta de mails silenciosos (relacionado con S7)
