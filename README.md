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

- <b>Catálogo de Productos</b>: Se permite explorar un catálogo de publicaciones con filtros por ubicación, categoría, género, condición, moneda y talles dependientes de la categoría. También incluye ordenamiento por precio, título o condición, búsqueda por título y paginación.

- <b>Publicación y Edición de Productos</b>: Se permite a los usuarios crear, editar, pausar y eliminar sus propias publicaciones con imágenes, precios e información asociada.

- <b>Precios Especiales por Fecha</b>: Los proveedores pueden configurar precios especiales para rangos de fechas específicos, de modo que el valor de una publicación se ajuste automáticamente según temporada alta, temporada baja u otros períodos particulares.

- <b>Gestión de Reservas</b>: Se permite a los usuarios solicitar alquileres, responder solicitudes, cancelar reservas antes del pago y seguir el estado de cada operación desde su panel.

- <b>Flujo de Pago Manual</b>: Los proveedores pueden configurar su CVU para recibir pagos por transferencia, mientras que los renters pueden visualizar esa información, subir comprobantes de pago y confirmar la operación. A su vez, los proveedores pueden validar o rechazar dichos comprobantes.

- <b>Sistema de Favoritos</b>: Se permite guardar y quitar publicaciones como favoritas para acceder a ellas rápidamente desde el perfil del usuario.

- <b>Modo Claro/Oscuro</b>: Se incluye un selector de tema para alternar entre una interfaz clara y una oscura, mejorando la comodidad visual según la preferencia del usuario.

- <b>Perfil y Panel de Usuario</b>: Los usuarios pueden registrarse e iniciar sesión, editar su perfil, cambiar su contraseña y acceder a un panel personal donde gestionan sus productos, reservas y favoritos.

- <b>Autenticación y Recuperación de Acceso</b>: Se incluyen registro, inicio de sesión, verificación de correo, recuperación de contraseña y sesión persistente.

- <b>Reseñas y Calificaciones</b>: Los renters pueden dejar valoraciones sobre sus experiencias, aportando referencias para otros usuarios y ayudando a medir la calidad del servicio.

- <b>Internacionalización</b>: La plataforma ofrece soporte multiidioma en español, inglés y francés, según la preferencia del usuario.

- <b>Notificaciones por Mail</b>: Se envían correos automáticos para la verificación de cuenta, la recuperación de contraseña y las notificaciones relacionadas con el estado de las reservas.

- <b>Panel de Administración</b>: Se incluye un área de administración para usuarios admin, orientada a la gestión de usuarios y la moderación de contenido dentro de la plataforma.

<p align="right">(<a href="#rent-the-slopes---paw-2026a">Volver</a>)</p>


## Tecnologías

- Java 21
- Spring MVC 5.3.33
- Spring JDBC 5.3.33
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

