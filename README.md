# Rent The Slopes - PAW 2026A

**Rent The Slopes** es una aplicación web para el alquiler de equipamiento de nieve y montaña. La plataforma conecta **proveedores**, que publican productos, con **renters**, que buscan alquilarlos, centralizando la búsqueda, la gestión de reservas y el seguimiento de las operaciones en un único sistema.

<details>
	<summary>Contenidos</summary>
	<ol>
		<li><a href="#estado-del-proyecto">Estado del proyecto</a></li>
		<li><a href="#cómo-correrlo">Cómo correrlo</a></li>
		<li><a href="#funcionalidades-implementadas">Funcionalidades implementadas</a></li>
		<li><a href="#tecnologías">Tecnologías</a></li>
		<li><a href="#usuarios-de-testing">Usuarios de Testing</a></li>
		<li><a href="#logs-de-producción">Logs de Producción</a></li>
		<li><a href="#integrantes">Integrantes</a></li>
	</ol>
</details>

## Estado del proyecto

El proyecto está **migrando de Spring MVC + JSP a una API REST + SPA React**. Durante la migración
conviven dos superficies sobre el mismo dominio:

| Rama | Superficie | Rol |
|---|---|---|
| `main` | API REST (Jersey) + SPA React | **Entrega final** — todo el trabajo nuevo va acá |
| `legacy-jsp` | Spring MVC + JSP/JSTL | Congelada: la app entregada en TP1/TP2, solo hotfixes de demo |

- **SPA React:** completa (36 pantallas, 996 tests verdes), corriendo mock-first contra MSW.
- **API REST:** en arranque — el rollout va por el runbook de `0_Plans/rest-migration/final/`.
- Las capas de dominio (`models`, `persistence`, `services` y sus contratos) son **comunes a las dos
  superficies** y la migración no las modifica.

Para saber si un archivo cualquiera pertenece al legacy o a la entrega final, el mapa completo del
repo está en **[`MIGRATION.md`](MIGRATION.md)**. El estado vivo del pipeline paso por paso está en
[`0_Plans/rest-migration/PLAN_MAESTRO.md`](0_Plans/rest-migration/PLAN_MAESTRO.md).

<p align="right">(<a href="#rent-the-slopes---paw-2026a">Volver</a>)</p>

## Cómo correrlo

Todo pasa por [`run.sh`](run.sh):

```bash
./run.sh doctor    # verifica java 21+, node 22.12+, maven y la config local
./run.sh install   # mvn install -DskipTests + npm ci en frontend/
./run.sh demo      # SPA con la API mockeada — no necesita backend ni PostgreSQL
./run.sh dev       # SPA contra la API real (con ./run.sh api en otra terminal)
./run.sh api       # WAR completo (API + SPA) en Jetty :8080
./run.sh build     # mvn clean package — WAR con la SPA integrada
./run.sh test      # tests de backend + frontend
./run.sh check     # gate completo antes de commitear
./run.sh help      # todos los comandos
```

Requisitos: Java 21+, Maven 3.9+, Node 22.12+, PostgreSQL (solo para `api` / `build`). La
configuración local de BD y SMTP va en `webapp/src/main/resources/application.properties`, que no
está versionado — ver [`docs/setup.md`](docs/setup.md).

<p align="right">(<a href="#rent-the-slopes---paw-2026a">Volver</a>)</p>

## Funcionalidades implementadas

### Usuarios y Perfil

* **Registro y autenticación**: Los usuarios pueden registrarse, iniciar sesión, verificar su correo electrónico, recuperar su contraseña y mantener su sesión iniciada de forma persistente.
* **Gestión de perfil**: Los usuarios pueden editar su información personal, cargar una foto de perfil, cambiar su contraseña y eliminar su cuenta (*soft delete*).

### Catálogo de Productos y Búsqueda

* **Exploración avanzada**: El catálogo permite buscar publicaciones utilizando filtros por ubicación, categoría, género, condición, moneda, disponibilidad por rango de fechas, rango de precio, talles dependientes de la categoría y calificación mínima.
* **Ordenamiento flexible**: Los resultados pueden ordenarse por precio, precio total estimado, título, condición o calificación.
* **Experiencia de navegación mejorada**: Los filtros y fechas seleccionadas se mantienen durante la navegación para facilitar la comparación entre publicaciones.

### Favoritos

* **Guardado de publicaciones**: Los usuarios pueden agregar o quitar publicaciones de su lista de favoritos.
* **Acceso centralizado**: Los favoritos pueden consultarse y administrarse desde un panel dedicado.

### Publicación y Gestión de Productos

* **Administración de publicaciones**: Los proveedores pueden crear, editar, duplicar, pausar y eliminar publicaciones.
* **Configuración de disponibilidad**: Cada publicación permite definir fechas bloqueadas, precios y ubicaciones de retiro.
* **Gestión de contenido**: Se pueden cargar múltiples imágenes y mantener información detallada de cada producto.
* **Seguimiento de desempeño**: Los proveedores pueden consultar métricas detalladas (ingresos, vistas, visitantes únicos, tasa de conversión, duración promedio de alquileres y usuarios recurrentes. y recibir alertas sobre publicaciones con baja actividad (sin reservas hace 30 días).

### Precios Especiales por Fecha

* **Tarifas estacionales**: Los proveedores pueden configurar precios especiales para períodos específicos, permitiendo adaptar automáticamente los valores de alquiler según temporadas o eventos.

### Reservas y Retornos

* **Gestión completa de alquileres**: Los usuarios pueden solicitar reservas, responder solicitudes, cancelar operaciones y confirmar devoluciones.
* **Seguimiento de estados**: Tanto proveedores como alquilantes pueden visualizar el estado de cada reserva desde sus respectivos paneles.
* **Información de pickup**: Los detalles de la reserva incluyen ubicación y horarios acordados para el retiro y devolución del producto.

### Pagos

* **Cobro mediante CVU**: Los proveedores pueden registrar sus datos bancarios para recibir pagos por transferencia.
* **Carga de comprobantes**: Los alquilantes pueden adjuntar comprobantes de pago asociados a cada reserva.
* **Validación de pagos**: Los proveedores pueden aprobar o rechazar los comprobantes recibidos.
* **Pago en efectivo**: Los proveedores pueden ofrecer la opción de pago en efectivo, permitiendo coordinar el cobro directamente al momento del retiro o entrega del producto.

### Reseñas y Reputación

* **Sistema de calificaciones**: Los alquilantes pueden valorar sus experiencias mediante un sistema de estrellas.
* **Comentarios y fotografías**: Las reseñas pueden incluir texto descriptivo e imágenes.
* **Interacción pública**: Los proveedores pueden responder públicamente a las reseñas recibidas.
* **Reputación visible**: Las publicaciones muestran su calificación promedio dentro del catálogo.

### Solicitudes de Nuevas Ubicaciones

* **Propuesta de ubicaciones**: Los usuarios pueden solicitar nuevas ubicaciones para retiros y devoluciones.
* **Proceso de moderación**: Los administradores pueden aprobar o rechazar solicitudes, registrando todas las acciones realizadas.
* **Notificaciones automáticas**: Los usuarios reciben actualizaciones sobre el estado de sus solicitudes.

### Reportes y Moderación

* **Reportes de publicaciones**: Los usuarios pueden reportar publicaciones indicando un motivo y comentarios opcionales.
* **Herramientas de revisión**: Los administradores pueden filtrar, gestionar y resolver reportes.
* **Comunicación integrada**: Los administradores pueden iniciar conversaciones con proveedores y realizar seguimiento de cada caso.

### Administración de Plataforma

* **Gestión de usuarios y administradores**: Los administradores pueden activar o desactivar cuentas, reiniciar contraseñas, promover usuarios existentes a administradores e invitar por correo electrónico a nuevos administradores que aún no tengan una cuenta registrada.
* **Moderación de contenido**: Los administradores pueden supervisar publicaciones y solicitudes de ubicación, así como pausar o eliminar publicaciones cuando sea necesario.
* **Gestión de reportes**: Los administradores pueden revisar y resolver reportes realizados por los usuarios.
* **Auditoría administrativa**: Todas las acciones administrativas quedan registradas y pueden consultarse mediante un historial de actividad para garantizar trazabilidad.

### Notificaciones Automáticas

* **Correos transaccionales**: El sistema envía notificaciones relacionadas con verificación de cuenta, recuperación de contraseña, reservas, reseñas y solicitudes de ubicación.
* **Actualizaciones de estado**: Los usuarios reciben comunicaciones automáticas sobre eventos relevantes dentro de la plataforma.

### Internacionalización y Personalización

* **Soporte multiidioma**: La plataforma está disponible en español, inglés y francés.
* **Tema visual configurable**: Los usuarios pueden alternar entre modo claro y modo oscuro según sus preferencias.

<p align="right">(<a href="#rent-the-slopes---paw-2026a">Volver</a>)</p>


## Tecnologías

**Dominio y persistencia** (común a las dos superficies)

- Java 21 · Maven multi-módulo (7 módulos)
- Spring 5.3.33 (context, JDBC, ORM, Security)
- Hibernate 5.6 / JPA · Flyway
- PostgreSQL (producción) · HSQLDB en memoria (tests)
- Bean Validation 2.0 + Hibernate Validator
- JUnit 5 + Mockito · SLF4J + Logback
- Jetty (desarrollo) · WAR desplegable

**Entrega final**

- Jersey / JAX-RS para la API REST · JWT stateless
- React 19 + TypeScript + Vite 8
- TanStack Query · React Router · react-i18next (es/en/fr)
- Vitest + Testing Library + MSW

**Legacy** (rama `legacy-jsp`)

- Spring MVC + JSP/JSTL, custom tags y render server-side

<p align="right">(<a href="#rent-the-slopes---paw-2026a">Volver</a>)</p>

## Usuarios de Testing

### Usuario Normal:
- **Email:** demo.paw2026a.10@gmail.com
- **Contraseña:** G10_PAW2026a

### Usuario Admin:
- **Email:** admin.paw2026a.10@gmail.com
- **Contraseña:** G10_PAW2026a

> Nota: Las credenciales son válidas tanto para la página de Rent The Slopes como para Gmail, lo que permite verificar el correcto funcionamiento de la aplicación y el envío/recepción de correos electrónicos.
>
> Para probar la funcionalidad de reseñas y calificaciones, busca en el catálogo: **"Botas Snowboard Burton Starstruck Boa Talle EU 36_5"** — este producto ya cuenta con reseñas de usuarios que se pueden visualizar.

<p align="right">(<a href="#rent-the-slopes---paw-2026a">Volver</a>)</p>

## Logs de Producción

La aplicación genera dos archivos rotativos diarios (`maxHistory = 7` días) en el servidor de la cátedra, accesibles públicamente vía HTTP:

### Logs de la aplicación (`ar.edu.itba.*`, nivel `INFO`):
- **URL:** `http://pawserver.it.itba.edu.ar/logs/paw-2026a-10.YYYY-MM-DD.log`
- **Contenido:** mutaciones de estado, transiciones de reservas, envíos de mail, emisión de tokens, reglas de negocio rechazadas (`WARN`) y fallos inesperados (`ERROR`).

### Logs de warnings (librerías externas, nivel `WARN`):
- **URL:** `http://pawserver.it.itba.edu.ar/logs/paw-2026a-10-warnings.YYYY-MM-DD.log`
- **Contenido:** advertencias y errores provenientes de Spring, Hibernate, Jetty y demás dependencias.

### Ejemplo de acceso:
```
http://pawserver.it.itba.edu.ar/logs/paw-2026a-10.2026-04-30.log
http://pawserver.it.itba.edu.ar/logs/paw-2026a-10-warnings.2026-04-30.log
```

> Nota: Reemplazar `YYYY-MM-DD` por la fecha deseada. Solo se conservan los últimos 7 días — los archivos más antiguos se eliminan automáticamente por la política de rolling.

<p align="right">(<a href="#rent-the-slopes---paw-2026a">Volver</a>)</p>

## Integrantes

- Sebastián Caules (64331) - scaules@itba.edu.ar
- Josefina Ravera (65690) - jravera@itba.edu.ar
- Magalí Gonzalez Porzio (64028) - mgonzalezporzio@itba.edu.ar
- Tiago Heras (65627) - theras@itba.edu.ar
- Azul Grelle (65221) - agrelle@itba.edu.ar

<p align="right">(<a href="#rent-the-slopes---paw-2026a">Volver</a>)</p>

