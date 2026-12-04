# Hotel Colibrí · Sistema de reservas con servicios SOAP y una API REST

Proyecto final de **Arquitectura Orientada a Servicios** (prof. Jesús Leonardo López Hernández).
El cliente solo habla con la API REST; la API guarda los datos en MySQL y consume dos servicios
SOAP heredados (divisas y pagos) a partir de sus WSDL.

## Integrantes

| Nombre | Matrícula | Responsabilidad |
|---|---|---|
| Sergio Antonio Morales Mavil | 200910011 | Líder técnico: repositorio, servicio SOAP de divisas y API REST base (habitaciones, huéspedes y reservas) |
| Francisco Robles | 201120012 | Servicio SOAP de pagos: `autorizarPago` y `consultarPago` |
| Magaly Sánchez | 201120142 | Documento de arquitectura; `reembolsarPago` y `emitirFactura`; integración SOAP de la API (wsimport, divisas, cotización, pagos, facturación y ciclo de vida); OpenAPI, colección de Postman y evidencias |

## Tecnologías

| Parte | Tecnología |
|---|---|
| Servicios SOAP | Python **3.11**, spyne, lxml (spyne no funciona con 3.12 o superior) |
| Pruebas del SOAP | zeep y Postman |
| API REST | Java 21, Spring Boot 4.1.3, Maven, Spring Data JPA, Bean Validation |
| Base de datos | MySQL 8.4 |
| Cliente SOAP en la API | JAX-WS 4.0.5 (`jaxws-maven-plugin`, goal `wsimport`, + `jaxws-rt`) |
| Documentación de la API | OpenAPI con `springdoc-openapi-starter-webmvc-ui` 3.0.0 (Swagger UI) |

## Arquitectura

```
Cliente (Postman / navegador)
        │  HTTP + JSON-LD
        ▼
API REST Spring Boot :8080 ──────► MySQL :3306 (habitaciones, huéspedes, reservas)
        │  SOAP (cliente generado con wsimport)
        ├──────────► Servicio de divisas :8001   (listarMonedas, obtenerTipoCambio, convertir)
        └──────────► Servicio de pagos   :8002   (autorizarPago, consultarPago, reembolsarPago, emitirFactura)
```

## Estructura

```
hotel-colibri/
├── soap/
│   ├── divisas_service.py          ← servicio de divisas (puerto 8001)
│   ├── cliente_prueba_divisas.py   ← 8 pruebas de divisas con zeep
│   ├── pagos_service.py            ← servicio de pagos y facturación (puerto 8002)
│   ├── cliente_prueba_pagos.py     ← 18 pruebas de pagos con zeep
│   └── requirements.txt
├── api/                            ← API REST Spring Boot (puerto 8080)
│   ├── pom.xml                     ← dependencias y plugin wsimport (divisas y pagos)
│   └── src/main/
│       ├── java/com/example/api/
│       │   ├── model/       ← entidades JPA y enums (Habitacion, Huesped, Reserva, EstadoReserva...)
│       │   ├── repository/  ← acceso a MySQL (Spring Data JPA)
│       │   ├── service/     ← reglas de negocio y ciclo de vida de la reserva
│       │   ├── controller/  ← endpoints REST
│       │   ├── dto/         ← peticiones y respuestas JSON-LD (schema.org)
│       │   ├── exception/   ← errores en formato ProblemDetail
│       │   ├── config/      ← carga inicial de habitaciones y datos de OpenAPI
│       │   └── soap/        ← clientes de divisas y pagos (usan las clases de wsimport)
│       └── resources/
│           ├── application.properties
│           └── wsdl/        ← divisas.wsdl y pagos.wsdl (copias locales para wsimport)
├── docs/
│   ├── arquitectura_y_diseno.pdf          ← documento de arquitectura
│   ├── borrador_diseno.md
│   ├── Hotel_Colibri.postman_collection.json  ← 18 casos de prueba de la API
│   └── evidencias/                        ← capturas de las pruebas
├── .gitignore
└── README.md
```

## Puertos

| Componente | Puerto |
|---|---|
| Servicio SOAP de divisas | 8001 |
| Servicio SOAP de pagos | 8002 |
| API REST | 8080 |
| MySQL | 3306 |

## Cómo ejecutar (Windows · PowerShell)

Cada componente va en **su propia terminal**. Orden: servicios SOAP → MySQL → API.

### 1. Servicios SOAP

1. Crear el entorno virtual con Python 3.11 (solo la primera vez):
   ```powershell
   cd soap
   py -3.11 -m venv venv
   .\venv\Scripts\Activate.ps1
   pip install -r requirements.txt
   ```
2. Arrancar cada servicio en su propia terminal (con el venv activado):
   ```powershell
   python divisas_service.py
   ```
   ```powershell
   python pagos_service.py
   ```
   WSDL: <http://localhost:8001/?wsdl> y <http://localhost:8002/?wsdl>
3. Probarlos (otra terminal con el venv activado):
   ```powershell
   python cliente_prueba_divisas.py
   python cliente_prueba_pagos.py
   ```
   Resultado esperado: `8 de 8 pruebas correctas` y `18 de 18 pruebas correctas`.

### 2. API REST

Requisitos: Java 21 y MySQL encendido en el puerto 3306 (en Windows: servicio `MySQL84`).
La base `hotel_colibri` y sus tablas se crean solas al arrancar.

1. Definir la contraseña de MySQL **en la misma terminal** donde se arranca la API.
   La contraseña NO está en el repositorio: `application.properties` la lee de la variable `DB_PASSWORD`.
   ```powershell
   cd api
   $env:DB_PASSWORD='tu_contraseña'
   ```
   (Opcional: `$env:DB_USER='usuario'`; si no se define, se usa `root`.)
2. Compilar (aquí wsimport genera los clientes SOAP) y arrancar:
   ```powershell
   .\mvnw clean compile
   .\mvnw spring-boot:run
   ```
   Debe aparecer `Started ApiApplication`. La primera vez se registran las habitaciones 101, 102 y 201.
3. Documentación interactiva: <http://localhost:8080/swagger-ui.html> (JSON en <http://localhost:8080/v3/api-docs>).
4. Las direcciones de los servicios SOAP se cambian en `api/src/main/resources/application.properties`
   (`divisas.soap.url` y `pagos.soap.url`).

### 3. Pruebas con Postman

Importar `docs/Hotel_Colibri.postman_collection.json` y ejecutar los casos en orden (00 a 18).
Para el caso 18 hay que apagar antes un servicio SOAP (Ctrl+C en su terminal).
Para repetir las pruebas desde cero: en MySQL `DROP DATABASE hotel_colibri;` y volver a arrancar la API.

## Endpoints de la API

| Método y URI | Respuestas |
|---|---|
| `GET /api/v1/habitaciones` | 200 |
| `GET /api/v1/habitaciones?entrada=2027-01-15&salida=2027-01-18&huespedes=2` | 200 (solo disponibles) · 400 |
| `GET /api/v1/habitaciones/{numero}` | 200 · 404 |
| `POST /api/v1/habitaciones` | 201 + Location · 400 · 409 |
| `PUT /api/v1/habitaciones/{numero}` | 200 · 400 · 404 |
| `PATCH /api/v1/habitaciones/{numero}` `{"activa": false}` | 200 · 400 · 404 |
| `POST /api/v1/huespedes` | 201 + Location · 400 · 409 |
| `GET /api/v1/huespedes/{id}` | 200 · 404 |
| `POST /api/v1/reservas` | 201 + Location (`PENDIENTE`) · 400 · 404 · 409 · 422 |
| `GET /api/v1/reservas` (`?estado=...&huesped=...`) | 200 |
| `GET /api/v1/reservas/{id}` | 200 · 404 |
| `GET /api/v1/divisas` | 200 · 503 |
| `GET /api/v1/reservas/{id}/cotizacion?moneda=USD` | 200 · 400 · 404 · 502 · 503 |
| `POST /api/v1/reservas/{id}/pago` | 200 (`CONFIRMADA`) · 400 · 402 · 404 · 409 · 503 |
| `POST /api/v1/reservas/{id}/factura` | 201 (`Invoice`) · 400 · 404 · 409 · 503 |
| `POST /api/v1/reservas/{id}/cancelacion` | 200 (`CANCELADA` + reembolso si estaba pagada) · 404 · 409 · 503 |
| `POST /api/v1/reservas/{id}/llegada` | 200 (`EN_CURSO`) · 404 · 409 |
| `POST /api/v1/reservas/{id}/salida` | 200 (`FINALIZADA`) · 404 · 409 |

Ciclo de vida de una reserva:

```
PENDIENTE ──pago──► CONFIRMADA ──llegada──► EN_CURSO ──salida──► FINALIZADA
    │                   │
    └──cancelación──────┴──► CANCELADA (si estaba pagada, se reembolsa en el servicio de pagos)
```

Ejemplo para crear una reserva (el cliente nunca envía el precio):
```json
{ "huesped": 1, "habitacion": "102", "fechaEntrada": "2027-01-15", "fechaSalida": "2027-01-18", "numHuespedes": 2 }
```

Los errores se responden en formato **ProblemDetail** (RFC 9457), sin trazas internas.
Las respuestas usan **JSON-LD con schema.org**: `HotelRoom`, `Person`, `LodgingReservation`,
`PriceSpecification` e `Invoice`. `folioPago` y `folioFactura` son propiedades propias del proyecto
(declaradas en el glosario del documento).

## Decisiones técnicas

| Decisión | Por qué | Alternativa descartada |
|---|---|---|
| Contraseña de MySQL en la variable de entorno `DB_PASSWORD` | Nunca se sube al repositorio | Escribirla en `application.properties` |
| Huésped como entidad propia (`POST` y `GET /huespedes`) y `@ManyToOne` desde la reserva | Un huésped tiene varias reservas sin repetir sus datos; se mapea a `Person` de schema.org | Guardar nombre y correo dentro de cada reserva |
| `id` interno y `numero` de habitación separados; la URI usa el número | El número es dato del negocio; la llave de la BD no cambia | Usar el número como llave primaria |
| Total calculado por el servidor (noches × precio) y guardado en la reserva | El cliente no puede alterar el precio; las reservas conservan el precio con que se hicieron | Recalcular el total en cada consulta |
| Regla de traslape con `<` y `>` estrictos, ignorando reservas canceladas | La salida de una reserva puede coincidir con la entrada de otra | `<=` y `>=` (prohibiría ese caso) |
| Bloqueo pesimista de la habitación al reservar (`SELECT ... FOR UPDATE`) | Dos reservas simultáneas de la misma habitación no se enciman | Sin bloqueo (posible doble reserva) |
| Orden de validación: 400 → 404 → 422 → 409 | De lo más barato a lo más costoso, y el cliente recibe el error más útil | Cualquier orden |
| Errores con una clase base `ApiException` y un solo `@RestControllerAdvice` | Un solo lugar para el formato ProblemDetail; controllers sin try/catch | try/catch en cada controller |
| Respuestas en JSON-LD desde el Avance 1 | Coincide con el glosario del documento; evita cambiar el JSON después | Agregarlo en la entrega final |
| Clientes SOAP con wsimport desde WSDL **locales** | Lo pide la rúbrica; la API arranca aunque un servicio esté apagado y puede responder 503 | Leer el WSDL de `http://localhost:800X/?wsdl` al arrancar |
| Cada `Fault` del SOAP se traduce a un código HTTP en el cliente (`PagosCliente`, `DivisasCliente`) | El cliente REST nunca ve detalles SOAP; recibe un ProblemDetail claro | Devolver 500 con el error del SOAP |
| Pago rechazado → **402**; datos inválidos → 400; pago o factura duplicados → 409; servicio apagado → 503; error inesperado del SOAP → 502 | Cada caso tiene el código HTTP que mejor lo describe | Usar 400 o 500 para todo |
| Cambios de estado con `POST /reservas/{id}/pago`, `/llegada`, `/salida`, `/cancelacion` | Cada acción tiene reglas propias y efectos (llamar al SOAP); son acciones, no ediciones libres | `PATCH` con `{"estado": ...}` (permitiría saltarse reglas) |
| Al cancelar una reserva CONFIRMADA se llama a `reembolsarPago` antes de cambiar el estado | Si el reembolso falla, la reserva no queda cancelada sin devolver el dinero | Cancelar primero y reembolsar después |

## Estado

- ✅ Servicio SOAP de divisas con WSDL, validación `lxml`, `Faults` y 8 pruebas en `zeep` (puerto 8001)
- ✅ Servicio SOAP de pagos y facturación: `autorizarPago`, `consultarPago`, `reembolsarPago` y `emitirFactura`, con 18 pruebas en `zeep` (puerto 8002)
- ✅ API REST: habitaciones, huéspedes, reservas (no traslape), cotización en divisas, pagos, facturación y ciclo de vida completo (puerto 8080)
- ✅ Documentación OpenAPI (`springdoc`), respuestas JSON-LD (`schema.org`), errores `ProblemDetail` y colección de Postman con 18 casos
- ✅ Documento de arquitectura (`docs/arquitectura_y_diseno.pdf`) y evidencias (`docs/evidencias/`)

## Uso de inteligencia artificial

Se usó Claude (Anthropic) como asesor: para explicar conceptos, organizar el trabajo del equipo y
revisar el código. Cada integrante puede explicar y modificar la parte que le tocó.
