# VRIA Backend

VRIA es un sistema de gestión comercial y logística. Este repositorio contiene su backend: una API REST que permite administrar el catálogo de productos, controlar el inventario, registrar los pagos recibidos por transferencia y hacer seguimiento a las entregas a clientes.

Está construido con Java 25 y Spring Boot 4, usa PostgreSQL como base de datos y protege el acceso mediante tokens JWT.

## ¿Qué se puede hacer con VRIA?

- **Gestionar usuarios.** Los administradores crean, editan y dan de baja a las personas que usan el sistema, y les asignan un rol.
- **Mantener el catálogo de productos.** Cada producto tiene nombre, referencia, descripción, precio, existencias, una foto y, opcionalmente, una categoría.
- **Organizar por categorías.** Las categorías agrupan los productos. Si se elimina una categoría, sus productos no se pierden: simplemente quedan sin categoría.
- **Descontar existencias.** Cuando sale mercancía se puede reducir el stock de un producto. El sistema impide descontar más unidades de las que hay disponibles.
- **Registrar transferencias.** Se guardan los pagos recibidos por transferencia bancaria: cliente, banco, cuenta de destino, referencia, monto, moneda y fecha. Se puede subir el comprobante para que la IA proponga los datos; quedan pendientes de conciliación.
- **Hacer seguimiento a las entregas.** Cada entrega registra el cliente, el responsable, la dirección, la forma de pago (transferencia o efectivo) y la fecha. Además, avanza por cuatro estados: en preparación, lista, enviada y entregada. El sistema también guarda quién la creó.

## Roles

El sistema tiene tres tipos de usuario, y cada uno ve solo lo que necesita para su trabajo:

| Rol | Para quién es | Qué puede hacer |
|-----|---------------|-----------------|
| **Administrador** (`ADMIN`) | Quien gestiona el negocio | Todo: usuarios, productos, categorías, transferencias y entregas |
| **Bodeguero** (`WAREHOUSE_KEEPER`) | Quien maneja el inventario | Productos y categorías |
| **Asesor comercial** (`COMMERCIAL_ADVISOR`) | Quien atiende a los clientes | Transferencias y entregas |

Cualquier usuario que haya iniciado sesión puede consultar el listado de productos, porque este alimenta el indicador de stock del panel principal.

## Cómo funciona la sesión

Al registrarse o iniciar sesión, el servidor entrega dos tokens:

- un **token de acceso**, de corta duración, que acompaña cada petición;
- un **token de renovación**, que solo se envía a las rutas de autenticación y sirve para obtener un par nuevo cuando el de acceso expira.


Si el cliente no es un navegador, como Postman o una integración, también puede enviar el token en el encabezado `Authorization: Bearer <token>`.

Las contraseñas se guardan cifradas y las cuentas deshabilitadas no pueden autenticarse.

## Endpoints principales

Todas las rutas parten de `/api/v1`.

**Autenticación** (públicas, salvo `/me`)

| Método | Ruta | Descripción |
|--------|------|-------------|
| POST | `/auth/register` | Crea un usuario e inicia su sesión |
| POST | `/auth/login` | Inicia sesión con correo y contraseña |
| POST | `/auth/refresh` | Renueva los tokens de la sesión |
| POST | `/auth/logout` | Cierra la sesión y borra las cookies |
| GET | `/auth/me` | Devuelve el usuario de la sesión actual |

**Usuarios:** `/users`, con listado, consulta, creación, edición y eliminación.

**Categorías:** `/categories`, con listado, consulta, creación, edición y eliminación.

**Productos:** `/products`, con listado, consulta, filtro por categoría (`/products/category/{id}`), creación, edición, eliminación y reducción de stock (`PATCH /products/{id}/reduce?quantity=N`).

**Transferencias:** `/transfers`, con listado, consulta, creación y eliminación.

- **Creación:** exige el encabezado `Idempotency-Key` (8 a 100 caracteres; se recomienda un UUID) y el campo `reference`. `currency` es opcional (`COP` por defecto) y `receiptId` también. El estado (`PENDIENTE_CONCILIACION`), el origen (`WEB`) y el usuario los fija el servidor.
- **Reintentos:** la misma clave con los mismos datos devuelve la transferencia original con `200`, sin duplicarla ni notificar de nuevo. La misma clave con otros datos responde `409`. Genera una clave nueva cada vez que cambien los datos.
- **Duplicados:** no se admiten dos transferencias con la misma referencia, banco y monto (sin distinguir mayúsculas, tildes ni espacios): `409`.
- **Eliminación:** libera el comprobante vinculado, que puede volver a usarse.

**Comprobantes** (`ADMIN` y `COMMERCIAL_ADVISOR`; cada usuario solo puede usar los que subió)

| Método | Ruta | Descripción |
|--------|------|-------------|
| POST | `/receipts` | Sube el archivo (multipart, campo `file`; JPG, PNG, WEBP o PDF; máximo 8 MB). `201` con `receiptId`; `200` si ese usuario ya lo había subido |
| POST | `/receipts/{id}/extract` | Devuelve el borrador leído por la IA. No crea ninguna transferencia. Repetirlo devuelve el borrador guardado |

Estados del comprobante: `SUBIDO → EXTRAIDO → USADO`. El borrador incluye `amount`, `currency`, `date` (sin hora), `reference`, `bank`, `confidence`, `requiresReview` y `warnings`; los datos leídos pueden ser `null`.

Si la lectura falla, el comprobante sigue en `SUBIDO`: se puede reintentar o registrar la transferencia a mano con el mismo `receiptId`.

| Código | Motivo |
|--------|--------|
| `409` | El comprobante ya se usó o hay otra lectura en curso |
| `413` / `415` | Archivo demasiado grande o formato no admitido |
| `422` | El archivo no parece un comprobante |
| `502` | La IA o el almacenamiento no están disponibles |
| `504` | La IA tardó demasiado |

Los archivos se guardan en Cloudinary (carpeta `vria/transfers`) como recursos `authenticated`: no tienen URL pública. El servidor no conserva copias en disco. Al registrar la transferencia se renombran como `referencia_fecha_id`.

**Entregas:** `/deliveries`, con listado, consulta, filtro por estado (`/deliveries/state/{estado}`), creación, cambio de estado (`PATCH /deliveries/{id}/state?state=...&reason=...`) y eliminación (`DELETE /deliveries/{id}?reason=...`). El motivo (`reason`) admite hasta 255 caracteres y es **obligatorio al retroceder un estado y al eliminar**; si falta, la API responde `400`.

- **Flujo:** `PREPARING → READY → SHIPPED → DELIVERED`. Se avanza o retrocede un paso a la vez, `DELIVERED` es terminal, y solo se crean o eliminan domicilios en `PREPARING`/`READY`. Si se viola una regla, la API responde `409 Conflict`.
- **Trazabilidad:** `GET /deliveries/{id}/history` devuelve, en orden cronológico, cada movimiento (`CREATED`, `ADVANCED`, `REVERTED`, `DELETED`) con el estado origen y destino, el motivo, el usuario (id, nombre y rol) y la fecha. El historial es inmutable y se conserva aunque se elimine el domicilio o el usuario. **Solo lo consultan los administradores y el usuario que registró el domicilio**; para cualquier otro, la API responde `403`.

**Notificaciones:** `/notifications`. Cada creación, edición, eliminación, salida de stock o cambio de estado de despacho queda registrado con su autor y fecha. Lo que ve cada usuario depende de su rol:

| Rol | Ve |
|-----|----|
| Administrador | Todos los movimientos |
| Encargado de bodega | Movimientos de productos y categorías, sin importar quién los hizo |
| Asesor comercial | Movimientos de productos y categorías, más sus propias transferencias y domicilios |

| Método | Ruta | Descripción |
|--------|------|-------------|
| GET | `/notifications?module=PRODUCT&page=0&size=20` | Notificaciones del día, paginadas del más reciente al más antiguo (`module` es opcional) |
| GET | `/notifications/unread-count` | Cantidad de notificaciones sin leer (no cuenta las acciones propias) |
| PATCH | `/notifications/read-all` | Marca todo como leído |

Las notificaciones son diarias: solo se muestran las del día en curso y a medianoche se eliminan las de días anteriores. El día se calcula con la zona horaria `NOTIFICATIONS_ZONE` (por defecto `America/Bogota`).

La documentación interactiva completa, con los modelos de cada petición y respuesta, está en Swagger:

```
http://localhost:8080/swagger-ui.html
```

### Ejemplo: iniciar sesión

```http
POST /api/v1/auth/login
Content-Type: application/json

{
  "email": "ana.gomez@vria.com",
  "password": "SuperSegura123"
}
```

Respuesta (los tokens `access_token` y `refresh_token`):

```json
{
  "idUser": 1,
  "name": "Ana",
  "email": "ana.gomez@vria.com",
  "role": "ADMIN"
}
```

## Manejo de errores

Los errores se devuelven siempre con la misma forma, para que el frontend los muestre sin complicaciones:

- **400**: datos inválidos o una regla de negocio incumplida, por ejemplo un correo ya registrado o stock insuficiente. Si falla la validación de campos, la respuesta indica qué campo falló y por qué.
- **401**: credenciales incorrectas o sesión inválida.
- **403**: el usuario no tiene permiso para esa operación según su rol, o el comprobante es de otro usuario.
- **409**: la operación choca con el estado actual (por ejemplo, una transferencia duplicada).
- **500**: error inesperado del servidor.

```json
{
  "timestamp": "2026-10-12T10:15:30",
  "status": 400,
  "message": "Stock insuficiente para el producto Silla: disponible 3, solicitado 5"
}
```

## Organización del código

El proyecto se organiza por módulos de negocio. Cada módulo agrupa sus propios controladores, servicios, repositorios, modelos y DTOs:

```
com.vria
 ├── auth        → registro, inicio y cierre de sesión
 ├── users       → usuarios y roles
 ├── products    → productos y categorías
 ├── transfer    → transferencias recibidas
 ├── receipt     → archivos de comprobantes, almacenamiento privado y lectura por IA
 ├── delivery    → entregas y su estado
 ├── notifications → historial de movimientos y su visibilidad por rol
 └── config      → seguridad, JWT, CORS, Swagger y manejo de errores
```

Dentro de cada módulo, cada clase tiene una sola responsabilidad:

| Paquete      | Responsabilidad                                                                 |
|--------------|---------------------------------------------------------------------------------|
| `controller` | Expone los endpoints HTTP y delega en los servicios.                            |
| `service`    | Orquesta los casos de uso: valida, persiste y dispara las notificaciones.       |
| `mapper`     | Convierte entre entidades y DTOs (`toDTO`/`toResponse`, `toEntity`, `updateEntity`). No consulta repositorios ni codifica contraseñas: recibe esos datos ya resueltos. |
| `activity`   | Redacta el mensaje de cada movimiento y lo publica como `ActivityEvent` mediante `ActivityPublisher`. |
| `model`      | Entidades JPA y reglas propias de la entidad (por ejemplo, `Product.reduceStock`). |
| `repository` | Acceso a datos con Spring Data JPA.                                             |
| `dto`        | Contratos de entrada y salida de la API.                                        |

El módulo `notifications` divide su lógica en `NotificationRecorder` (registra los eventos), `NotificationQueryService` (consulta el historial visible por rol) y `NotificationReadTracker` (estado de lectura de cada usuario).

## Requisitos

- JDK 25
- Maven 3.9 o superior
- PostgreSQL 15 o superior

## Variables de entorno

Además de las de base de datos (`DB_DATABASE`, `DB_USERNAME`, `DB_PASSWORD`) y JWT (`JWT_SECRET`, `JWT_EXPIRATION`, `JWT_REFRESH_EXPIRATION`, `JWT_COOKIE_SECURE`, `JWT_COOKIE_SAME_SITE`):

| Variable | Obligatoria | Descripción |
|----------|-------------|-------------|
| `IA_SERVICE_URL` | Sí | URL del microservicio de IA, p. ej. `http://localhost:8000` |
| `IA_INTERNAL_KEY` | Sí | Clave interna; igual a `INTERNAL_API_KEY` del microservicio |
| `CLOUDINARY_CLOUD_NAME` | Sí | Nombre de la nube de Cloudinary |
| `CLOUDINARY_API_KEY` | Sí | API key de Cloudinary |
| `CLOUDINARY_API_SECRET` | Sí | API secret de Cloudinary. Solo en el servidor |
| `CLOUDINARY_RECEIPTS_FOLDER` | No | Carpeta de los comprobantes (`vria/transfers` por defecto) |
| `NOTIFICATIONS_ZONE` | No | Zona horaria de las notificaciones (`America/Bogota`) |

La aplicación no arranca si falta una obligatoria.

## Cambios de base de datos

Las tablas y columnas nuevas las crea Hibernate (`ddl-auto: update`). Los cambios de tipo en columnas existentes no, y se aplican con los scripts de `db/`.

En una base de datos creada antes de este cambio, con la aplicación detenida y una copia de seguridad hecha:

```bash
psql -d <base_de_datos> -v ON_ERROR_STOP=1 -f db/001_transfers_amount_numeric.sql
```

Las transferencias anteriores quedan como `PENDIENTE_CONCILIACION`, origen `WEB` y moneda `COP`; su referencia, usuario y fecha de registro quedan vacíos, así que no participan en la detección de duplicados.

## Ejecutar el proyecto

```bash
mvn clean spring-boot:run
```

La API queda disponible en `http://localhost:8080`. Las tablas se crean automáticamente al arrancar.

Para generar el empaquetado:

```bash
mvn clean package
```

Esto deja el ejecutable en `target/vria-backend.jar`.

## Frontend

El backend acepta peticiones con credenciales desde cualquier puerto de `localhost`, pensado para el frontend en Angular durante el desarrollo. Para desplegar en otro ambiente hay que agregar el dominio real del frontend en la configuración de CORS.
