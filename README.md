# GAMS Finanzas — Backend

API REST de **GAMS Finanzas**, una aplicación de finanzas personales para jóvenes y universitarios que
no llevan el control de sus gastos. Proyecto del curso **Desarrollo Full Stack** (UTP).

Frontend (Angular): <https://github.com/DiegoPorrasZela/GAMS-Finanzas>

## Tecnologías

- Java 21 y Spring Boot 4.1 (Web MVC, Data JPA, Validation)
- Spring Security con tokens JWT (HMAC-SHA256) y contraseñas con BCrypt
- PostgreSQL (Neon en la nube) con migraciones Flyway
- Maven (incluye `mvnw`, no hace falta instalarlo)

## Arquitectura

```mermaid
flowchart LR
    U["Navegador"] --> F["Frontend Angular<br/>(Vercel)"]
    F -- "HTTPS + token JWT" --> B["API REST Spring Boot<br/>(Render)"]
    F -- "HTTPS" --> X["API Frankfurter<br/>(tipo de cambio)"]
    B -- "JDBC + SSL" --> D[("PostgreSQL<br/>(Neon)")]
```

El backend sigue una **arquitectura en capas**: cada capa solo conoce a la de abajo.

```mermaid
flowchart TB
    P["Petición HTTP"] --> S["Filtros de seguridad<br/>(CORS, validación del JWT, reglas por rol)"]
    S --> C["controller<br/>recibe y valida, responde DTOs"]
    C --> SV["service<br/>reglas de negocio y transacciones"]
    SV --> R["repository<br/>Spring Data JPA"]
    R --> DB[("PostgreSQL")]
    C -.->|si algo falla| E["ManejadorGlobalErrores<br/>respuesta ProblemDetail"]
```

```
controller/   Endpoints REST: reciben y validan la petición, devuelven DTOs
service/      Lógica y reglas de negocio, transacciones
repository/   Acceso a datos con Spring Data JPA
entity/       Tablas de la base de datos mapeadas con JPA
dto/          Objetos que entran y salen del API (nunca se expone una entidad)
exception/    Errores del negocio y su conversión a respuestas JSON (ProblemDetail)
config/       Seguridad (JWT, roles, CORS) y datos iniciales
```

## Seguridad

- **Autenticación:** se inicia sesión con el **nombre de usuario** (también se acepta el correo, por si alguien
  no recuerda su usuario). `POST /api/auth/login` (o `/registro`) devuelve un **token JWT** firmado que dura 8 horas.
  El cliente lo envía en cada petición con el header `Authorization: Bearer <token>`. El servidor no guarda
  sesiones (stateless): la sesión es el token, y cerrar sesión es descartarlo.
- **Autorización por permisos (RBAC):** cada usuario tiene un rol, y cada rol tiene un conjunto de permisos
  (tablas `rol`, `permiso` y `rol_permiso`). Los permisos del rol viajan dentro del token y `SecurityConfig`
  decide con ellos qué ruta se puede usar. El administrador elige qué permisos tiene cada rol desde la app.

  | Permiso | ADMIN | USUARIO | ANALISTA |
  |---|:-:|:-:|:-:|
  | `FINANZAS_PROPIAS`: sus movimientos, presupuesto, metas y ahorros | ✓ | ✓ | |
  | `PERFIL_PROPIO`: ver y editar su perfil | ✓ | ✓ | ✓ |
  | `CATEGORIAS_GESTIONAR` | ✓ | | |
  | `USUARIOS_GESTIONAR`: cuentas (desactivar, desbloquear, eliminar, cambiar rol) | ✓ (fijo) | | |
  | `ROLES_GESTIONAR`: qué permisos tiene cada rol | ✓ (fijo) | | |
  | `REPORTES_VER`: reportes agregados del negocio | ✓ | | ✓ |

  Al ADMIN no se le pueden quitar los dos permisos "fijos" (nadie podría volver a administrar la app). Los
  cambios de permisos se aplican cuando esos usuarios vuelven a iniciar sesión; si a alguien le cambian el rol,
  su sesión abierta se cierra para que entre con el nuevo.
- **Autorización por dueño:** el id del usuario sale del token, nunca del cuerpo de la petición. Un movimiento
  de otro usuario responde `404`, como si no existiera.
- **Bloqueo de cuenta:** con 5 contraseñas equivocadas seguidas, la cuenta se bloquea 15 minutos (se rechaza
  sin mirar la contraseña, para que nadie pueda seguir probando). El administrador puede desbloquearla antes.
  La cuenta demo no se bloquea: es pública y cualquiera podría bloquearla a propósito.
- **Cuentas desactivadas:** el administrador desactiva en vez de borrar. Una cuenta desactivada no puede iniciar
  sesión y su token deja de servir al instante; sus datos se conservan y se puede reactivar.
- **Historial:** cada intento de inicio de sesión queda en `registro_acceso` (sin guardar la IP), y cada día de
  uso en `actividad_diaria`.
- **Privacidad (Ley N.° 29733):** para crear una cuenta hay que aceptar la política de privacidad; se guarda qué
  versión se aceptó y cuándo (`usuario.version_politica` y `fecha_aceptacion_politica`). A las cuentas creadas
  antes, el frontend se la pide una vez al entrar. Si la política cambia, se sube la versión
  (`PoliticaPrivacidad.VERSION`) y todos la aceptan de nuevo. Cada persona puede **descargar todos sus datos**
  en un JSON (sin la contraseña ni su hash) y **eliminar su cuenta** confirmando con su contraseña (5 intentos
  equivocados → 15 minutos de espera). La cuenta demo y los administradores no pueden eliminarse a sí mismos.
- **Recuperar la contraseña:** `POST /api/auth/recuperar` con el usuario o el correo responde **siempre** `204`,
  exista o no la cuenta (así nadie averigua quién está registrado), y el correo se envía en segundo plano para que
  la respuesta tampoco tarde más. Si la cuenta existe, le llega un enlace de **un solo uso que vence en
  30 minutos**: el código es de 256 bits al azar y en la base solo se guarda su huella SHA-256
  (`usuario.token_recuperacion`). Al usarlo se borra, se quitan el bloqueo y los intentos fallidos, y un enlace
  nuevo anula al anterior. Límites: 5 pedidos por IP cada 15 minutos y 3 correos por cuenta cada hora. A la cuenta
  demo no se le envía nada.
- **Cambiar la contraseña cierra las sesiones abiertas:** al cambiarla (en Mi perfil o con el enlace del correo) se
  guarda `usuario.sesiones_validas_desde`, y el validador del token rechaza los emitidos antes de ese momento: si
  alguien había robado una sesión, la pierde al instante. Quien hizo el cambio recibe una sesión nueva, y llega un
  correo de aviso ("si no fuiste tú, recupera tu cuenta"), que se envía solo si el cambio se guardó.
- **La cuenta demo está protegida:** la comparten todos los visitantes, así que no se bloquea, no se elimina y no se
  le puede cambiar el usuario ni la contraseña (`409`).
- Las contraseñas se guardan con **BCrypt**. Un token alterado (por ejemplo, cambiando el rol) se rechaza
  porque su firma deja de ser válida.
- Ningún secreto está en el repositorio: la conexión a la base de datos, la clave de los tokens y la
  contraseña del administrador llegan por variables de entorno.

## Reglas de negocio

### Flujo del dinero

```mermaid
flowchart LR
    I["Ingresos<br/>(sueldo, saldo inicial…)"] --> S["Saldo<br/>disponible para gastar"]
    S -- "Gastos" --> G["Consumo"]
    S -- "Ahorro<br/>(manual o automático)" --> A["Ahorros"]
    A -- "Retiro de ahorros" --> S
    A -- "Aportes" --> M["Metas<br/>(Laptop, Viaje…)"]
```

- El **ahorro** sale del saldo y se ve en Movimientos, pero **no cuenta como gasto**: no afecta el presupuesto
  ni el gráfico por categoría; cuenta como "ahorro del mes".
- El **saldo inicial** y los **retiros de ahorros** entran al saldo, pero no son ingresos ganados en el mes.

| Regla | Dónde se valida | Por qué |
|---|---|---|
| Un usuario solo ve y modifica sus propios datos | Servicios (el id sale del token) | Privacidad: lo ajeno responde 404 |
| Los movimientos y aportes no pueden tener fecha futura (sí pasada) | DTO (`@PastOrPresent`) y front | Se puede registrar un gasto olvidado, pero no inventar uno que no ocurrió |
| La fecha límite de una meta no puede estar en el pasado | DTO (`@FutureOrPresent`) y front | Una meta es un objetivo a futuro |
| Los aportes a metas salen de los ahorros libres (separado − retirado − aportado): no se puede aportar más | `MetaAhorroService` y front | No se puede guardar para una meta dinero que no se separó |
| Una meta no recibe más de lo que le falta, y su objetivo no puede bajar de lo ya ahorrado | `MetaAhorroService` y front | Una meta cumplida está cumplida: no tiene sentido pasar del 100 % |
| No se puede retirar de los ahorros más de lo libre (lo que está en metas no se retira) | `MovimientoService` y front | Primero se quita el aporte de la meta |
| Los ahorros nunca quedan en negativo: borrar o rebajar un ahorro cuyo dinero ya está en una meta se rechaza | `AhorroService` (se valida después del cambio y la transacción se deshace) | El dinero de las metas tiene que haber salido de algún ahorro |
| Separar a ahorros más de lo que hay en el saldo se avisa, no se bloquea | Front | Igual que un gasto: la app registra la realidad |
| Los retiros de ahorros no pueden ser automáticos | `RecurrenteService` | Retirar es una decisión puntual (una emergencia) |
| Un gasto que deja el saldo en negativo **se avisa, no se bloquea** | Front (confirmación) e Inicio (alerta) | La app registra la realidad: si el gasto ocurrió (ej. con tarjeta), bloquearlo haría perder el control |
| El saldo inicial (dinero con el que se empieza) se registra **una sola vez** por usuario y no puede ser automático; si cambia, se edita | `MovimientoService`, `RecurrenteService` y front | Es un punto de partida, no un ingreso que se repite |
| "Saldo inicial", "Ahorro" y "Retiro de ahorros" son categorías del sistema: no se pueden renombrar, eliminar ni duplicar | `CategoriaService` | Si el admin las cambiara, las reglas de saldo inicial y ahorros dejarían de funcionar |
| Los automáticos (diarios, semanales, quincenales o mensuales) se registran al llegar su fecha, sin duplicarse | `RecurrenteService` (bloqueo `FOR UPDATE`) | Dos peticiones a la vez no pueden registrar la misma fecha dos veces |
| Meses de distinto largo: si el día elegido no existe (29, 30, 31) se usa el último día del mes y el mes siguiente vuelve al día elegido; el día 31 es "último día del mes" y la quincena es el 15 y el último día | `MovimientoRecurrente` (probado con `MovimientoRecurrenteTest`) | Un sueldo de fin de mes debe llegar el 28, 29, 30 o 31 según el mes |
| Un automático se puede programar a futuro: su primer registro es la primera fecha del calendario desde el día indicado | `MovimientoRecurrente` | Ej. creado el 9 con pago el 15, el primero llega el 15 |
| Al reanudar un automático no se registran los meses en pausa | `MovimientoRecurrente.reanudar()` | Pausar significa que esos meses no hubo ese ingreso o gasto |
| No se puede borrar ni cambiar de tipo una categoría con movimientos; en su lugar se **desactiva** | `CategoriaService` | Cambiaría el historial de los usuarios |
| Una categoría inactiva no se ofrece para movimientos ni automáticos nuevos; los que ya la usan la conservan y se pueden editar | `CategoriaService.buscarParaUsar` y front | Retirar una categoría sin tocar el historial |
| El presupuesto avisa si límite + ahorro supera los ingresos del mes | Front | Ayuda a planificar algo que sí se puede cumplir |
| Un pago en dólares o euros guarda el monto en soles **y** el monto y la moneda originales (los dos o ninguno); solo USD y EUR | `MovimientoRequest`, `MovimientoService` y restricciones `CHECK` en la base | Se ve "US$ 10.00" tal como se pagó, pero todos los totales siguen en soles |
| El saldo inicial y los ahorros se registran siempre en soles | `MovimientoService` | Son movimientos internos del dinero del usuario |
| Cada categoría tiene un ícono y un color de una lista fija (si no se indican: etiqueta gris; al editar sin indicarlos se conservan) | `CategoriaRequest` (`@Pattern` con `Categoria.ICONOS` y `Categoria.COLORES`) | El frontend sabe dibujar solo esos íconos y colores |
| No se puede borrar ni cambiar de tipo una categoría usada por un automático (aunque aún no tenga movimientos) | `CategoriaService` | El automático cambiaría de gasto a ingreso sin aviso |
| Máximo 5 contraseñas equivocadas por correo e IP cada 15 minutos, y 20 cuentas nuevas por IP cada hora (responde `429`) | `LimiteIntentos` y `AuthService` | Frena a quien intenta adivinar contraseñas o crear cuentas en masa |
| El token de una cuenta eliminada o desactivada deja de servir al instante | `JwtConfig` (validador del token) | Sin esto seguiría entrando hasta que el token venza (8 horas) |
| 5 contraseñas equivocadas seguidas bloquean la cuenta 15 minutos (`423`); la demo no se bloquea | `Usuario` y `AuthService` (probado con `UsuarioBloqueoTest`) | Frena a quien intenta adivinar la contraseña de una cuenta concreta |
| Una cuenta desactivada no puede entrar (`403`), pero solo se le dice a quien escribe la contraseña correcta | `AuthService` | No revelar a cualquiera qué cuentas existen |
| El administrador no puede desactivarse ni eliminarse a sí mismo | `UsuarioService` | Evita quedarse sin administrador |
| "Hoy" se calcula con la hora de Perú (`America/Lima`) | `GamsFinanzasApplication` | El servidor en la nube usa UTC |

### Reportes del negocio

Panel para el ADMIN y el ANALISTA (permiso `REPORTES_VER`), con un período en meses (`?desde=2026-06&hasta=2026-11`;
sin él, los últimos 6 meses; máximo 24).

| Reporte | Qué muestra |
|---|---|
| Usuarios | Cuentas, cuentas nuevas y usuarios activos por mes; embudo de activación (crear cuenta → registrar un movimiento → usar la app 2 días o más → crear un presupuesto o una meta); uso de cada función; retención por mes de registro (qué porcentaje volvió 1, 2 y 3 meses después) |
| Dinero | Ingresos, gastos y tasa de ahorro; gasto mensual por persona; ingresos y gastos por mes; gasto por categoría; cuántas personas hay en cada nivel de ahorro; presupuestos y metas cumplidos; gasto por día de la semana; pagos en dólares o euros |
| Perfil | Gasto mensual por persona y tasa de ahorro por región, sexo y rango de edad; qué porcentaje completó cada dato opcional del perfil |

Reglas de privacidad (las decide el backend, no el frontend):

- **Quiénes cuentan:** solo cuentas con rol USUARIO que **aceptaron la política de privacidad**. No cuentan el
  ADMIN ni el ANALISTA (no usan la app como clientes) ni la cuenta demo (sus datos son de ejemplo).
- **Nunca una fila por persona:** las consultas de `ReporteRepository` pueden traer datos por persona, pero
  `ReporteService` los suma y solo responde con totales, promedios y porcentajes.
- **Mínimo 5 personas (`Anonimato`, probado con `AnonimatoTest`):** todo dato de dinero, ahorro o perfil se
  calcula sobre grupos de al menos 5 personas. Los grupos más pequeños se juntan en "Otros"; si "Otros" queda con
  menos de 5, se le suma el grupo visible más pequeño (si no, restando del total se podría deducir lo de esas
  pocas personas). Con menos de 5 personas en total, el reporte no muestra nada.
- **Qué es "activo":** usó la app ese mes (entró o registró un movimiento con fecha de ese mes). Ingresos y gastos
  se cuentan como en la app: el saldo inicial y los retiros de ahorros no son ingresos, y separar para ahorrar
  no es un gasto.

## Patrones de diseño

| Patrón | Dónde se usa | Para qué |
|---|---|---|
| Arquitectura en capas (MVC) | `controller` → `service` → `repository` | Cada capa tiene una sola responsabilidad |
| Repository | `repository/*Repository` (Spring Data JPA) | Acceder a los datos sin escribir SQL en la lógica |
| DTO | `dto/*Request`, `dto/*Response` | No exponer las entidades ni la contraseña; validar la entrada |
| Factory Method | `MovimientoResponse.desde(...)`, `UsuarioResponse.desde(...)` | Crear un DTO a partir de una entidad en un solo lugar |
| Builder | `JwtClaimsSet.builder()` en `JwtService` | Armar el token dato por dato |
| Inyección de dependencias / Singleton | Constructores de servicios y controladores (beans de Spring) | Bajo acoplamiento; una sola instancia de cada servicio |
| Chain of Responsibility | Cadena de filtros de `SecurityConfig` | Cada filtro (CORS, JWT, permisos) decide si la petición sigue |
| Strategy | `PasswordEncoder` (BCrypt), `JwtEncoder`/`JwtDecoder` | Cambiar el algoritmo sin tocar el código que lo usa |
| Strategy | `EnvioCorreo`: `CorreoBrevo` (producción) o `CorreoEnConsola` (local); `CorreoConfig` elige | Enviar correos de verdad o probarlos en la consola sin cambiar `RecuperacionService` |
| Template Method | `ManejadorGlobalErrores` extiende `ResponseEntityExceptionHandler` | Reutilizar el manejo de errores de Spring y cambiar solo los mensajes |

## Base de datos (3FN)

El esquema está en [`src/main/resources/db/migration`](src/main/resources/db/migration) y Flyway lo crea al iniciar.

```mermaid
erDiagram
    ROL ||--o{ USUARIO : "tiene"
    ROL ||--o{ ROL_PERMISO : "tiene"
    PERMISO ||--o{ ROL_PERMISO : "está en"
    USUARIO ||--o{ MOVIMIENTO : "registra"
    CATEGORIA ||--o{ MOVIMIENTO : "clasifica"
    USUARIO ||--o{ PRESUPUESTO_MENSUAL : "planifica"
    USUARIO ||--o{ META_AHORRO : "define"
    META_AHORRO ||--o{ APORTE : "recibe"
    USUARIO ||--o{ MOVIMIENTO_RECURRENTE : "programa"
    CATEGORIA ||--o{ MOVIMIENTO_RECURRENTE : "clasifica"
    MOVIMIENTO_RECURRENTE |o--o{ MOVIMIENTO : "genera"
    USUARIO ||--o{ REGISTRO_ACCESO : "intenta entrar"
    USUARIO ||--o{ ACTIVIDAD_DIARIA : "usa la app"
    USUARIO ||--|| DATOS_PERSONALES : "tiene"
    SEXO |o--o{ DATOS_PERSONALES : "describe"
    ESTADO_CIVIL |o--o{ DATOS_PERSONALES : "describe"
    DISTRITO |o--o{ DATOS_PERSONALES : "vive en"
    PAIS ||--o{ DEPARTAMENTO : "tiene"
    DEPARTAMENTO ||--o{ PROVINCIA : "tiene"
    PROVINCIA ||--o{ DISTRITO : "tiene"

    ROL {
        bigint id PK
        varchar nombre UK "ADMIN, USUARIO o ANALISTA"
        varchar descripcion
        varchar estado "ACTIVO o INACTIVO"
    }
    PERMISO {
        bigint id PK
        varchar nombre UK "ej. REPORTES_VER"
        varchar descripcion
        varchar estado "ACTIVO o INACTIVO"
    }
    ROL_PERMISO {
        bigint id PK
        bigint rol_id FK "único junto con permiso_id"
        bigint permiso_id FK
    }
    USUARIO {
        bigint id PK
        varchar nombre_usuario UK "para iniciar sesión"
        varchar email UK
        varchar password "hash BCrypt"
        bigint rol_id FK
        timestamptz ultimo_acceso
        int intentos_fallidos
        boolean bloqueado
        timestamptz bloqueado_hasta
        varchar token_recuperacion "hash del token"
        varchar version_politica "política de privacidad aceptada"
        timestamptz fecha_aceptacion_politica
        timestamptz sesiones_validas_desde "cambio de contraseña"
        varchar estado "ACTIVO o INACTIVO"
    }
    CATEGORIA {
        bigint id PK
        varchar nombre "único junto con tipo"
        varchar tipo "INGRESO o GASTO"
        varchar icono "ej. comida"
        varchar color "ej. naranja"
    }
    MOVIMIENTO {
        bigint id PK
        bigint usuario_id FK
        bigint categoria_id FK
        varchar descripcion
        numeric monto "mayor a 0"
        date fecha "no futura"
        bigint recurrente_id FK "opcional"
        char moneda_original "USD o EUR (opcional)"
        numeric monto_original "opcional"
    }
    MOVIMIENTO_RECURRENTE {
        bigint id PK
        bigint usuario_id FK
        bigint categoria_id FK
        varchar descripcion
        numeric monto
        varchar frecuencia "DIARIA, SEMANAL, QUINCENAL o MENSUAL"
        int dia "1 a 31 (31 = último día)"
        date proximo_cargo
        boolean activo
    }
    PRESUPUESTO_MENSUAL {
        bigint id PK
        bigint usuario_id FK "único junto con anio y mes"
        int anio
        int mes "1 a 12"
        numeric limite_gasto
        numeric ahorro_objetivo
    }
    META_AHORRO {
        bigint id PK
        bigint usuario_id FK
        varchar nombre
        numeric monto_objetivo
        date fecha_limite "opcional"
    }
    APORTE {
        bigint id PK
        bigint meta_id FK
        numeric monto
        date fecha
    }
    REGISTRO_ACCESO {
        bigint id PK
        bigint usuario_id FK
        boolean exitoso
        varchar motivo "CORRECTO, CONTRASENA_INCORRECTA..."
    }
    ACTIVIDAD_DIARIA {
        bigint id PK
        bigint usuario_id FK "único junto con fecha"
        date fecha
    }
    DATOS_PERSONALES {
        bigint id PK
        bigint usuario_id FK "único (uno por cuenta)"
        varchar nombres
        varchar apellidos "opcional"
        bigint sexo_id FK "opcional"
        bigint estado_civil_id FK "opcional"
        bigint distrito_id FK "opcional"
        date fecha_nacimiento "opcional"
    }
    SEXO {
        bigint id PK
        varchar descripcion UK
        varchar estado
    }
    ESTADO_CIVIL {
        bigint id PK
        varchar descripcion UK
        varchar estado
    }
    PAIS {
        bigint id PK
        varchar nombre
        char codigo_iso "PE"
    }
    DEPARTAMENTO {
        bigint id PK "= código INEI (Lima = 15)"
        bigint pais_id FK
        char codigo_ubigeo "2 dígitos"
        varchar nombre
    }
    PROVINCIA {
        bigint id PK "= código INEI (1501)"
        bigint departamento_id FK
        char codigo_ubigeo "4 dígitos"
        varchar nombre
    }
    DISTRITO {
        bigint id PK "= código INEI (150122)"
        bigint provincia_id FK
        char codigo_ubigeo "6 dígitos"
        varchar nombre
    }
```

| Tabla | Columnas |
|---|---|
| `rol` | id, nombre, descripcion, estado |
| `permiso` | id, nombre (único), descripcion, estado |
| `rol_permiso` | id, rol_id → rol, permiso_id → permiso; el par es único (tabla intermedia de la relación muchos a muchos) |
| `usuario` | id, nombre_usuario (único y obligatorio, para iniciar sesión), email (único), password (BCrypt), rol_id → rol, version_politica y fecha_aceptacion_politica (las dos o ninguna), sesiones_validas_desde (los tokens emitidos antes no sirven) |
| `categoria` | id, nombre, tipo (`INGRESO`/`GASTO`), icono, color; nombre + tipo es único |
| `movimiento` | id, usuario_id → usuario, categoria_id → categoria, descripcion, monto en soles (> 0), fecha, recurrente_id → movimiento_recurrente (opcional), moneda_original y monto_original (opcionales, los dos o ninguno) |
| `movimiento_recurrente` | id, usuario_id → usuario, categoria_id → categoria, descripcion, monto, frecuencia, dia, proximo_cargo, activo |
| `presupuesto_mensual` | id, usuario_id → usuario, anio, mes, limite_gasto, ahorro_objetivo; un plan por usuario y mes |
| `meta_ahorro` | id, usuario_id → usuario, nombre, monto_objetivo, fecha_limite (opcional) |
| `aporte` | id, meta_id → meta_ahorro, monto (> 0), fecha |
| `registro_acceso` | id, usuario_id → usuario, exitoso, motivo; el momento del intento es su `fecha_creacion` |
| `actividad_diaria` | id, usuario_id → usuario, fecha; un registro por usuario y día de uso |
| `datos_personales` | id, usuario_id → usuario (único), nombres, apellidos, sexo_id → sexo, estado_civil_id → estado_civil, distrito_id → distrito, fecha_nacimiento; todo opcional salvo los nombres |
| `sexo` | id, descripcion (única), estado: Femenino, Masculino, Otro, Prefiero no decir |
| `estado_civil` | id, descripcion (única), estado: Soltero(a), Casado(a), Conviviente, Divorciado(a), Viudo(a) |
| `pais` | id, nombre, codigo_iso |
| `departamento` | id, pais_id → pais, codigo_ubigeo (2 dígitos), nombre |
| `provincia` | id, departamento_id → departamento, codigo_ubigeo (4 dígitos), nombre |
| `distrito` | id, provincia_id → provincia, codigo_ubigeo (6 dígitos), nombre |

**Ubigeo:** los 25 departamentos, 196 provincias y 1,893 distritos del Perú se cargan en la migración `V14` con
los códigos del INEI (fuente: [ubigeo-peru-aumentado](https://github.com/jmcastagnetto/ubigeo-peru-aumentado),
columna `inei`). El `id` de cada lugar es su propio código (Miraflores = 150122), así cualquier registro se puede
rastrear hasta la fuente oficial. `V15` corrige las mayúsculas de dos nombres ("Villa El Salvador").

Cómo cumple cada forma normal:

- **1FN:** todos los valores son atómicos (un solo dato por columna) y cada tabla tiene clave primaria.
- **2FN:** las claves primarias son simples (`id`), así que ningún atributo depende de una parte de la clave.
- **3FN:** ningún atributo depende de otro que no sea la clave. `movimiento` no guarda el tipo (lo toma de su
  categoría) y `usuario` no guarda el nombre del rol (solo `rol_id`). Guardarlos sería una dependencia
  transitiva y podría dejar datos contradictorios.
- **Datos calculados, no guardados:** lo gastado en un mes se obtiene de `movimiento`, lo ahorrado en una
  meta es la suma de sus `aporte` y lo libre en ahorros es (separado − retirado − aportado). Guardar esos
  totales sería redundante y podrían quedar desactualizados. Por lo mismo, en un pago en dólares no se guarda la
  tasa de cambio: es `monto / monto_original`.
- **Datos personales aparte de la cuenta:** `usuario` guarda lo necesario para entrar (usuario, correo,
  contraseña, rol) y `datos_personales` lo que describe a la persona. El nombre está **solo** en
  `datos_personales` (nombres y apellidos): `usuario.nombre` existió hasta la migración `V18`, que lo quitó al
  terminar la transición, para que no hubiera dos copias que pudieran contradecirse. El sexo, el estado civil y la ubicación
  son tablas propias: así no se repite el texto en cada fila ni se escribe "Soltero" de tres formas distintas.
- **La ubicación se guarda solo con `distrito_id`:** la provincia y el departamento se obtienen subiendo por
  `distrito → provincia → departamento`. Guardarlos también sería una dependencia transitiva y podría quedar
  un distrito de Lima "dentro" de Cusco.
- **El ícono y el color** dependen solo de la categoría (no de cada movimiento): por eso viven en `categoria`
  y el movimiento los obtiene por `categoria_id`.

### Auditoría

Todas las tablas tienen tres columnas de auditoría (en el diagrama se omiten para que se lea mejor):

| Columna | Qué guarda | Quién la pone |
|---|---|---|
| `fecha_creacion` | Fecha y hora en que se creó el registro (con zona horaria) | La base (`DEFAULT now()`) |
| `fecha_actualizacion` | Fecha y hora de la última modificación | Un **trigger** en cada `UPDATE`: es correcta aunque el cambio venga de otra versión de la app o de un `UPDATE` manual |
| `usuario_registro` | Nombre de usuario de quien lo creó; `sistema` si lo creó la aplicación (datos iniciales y movimientos que generan los automáticos) | `AuditoriaListener` (lo toma del token de la sesión) |

Las tablas maestras (`rol`, `permiso`, `usuario`, `categoria`, `sexo`, `estado_civil` y las del ubigeo) tienen
además `estado` (`ACTIVO` / `INACTIVO`): un registro inactivo se conserva pero deja de usarse. Las tablas de dinero (movimientos, aportes, metas, presupuestos,
automáticos) no lo llevan: un movimiento "inactivo" obligaría a filtrarlo en cada suma del saldo, y un solo olvido
descuadraría el dinero. `usuario_registro` se guarda como texto a propósito: el dato de auditoría se conserva
aunque esa cuenta se elimine después.

## Endpoints

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| POST | `/api/auth/registro` | Público | Crear cuenta (rol USUARIO) con `nombres`, `apellidos`, `nombreUsuario`, correo, contraseña y `versionPolitica` (la política aceptada); devuelve el token |
| POST | `/api/auth/login` | Público | Iniciar sesión con `usuario` (o el correo) y `password`; devuelve el token |
| POST | `/api/auth/recuperar` | Público | `{ "usuario": "ana.torres" }` (o el correo): envía el enlace para cambiar la contraseña; siempre `204` |
| POST | `/api/auth/restablecer` | Público | `{ "token": "...", "password": "..." }`: contraseña nueva con el enlace del correo (`400` si no es válido o venció) |
| GET | `/api/auth/yo` | Con sesión | Datos del usuario de la sesión |
| GET | `/api/estado` | Público | Comprobar que el API está en línea |
| GET | `/api/movimientos` | FINANZAS_PROPIAS | Mis movimientos, del más reciente al más antiguo |
| GET | `/api/movimientos/{id}` | FINANZAS_PROPIAS | Uno de mis movimientos |
| POST | `/api/movimientos` | FINANZAS_PROPIAS | Registrar un movimiento |
| PUT | `/api/movimientos/{id}` | FINANZAS_PROPIAS | Editar uno de mis movimientos |
| DELETE | `/api/movimientos/{id}` | FINANZAS_PROPIAS | Eliminar uno de mis movimientos |
| GET | `/api/recurrentes` | FINANZAS_PROPIAS | Mis movimientos automáticos |
| POST | `/api/recurrentes` | FINANZAS_PROPIAS | Crear un automático (diario, semanal, quincenal o mensual con día elegido); registra de una vez las fechas que ya llegaron |
| PUT | `/api/recurrentes/{id}` | FINANZAS_PROPIAS | Editar, pausar o reanudar un automático |
| DELETE | `/api/recurrentes/{id}` | FINANZAS_PROPIAS | Eliminar un automático (los movimientos ya registrados se conservan) |
| GET | `/api/presupuestos` | FINANZAS_PROPIAS | Mis presupuestos mensuales |
| PUT | `/api/presupuestos/{anio}/{mes}` | FINANZAS_PROPIAS | Crear o actualizar el presupuesto de un mes |
| DELETE | `/api/presupuestos/{anio}/{mes}` | FINANZAS_PROPIAS | Eliminar el presupuesto de un mes |
| GET | `/api/metas` | FINANZAS_PROPIAS | Mis metas de ahorro con su avance (ahorrado, faltante, %) |
| POST | `/api/metas` | FINANZAS_PROPIAS | Crear una meta |
| PUT | `/api/metas/{id}` | FINANZAS_PROPIAS | Editar una de mis metas |
| DELETE | `/api/metas/{id}` | FINANZAS_PROPIAS | Eliminar una meta y sus aportes |
| POST | `/api/metas/{id}/aportes` | FINANZAS_PROPIAS | Registrar un aporte (devuelve la meta actualizada) |
| DELETE | `/api/metas/{id}/aportes/{aporteId}` | FINANZAS_PROPIAS | Eliminar un aporte |
| GET | `/api/categorias` | Con sesión | Listar categorías |
| POST | `/api/categorias` | CATEGORIAS_GESTIONAR | Crear categoría |
| PUT | `/api/categorias/{id}` | CATEGORIAS_GESTIONAR | Editar categoría (no se puede cambiar el tipo si ya tiene movimientos) |
| PUT | `/api/categorias/{id}/estado` | CATEGORIAS_GESTIONAR | Activar o desactivar una categoría: `{ "estado": "INACTIVO" }` |
| DELETE | `/api/categorias/{id}` | CATEGORIAS_GESTIONAR | Eliminar categoría (solo si no tiene movimientos ni automáticos; si no, se desactiva) |
| GET | `/api/usuarios` | USUARIOS_GESTIONAR | Una página de cuentas (las más recientes primero) con su estado, bloqueo, último acceso y si aceptó la política: `?texto=lucia&rol=USUARIO&estado=ACTIVO&pagina=0&tamano=10` (todo opcional; el texto busca en el nombre, el usuario y el correo sin importar mayúsculas ni tildes; máximo 50 por página) |
| PUT | `/api/usuarios/{id}/rol` | USUARIOS_GESTIONAR | Cambiar el rol de una cuenta: `{ "rol": "ANALISTA" }` (no el propio) |
| GET | `/api/roles` | ROLES_GESTIONAR o USUARIOS_GESTIONAR | Roles con sus permisos |
| GET | `/api/permisos` | ROLES_GESTIONAR | Permisos que existen |
| PUT | `/api/roles/{id}/permisos` | ROLES_GESTIONAR | Dejar exactamente estos permisos en el rol: `{ "permisos": ["REPORTES_VER"] }` |
| PUT | `/api/usuarios/{id}/estado` | USUARIOS_GESTIONAR | Desactivar o reactivar una cuenta: `{ "estado": "INACTIVO" }` (no la propia) |
| POST | `/api/usuarios/{id}/desbloquear` | USUARIOS_GESTIONAR | Quitar el bloqueo por contraseñas equivocadas |
| DELETE | `/api/usuarios/{id}` | USUARIOS_GESTIONAR | Eliminar **definitivamente** una cuenta y todos sus datos (no la propia) |
| GET | `/api/perfil` | PERFIL_PROPIO | Mis datos personales, usuario, correo y rol |
| PUT | `/api/perfil` | PERFIL_PROPIO | Actualizar nombres, apellidos, sexo, estado civil, distrito y fecha de nacimiento (edad de 10 a 120 años) |
| PUT | `/api/perfil/usuario` | PERFIL_PROPIO | Cambiar mi nombre de usuario; devuelve un token nuevo |
| PUT | `/api/perfil/password` | PERFIL_PROPIO | Cambiar mi contraseña: `{ "actual": "...", "nueva": "..." }` |
| POST | `/api/privacidad/aceptar` | Con sesión | Aceptar la política de privacidad: `{ "version": "1.0" }` (solo la vigente) |
| GET | `/api/privacidad/mis-datos` | Con sesión | Descargar todos mis datos en un archivo JSON |
| DELETE | `/api/privacidad/cuenta` | Con sesión | Eliminar mi cuenta y todos mis datos: `{ "password": "..." }` (no la demo ni un administrador) |
| GET | `/api/catalogos/sexos` | Con sesión | Opciones de sexo activas |
| GET | `/api/catalogos/estados-civiles` | Con sesión | Opciones de estado civil activas |
| GET | `/api/ubigeo/departamentos` | Con sesión | Departamentos del Perú |
| GET | `/api/ubigeo/departamentos/{id}/provincias` | Con sesión | Provincias de un departamento |
| GET | `/api/ubigeo/provincias/{id}/distritos` | Con sesión | Distritos de una provincia |
| GET | `/api/reportes/usuarios` | REPORTES_VER | Cuentas, actividad, embudo, uso de funciones y retención (`?desde=AAAA-MM&hasta=AAAA-MM`) |
| GET | `/api/reportes/finanzas` | REPORTES_VER | Ingresos, gastos, ahorro, categorías, presupuestos, metas, días de la semana y otras monedas |
| GET | `/api/reportes/segmentos` | REPORTES_VER | Gasto y ahorro por región, sexo y edad, y completitud del perfil |

Ejemplo de cuerpo para crear un movimiento:

```json
{ "descripcion": "Menú del almuerzo", "monto": 15.50, "fecha": "2026-11-08", "categoriaId": 6 }
```

Un gasto pagado en dólares (el cliente lo convierte con el tipo de cambio de ese día y envía ambos montos):

```json
{ "descripcion": "Suscripción de música", "monto": 34.50, "fecha": "2026-11-09", "categoriaId": 11,
  "monedaOriginal": "USD", "montoOriginal": 10.00 }
```

Los errores se devuelven en formato [ProblemDetail](https://www.rfc-editor.org/rfc/rfc9457) con el código HTTP
correspondiente: `400` datos inválidos (con un mensaje por campo), `401` sin sesión o credenciales incorrectas,
`403` el rol no tiene permiso o la cuenta está desactivada, `404` no existe, `409` regla de negocio, `423` cuenta
bloqueada por intentos fallidos y `429` demasiados intentos.

## Cómo ejecutar

Requisitos: JDK 21 y una base de datos PostgreSQL (local o en [Neon](https://neon.tech)).

1. Copia `.env.example` como `.env` y completa los datos de conexión y `JWT_SECRETO`.
2. Ejecuta:

   ```bash
   ./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
   ```

3. El API queda en <http://localhost:8080/api>.

**Correos (recuperar la contraseña).** Se envían con la API de [Brevo](https://www.brevo.com) por HTTPS (el plan
gratis de Render bloquea SMTP). Variables: `BREVO_API_KEY` (la clave de la API), `CORREO_REMITENTE` (un remitente
verificado en Brevo) y `URL_FRONTEND` (la dirección de la página web, para armar el enlace). Sin `BREVO_API_KEY`
no se envía nada: el correo, con su enlace, se escribe en la consola para probarlo en local.

Al iniciar se crean dos usuarios si no existen:

- Usuario `admin` (`admin@gams.pe`, ADMIN): su contraseña es la de `ADMIN_PASSWORD`. Si se cambia esa variable, la
  contraseña se actualiza en el siguiente inicio.
- Usuario `demo` / contraseña `demo123` (`demo@gams.pe`, USUARIO, con movimientos de ejemplo): cuenta pública
  para probar la aplicación.

### Usuarios de demostración

Para que el panel de reportes tenga datos (necesita grupos de al menos 5 personas), la base tiene **30 cuentas
ficticias** con correos `@demo.gams.pe` (ej. `lucia.ramos@demo.gams.pe`, contraseña `Demo2026`). Se crearon por el
API como lo haría una persona: registro con la política aceptada, perfil (región, sexo y edad variados) y 6 meses de
ingresos, gastos, ahorros, metas, presupuestos, pagos en dólares y movimientos automáticos. Solo se ajustaron en la
base su fecha de registro y su último acceso, para simular que llegaron en distintos meses.

Son datos inventados y se pueden borrar todos de una vez (las claves foráneas con `ON DELETE CASCADE` se llevan sus
movimientos, metas y demás):

```sql
DELETE FROM usuario WHERE email LIKE '%@demo.gams.pe';
```
