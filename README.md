<p align="center">
  <img src="docs/banner.svg" alt="NEXO - Inventario y ventas para varios negocios" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-Java-0d1210?style=flat-square&logo=android&logoColor=3ecf8e" alt="Android (Java)">
  <img src="https://img.shields.io/badge/Web-PHP%20·%20JS%20vanilla-0d1210?style=flat-square&logo=php&logoColor=3ecf8e" alt="Web PHP y JavaScript">
  <img src="https://img.shields.io/badge/Supabase-0d1210?style=flat-square&logo=supabase&logoColor=3ecf8e" alt="Supabase">
  <img src="https://img.shields.io/badge/PostgreSQL%20·%20RLS-0d1210?style=flat-square&logo=postgresql&logoColor=3ecf8e" alt="PostgreSQL con RLS">
  <img src="https://img.shields.io/badge/Versi%C3%B3n-2.0-3ecf8e?style=flat-square&labelColor=0d1210" alt="Versión 2.0">
  <a href="LICENSE"><img src="https://img.shields.io/badge/Licencia-AGPL--3.0-3ecf8e?style=flat-square&labelColor=0d1210" alt="Licencia AGPL-3.0"></a>
</p>

---

> **Este repositorio es el código fuente, sin conexión a ningún servicio en funcionamiento.** Las claves y la URL de Supabase están como marcadores (`TU-PROYECTO`, `TU_CLAVE_PUBLISHABLE`): para ejecutar NEXO debes crear **tu propio proyecto de Supabase** y seguir la sección [Instalación](#instalación). No incluye datos, usuarios ni el APK de ninguna instalación real.

## Sobre el proyecto

**NEXO** es un sistema de **inventario, ventas y caja** para negocios pequeños (bodegas, boticas, ropa, cafés…), disponible como **app Android** y como **web**, ambas sobre **la misma base de datos Supabase**. Cada persona se registra y **crea su negocio** (que aprueba el administrador de la plataforma) o **se une a uno con un código**; cada negocio ve únicamente sus propios datos.

El administrador de la plataforma gestiona negocios y usuarios, publica anuncios y versiones de la app, y ve **cifras generales centralizadas** (conteos y tendencias), **nunca los montos, ganancias ni el inventario de cada negocio**.

### Qué resuelve

| Antes | Con NEXO |
|---|---|
| Libreta o Excel para el stock | Inventario con categorías, costo, precio, stock mínimo y alertas de reposición |
| No saber cuánto se vendió hoy | Resumen con ventas del día y del mes, gráfico de 7 días y más vendidos |
| Cuadrar el efectivo al final del día | Caja por turno: se abre con un monto inicial, se cierra contando y muestra la diferencia |
| Un solo usuario compartido | Roles de administrador y vendedor, con aprobación de cada integrante |
| Un sistema por cada tienda | Varios negocios en una sola plataforma, aislados entre sí |
| Cuentas de administrador expuestas a una clave robada | Verificación en dos pasos (Authenticator) obligatoria para administradores |

---

## Capturas

> Las capturas usan **datos ficticios** generados para la documentación (negocios, personas y cifras inventados).

### Web

<table>
  <tr>
    <td width="50%"><b>Resumen de un negocio</b><br><img src="docs/capturas/negocio-resumen-claro.png" alt="Resumen de un negocio"></td>
    <td width="50%"><b>Resumen (modo oscuro)</b><br><img src="docs/capturas/negocio-resumen-oscuro.png" alt="Resumen de un negocio en modo oscuro"></td>
  </tr>
  <tr>
    <td><b>Vender</b><br><img src="docs/capturas/negocio-vender-claro.png" alt="Pantalla de venta con productos y caja abierta"></td>
    <td><b>Inventario</b><br><img src="docs/capturas/negocio-inventario-claro.png" alt="Inventario de productos"></td>
  </tr>
  <tr>
    <td><b>Ventas del periodo</b><br><img src="docs/capturas/negocio-ventas-claro.png" alt="Listado de ventas"></td>
    <td><b>Caja y cierres</b><br><img src="docs/capturas/negocio-caja-claro.png" alt="Caja abierta y cierres anteriores"></td>
  </tr>
  <tr>
    <td><b>Acceso (claro)</b><br><img src="docs/capturas/acceso-claro.png" alt="Pantalla de acceso en modo claro"></td>
    <td><b>Acceso (oscuro)</b><br><img src="docs/capturas/acceso-oscuro.png" alt="Pantalla de acceso en modo oscuro"></td>
  </tr>
</table>

### Panel del administrador de la plataforma

<p align="center"><img src="docs/capturas/plataforma-resumen-completo-claro.png" alt="Panel general de la plataforma con gráficos" width="85%"></p>

<table>
  <tr>
    <td width="50%"><b>Negocios (aprobación y estado)</b><br><img src="docs/capturas/plataforma-negocios-claro.png" alt="Gestión de negocios"></td>
    <td width="50%"><b>Usuarios (editar e invalidar acceso)</b><br><img src="docs/capturas/plataforma-usuarios-claro.png" alt="Gestión de usuarios"></td>
  </tr>
</table>

### En el teléfono

<table>
  <tr>
    <td width="33%"><b>Resumen</b><br><img src="docs/capturas/movil-resumen.png" alt="Resumen en móvil"></td>
    <td width="33%"><b>Vender</b><br><img src="docs/capturas/movil-vender.png" alt="Venta en móvil"></td>
    <td width="33%"><b>Plataforma (oscuro)</b><br><img src="docs/capturas/movil-plataforma.png" alt="Panel de plataforma en móvil"></td>
  </tr>
</table>

---

## Funcionalidades

- **Varios negocios, un solo sistema:** cada negocio tiene su nombre, rubro y **código de invitación**. Los datos están aislados por negocio en la base de datos (RLS), no solo en la pantalla.
- **Alta de negocio:** quien crea un negocio queda como su administrador; el negocio queda *pendiente* hasta que lo aprueba el administrador de la plataforma. También puede **suspenderse o rechazarse**.
- **Unirse con código:** el vendedor pide entrar con el código y el administrador del negocio lo **aprueba o rechaza**.
- **Vender:** catálogo con búsqueda y categorías, carrito, métodos de pago (efectivo, tarjeta, Yape, Plin, transferencia) y descuento automático de stock. **Solo se vende con la caja abierta.**
- **Inventario:** productos con costo, precio y stock mínimo; reposición de stock con historial de movimientos; categorías. La edición es solo del administrador del negocio.
- **Ventas:** historial por periodo con el detalle de cada una y **anulación con motivo** (devuelve el stock).
- **Caja:** apertura con monto inicial, resumen del turno, cierre con efectivo contado y diferencia (cuadra / faltan / sobran).
- **Gastos y movimientos** de inventario.
- **Resumen del negocio:** ventas de hoy y del mes, productos activos, stock bajo, valor del inventario, ventas de 7 días y más vendidos.
- **Novedades (campana):** anuncios del administrador de la plataforma y aviso de **nueva versión de la app** con enlace de descarga.
- **Respaldo y exportación** de datos desde la app Android.
- **Modo claro y oscuro**, y diseño plano y minimalista, adaptable a móvil.

### Roles

| Permiso | Plataforma | Admin. de negocio | Vendedor |
|---|:---:|:---:|:---:|
| Aprobar, suspender o rechazar negocios | ✔ | — | — |
| Ver y editar negocios y usuarios (nombres, roles, rubro) | ✔ | — | — |
| Invalidar o restablecer el acceso de un usuario | ✔ | — | — |
| Publicar anuncios y versiones de la app | ✔ | — | — |
| Ver cifras generales y gráficos de toda la plataforma | ✔ (solo conteos) | — | — |
| Ver ventas, montos e inventario de un negocio | — | ✔ (el suyo) | ventas propias |
| Gestionar productos, categorías y reposición | — | ✔ | — |
| Aprobar integrantes y regenerar el código | — | ✔ | — |
| Anular ventas | — | ✔ | — |
| Abrir/cerrar caja y vender | — | ✔ | ✔ |
| **Verificación en dos pasos (Authenticator)** | obligatoria | obligatoria | no (solo contraseña) |

### Panel de la plataforma

| Pestaña | Qué permite |
|---|---|
| **Resumen** | Usuarios registrados, vendedores, administradores, ventas de hoy y totales, negocios por estado y por rubro; gráficos de **ventas por día (14 días, todas las tiendas)** y **usuarios nuevos por día**; tiendas con más ventas hoy |
| **Negocios** | Filtrar por estado y rubro, buscar, **aprobar / rechazar / suspender**, ver el detalle (miembros y conteos) y editar nombre y rubro |
| **Usuarios** | Lista de los administradores que crearon un negocio. Tocar uno abre **el detalle de su negocio** (equipo y conteos). Permite **editar nombre y rol** e **invalidar / restablecer el acceso** |
| **Novedades** | Publicar anuncios y registrar una nueva **versión de la app** (sube el APK a Storage) |

**Privacidad:** el administrador de la plataforma ve conteos y tendencias, **no** ventas, montos, ganancias ni inventario de los negocios. Se aplica en las funciones SQL (`security definer`), no solo en la interfaz. La cuenta del administrador de la plataforma no puede invalidarse desde la lista.

---

## Cómo funciona el acceso

```
Ingresar ─► ¿administrador o plataforma? ── sí ─► código del Authenticator (TOTP) ─┐
                │ no                                                               │
                └──────────────────────────────────────────────────────────────────┤
                                                                                   ▼
                              ¿tiene negocio? ── no ─► Crear negocio  |  Unirse con código
                                    │ sí                      │ (espera aprobación)
                                    ▼                          ▼
                       ¿negocio aprobado y usuario activo? ─ sí ─► Aplicación
```

La verificación en dos pasos se **exige en la base de datos** (la política comprueba el nivel de sesión `aal2`), no solo en la app.

---

## Arquitectura

```
┌──────────────────────┐        ┌──────────────────────┐
│   App Android        │        │   Web (PHP + JS)     │
│   Java · Retrofit    │        │   index.php + app.js │
└──────────┬───────────┘        └──────────┬───────────┘
           │        HTTPS · REST / RPC / Auth          │
           └──────────────────┬────────────────────────┘
                              ▼
                 ┌─────────────────────────┐
                 │  Supabase               │
                 │  Postgres + RLS         │
                 │  Auth (+ TOTP MFA)      │
                 │  Storage (bucket `apk`) │
                 └─────────────────────────┘
```

| Capa | Tecnología |
|---|---|
| App | Android (Java), `minSdk 24`, Material 3, Retrofit; interfaz armada con vistas propias (`Vw`, `PanelFragment`) |
| Web | PHP mínimo (cabeceras y CSP con *nonce*) + un solo `app.js` en JavaScript puro y `style.css` |
| Datos | PostgreSQL de Supabase con RLS y funciones `security definer` |
| Auth | Supabase Auth con TOTP |
| Archivos | Supabase Storage (bucket público `apk`, escritura solo de la plataforma) |

### Estructura del repositorio

```
app/                         Proyecto Android (com.nexo.app)
  src/main/java/com/nexo/app/
    AccesoActivity           Compuerta: 2FA, crear/unirse a negocio, espera de aprobación
    DashboardActivity        Navegación principal (negocio o plataforma)
    ui/                      Pestañas (Dashboard, Pos, Inventario, Ventas, Caja, Plat*)
    api/ · config/ · util/   Retrofit, sesión y constantes, ayudantes de interfaz
web-nexo/                    Web lista para subir a un hosting con PHP
  index.php · config.php     Página, CSP y configuración pública
  assets/css · assets/js     Estilos y lógica
database/                    Scripts SQL (ver abajo)
docs/                        Banner, capturas y nota de licencia
LICENSE                      GNU AGPL v3.0
```

### Base de datos (`database/`)

Pégalos en el editor SQL de Supabase **en este orden** (esquema, A, B, C, D, D2, E, F):

| Archivo | Contenido |
|---|---|
| `nexo_schema.sql` | Esquema base: perfiles y roles, ventas y su detalle, RLS por rol, registro atómico de ventas y resumen del dashboard |
| `nexo_bloque_a.sql` | Trazabilidad de inventario: historial de movimientos, reponer stock, alertas de stock bajo y anular venta |
| `nexo_bloque_b.sql` | Costos por producto, gastos y ganancia |
| `nexo_bloque_c.sql` | Gráfico de 7 días con unidades vendidas por día |
| `nexo_bloque_d.sql` | Multi-negocio, 2FA para administradores (aal2), caja por turno, panel de plataforma, anuncios, control de versiones y auditoría |
| `nexo_bloque_d2_storage.sql` | Bucket `apk` de Supabase Storage (ejecutar después de D) |
| `nexo_bloque_e.sql` | Detalle de negocios y edición de usuarios/negocios por la plataforma (sin dinero) |
| `nexo_bloque_f.sql` | `admin_resumen_plataforma()`: cifras y series de 14 días del panel centralizado |
| `nexo_bloque_d.sql` | **Multi-negocio**: negocios, códigos, aprobaciones, cajas, anuncios y versiones, `aal2()`, `mi_negocio()`, `es_superadmin()`, funciones `admin_*` y RLS por negocio |
| `nexo_bloque_d2_storage.sql` | Bucket público `apk` con escritura solo para la plataforma |
| `nexo_bloque_f.sql` | `admin_resumen_plataforma()` ampliada con los datos de los gráficos (solo conteos) |

> `nexo_bloque_e.sql` es solo un marcador: las funciones de detalle y edición de negocios y usuarios (`admin_detalle_negocio`, `admin_editar_negocio`, `admin_editar_usuario`, `admin_listar_usuarios`) se aplicaron directamente en Supabase.

Ajustes de Auth necesarios: **Multi-Factor (TOTP) habilitado** en *Authentication › Multi-Factor* y, para el correo de confirmación y recuperación, la *Site URL* y *Redirect URLs* apuntando a la web.

### Seguridad

- Aislamiento por negocio con **RLS** en todas las tablas; la plataforma no accede a ventas ni inventario de los negocios.
- **2FA (TOTP)** exigida en la base para administradores y para la plataforma.
- **CSP con *nonce*** (solo se ejecuta el JS propio y la conexión a Supabase), `X-Frame-Options`, `Permissions-Policy` y HSTS.
- La clave `publishable` de `config.php` es **pública por diseño**. **Nunca** pongas la clave `secret`/`service_role` en la web ni en la app.
- `.htaccess` bloquea el acceso directo a `config.php`.

---

## Instalación: conecta tu propia base de Supabase

Este repositorio **no trae ninguna conexión a un servicio real**: la URL y la clave de Supabase están como marcadores. Para probar NEXO crea tu propio proyecto (el plan gratuito basta) y sigue estos pasos.

### Requisitos

- Una cuenta en [Supabase](https://supabase.com) (gratuita).
- Para la web: cualquier hosting con **PHP 7.4+** y HTTPS (o `php -S localhost:8000` para probar en local).
- Para la app: **Android Studio** (o JDK 17 + Gradle) y un teléfono o emulador con Android 7.0+.

### Paso 1. Crear tu proyecto de Supabase

1. En supabase.com crea un proyecto nuevo y espera a que termine de iniciarse.
2. Ve a **Project Settings › API** y copia dos valores:
   - **Project URL** (algo como `https://abcdefgh.supabase.co`).
   - **Publishable key** (o *anon key*). Es pública por diseño: la seguridad la dan las políticas RLS.
3. **No copies jamás** la clave `secret` / `service_role` a la web ni a la app.

### Paso 2. Crear las tablas y funciones

En **SQL Editor** de tu proyecto ejecuta los archivos de `database/` **uno por uno y en este orden**: `nexo_schema.sql`, `nexo_bloque_a.sql`, `nexo_bloque_b.sql`, `nexo_bloque_c.sql`, `nexo_bloque_d.sql`, `nexo_bloque_d2_storage.sql`, `nexo_bloque_e.sql`, `nexo_bloque_f.sql`. Si alguno falla, corrige antes de seguir con el siguiente.

Luego, en **Authentication**:

- Activa **Multi-Factor › TOTP** (la verificación en dos pasos de los administradores).
- En **URL Configuration** pon la dirección donde servirás la web como *Site URL* (en local: `http://localhost:8000`).

### Paso 3. Conectar la web

1. Abre `web-nexo/config.php` y reemplaza los marcadores:

```php
'url' => 'https://TU-PROYECTO.supabase.co/',   // tu Project URL
'key' => 'TU_CLAVE_PUBLISHABLE',               // tu publishable / anon key
```

2. Pruébala en local: `cd web-nexo && php -S localhost:8000` y abre <http://localhost:8000>.
3. O sube **todo** el contenido de `web-nexo/` (incluido `.htaccess`) a la carpeta pública de tu hosting. Más detalles en [`web-nexo/LEEME.txt`](web-nexo/LEEME.txt).

### Paso 4. Conectar la app Android

1. Abre `app/src/main/java/com/nexo/app/config/Constants.java` y cambia:

```java
public static final String SUPABASE_URL = "https://TU-PROYECTO.supabase.co/";
public static final String SUPABASE_ANON_KEY = "TU_CLAVE_PUBLISHABLE";
```

2. Compila e instala:

```powershell
./gradlew.bat assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

### Paso 5. Crear al administrador de la plataforma

1. Regístrate en la web o en la app con tu correo.
2. En el **SQL Editor** de Supabase ejecuta (con tu correo):

```sql
update public.perfiles set es_superadmin = true where email = 'tu-correo@ejemplo.com';
```

3. Vuelve a entrar: como administrador de la plataforma se te pedirá configurar el código del Authenticator (2FA). Desde ahí puedes aprobar los negocios que se creen.

### Comprobar que todo funciona

Crea un negocio con otra cuenta, apruébalo desde la plataforma, abre una caja, registra una venta y cierra la caja. Si algo falla, revisa la consola del navegador (web) o Logcat (app): lo más común es una URL o clave mal copiada, o un script SQL que no se ejecutó.

---

## Estado del proyecto

- La app compila (`versionName 2.0`) y la web funciona con un proyecto de Supabase propio.
- **Pendiente de comprobar de punta a punta con cuentas reales:** el alta de la verificación en dos pasos, el flujo completo de aprobación de un negocio nuevo y el uso de la app instalada en un teléfono.
- Las capturas de este README se generaron con datos ficticios; no corresponden a negocios reales.
- Este repositorio es una **copia pública y limpia** (sin historial) del proyecto; no contiene claves, datos ni la instalación en producción.

## Hoja de ruta

- [ ] Probar en un teléfono real el ciclo completo (registro → negocio → aprobación → venta → cierre de caja).
- [ ] Gráficos del panel de plataforma verificados en la app Android instalada.
- [ ] Correo propio (SMTP) para confirmaciones: el de prueba de Supabase tiene un límite bajo.
- [ ] Reportes por rango de fechas y exportación a Excel desde la web.

## Licencia

NEXO es software libre bajo la **GNU Affero General Public License v3.0** (`AGPL-3.0-only`); el texto completo está en [`LICENSE`](LICENSE).

- Puedes usar, estudiar, modificar y compartir el código, también con fines comerciales.
- Si distribuyes una versión modificada **o la ofreces como servicio en línea**, debes publicar su código fuente completo bajo la misma licencia.
- Más detalles en [`docs/licencia.md`](docs/licencia.md).
- Dependencias de terceros (Supabase, Retrofit, Gson, AndroidX) conservan sus propias licencias permisivas.
