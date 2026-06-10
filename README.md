# Rent The Slopes - PAW 2026A

**Rent The Slopes** es una aplicación web para el alquiler de equipamiento de nieve y montaña. La plataforma conecta **proveedores**, que publican productos, con **renters**, que buscan alquilarlos, centralizando la búsqueda, la gestión de reservas y el seguimiento de las operaciones en un único sistema.

<details>
	<summary>Contenidos</summary>
	<ol>
		<li><a href="#funcionalidades-implementadas">Funcionalidades implementadas</a></li>
		<li><a href="#tecnologías">Tecnologías</a></li>
		<li><a href="#usuarios-de-testing">Usuarios de Testing</a></li>
		<li><a href="#logs-de-producción">Logs de Producción</a></li>
		<li><a href="#integrantes">Integrantes</a></li>
	</ol>
</details>

## Funcionalidades implementadas

- <b>Catálogo de Productos y Filtros</b>: Se permite explorar un catálogo de publicaciones con filtros por ubicación, categoría, género, condición, moneda, talles dependientes de la categoría, disponibilidad por rango de fechas, rango de precio y calificación mínima. Incluye ordenamiento por precio, título, condición, calificación y precio total estimado al filtrar por fechas. Las fechas de alquiler seleccionadas se mantienen prefilladas al navegar. Cada tarjeta muestra iconos visuales para talla y género, calificación promedio del producto, y permite compartir el enlace del producto con un clic. Los usuarios pueden ver el perfil del proveedor, su calificación promedio, total de reseñas y otros productos disponibles. El catálogo también calcula el precio total estimado directamente en el listado cuando se filtra por rango de fechas, incluye búsqueda por título y paginación.

- <b>Publicación y Gestión de Productos</b>: Los proveedores pueden crear, editar, duplicar, pausar y eliminar sus publicaciones, además de cargar imágenes, definir precios, bloquear fechas no disponibles, consultar disponibilidad y analíticas de cada producto. Las descripciones incluyen contadores de caracteres en tiempo real. Los proveedores reciben alertas automáticas cuando un producto no ha recibido reservaciones en los últimos 30 días para que puedan mejorar precios o fotos.

- <b>Precios Especiales por Fecha</b>: Los proveedores pueden configurar precios especiales para rangos de fechas específicos, de modo que el valor de una publicación se ajuste automáticamente según temporada alta, temporada baja u otros períodos particulares.

- <b>Gestión de Reservas y Retornos</b>: Se permite a los usuarios solicitar alquileres, responder solicitudes, cancelar reservas antes del pago, confirmar devoluciones y seguir el estado de cada operación desde su panel. Los renters pueden ver la ubicación de pickup y el horario en los detalles de su reserva, contactar al proveedor desde la página de detalles de la reserva, y reciben recordatorios automáticos antes de la fecha de pickup y retorno. Los proveedores pueden definir ubicaciones y horarios de pickup/retorno específicos para cada reserva, además de marcar devoluciones, ver retornos pendientes y recibir recordatorios automáticos antes de la fecha de retorno.

- <b>Flujo de Pago Manual</b>: Los proveedores pueden configurar su CVU para recibir pagos por transferencia, mientras que los renters pueden visualizar esa información, subir comprobantes de pago y confirmar la operación. A su vez, los proveedores pueden validar o rechazar dichos comprobantes.

- <b>Reseñas y Reputación</b>: Los renters pueden dejar valoraciones sobre sus experiencias, adjuntar fotos a sus reseñas, ver su historial de reseñas y recibir un aviso cuando ya están habilitados para opinar. El catálogo muestra la calificación promedio de cada producto y un desglose visual de la distribución de ratings. Los usuarios pueden ver el perfil del proveedor con su calificación promedio y total de reseñas. Los proveedores reciben notificaciones por mail cuando se publica una nueva reseña y pueden responder públicamente a los comentarios para interactuar con los renters.

- <b>Favoritos y Perfil de Usuario</b>: Los usuarios pueden registrarse e iniciar sesión, editar su perfil, cambiar su contraseña, guardar y quitar publicaciones como favoritas y acceder a un panel personal donde gestionan sus productos, reservas y favoritos. Los nuevos usuarios reciben un correo de bienvenida después de registrarse. Además, pueden eliminar su cuenta de manera reversible (soft delete) para poder recuperarla si cambian de opinión.

- <b>Autenticación y Recuperación de Acceso</b>: Se incluyen registro, inicio de sesión, verificación de correo, recuperación de contraseña y sesión persistente.

- <b>Internacionalización y Tema</b>: La plataforma ofrece soporte multiidioma en español, inglés y francés, según la preferencia del usuario, junto con un selector de tema para alternar entre una interfaz clara y una oscura.

- <b>Solicitudes de Ubicación</b>: Los usuarios pueden solicitar nuevas ubicaciones de alquiler y recibir confirmaciones por correo. El equipo de administración dispone de una bandeja de moderación para aprobar o rechazar pedidos, ver su estado, registrar qué admin actuó y notificar a usuarios y administradores involucrados.

- <b>Analítica para Proveedores</b>: Los proveedores pueden acceder a estadísticas detalladas para cada producto específico, incluyendo reservas completadas, ingresos, vistas totales, visitantes únicos, tasa de conversión, duración promedio de alquileres, locatarios frecuentes, calificación promedio y reseñas. Incluye gráficos de estado de reservas, vistas mensuales e ingresos mensuales, con filtros por rango de fechas.

- <b>Notificaciones por Mail</b>: Se envían correos automáticos para la verificación de cuenta, la recuperación de contraseña y las notificaciones relacionadas con el estado de las reservas.

- <b>Moderación de Reportes y Conversaciones</b>: Los usuarios pueden reportar productos con motivos y comentarios opcionales, recibir confirmaciones por mail y seguir el estado de sus reportes. Los administradores pueden filtrar, revisar, resolver y auditar reportes, iniciar conversaciones con proveedores, responder mensajes y coordinarse entre sí mediante notificaciones automáticas.

- <b>Administración de Plataforma</b>: Se incluye un área de administración para usuarios admin, orientada a la gestión de usuarios, el reinicio de contraseñas, la activación/desactivación de cuentas, la moderación de productos y el registro auditable de acciones administrativas.

<p align="right">(<a href="#rent-the-slopes---paw-2026a">Volver</a>)</p>


## Tecnologías

- Java 21
- Spring MVC 5.3.33
- Hibernate
- Bean Validation 2.0
- PostgreSQL
- HSQLDB para tests
- JSP y JSTL
- Maven
- Jetty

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

