---
title: "Hotel Colibrí: sistema de reservas con servicios SOAP y una API REST"
subtitle: "Documento de arquitectura y diseño · Entrega final"
---

<div class="portada">

**Arquitectura Orientada a Servicios**\
Profesor: Jesús Leonardo López Hernández

**Integrantes del equipo**

| Nombre | Matrícula |
|---|---|
| Sergio Antonio Morales Mavil | 200910011 |
| Francisco Robles | 201120012 |
| Magaly Sánchez | 201120142 |

Fecha: 4 de diciembre de 2026\
Repositorio: <https://github.com/sergio-morales-dev/hotel-colibri>

</div>

# 1. Descripción del sistema y diagrama de arquitectura

El Hotel Colibrí ofrece renta de habitaciones en línea para turistas nacionales y extranjeros.
La arquitectura integra dos sistemas heredados que no pueden reescribirse (divisas y pagos,
expuestos como servicios SOAP) con una nueva plataforma central construida como API REST.

La API REST funciona como **fachada** del sistema: el cliente (Postman o una aplicación web) se
comunica únicamente con ella mediante HTTP + JSON-LD, sin conocer la existencia de los WSDL,
los mensajes XML, los SOAP Faults ni los puertos internos de los servicios heredados. Cada
componente se ejecuta en su propio proceso y puerto: si un servicio SOAP se detiene, los demás
siguen funcionando y la API responde **503 Service Unavailable** sin colapsar.

```
Cliente (Postman / aplicación web)
        │  HTTP + JSON-LD (schema.org)
        ▼
┌──────────────────────────────┐        JDBC        ┌──────────────────────┐
│ API REST · Spring Boot :8080 │ ─────────────────► │ MySQL 8.4 :3306      │
│ (fachada y orquestador)      │                    │ habitaciones,        │
└──────────────┬───────────────┘                    │ huéspedes, reservas  │
               │ SOAP 1.1 (clientes generados        └──────────────────────┘
               │ con wsimport a partir del WSDL)
       ┌───────┴──────────────────────┐
       ▼                              ▼
┌──────────────────────┐   ┌──────────────────────────────┐
│ Divisas :8001        │   │ Pagos y facturación :8002    │
│ Python 3.11 + spyne  │   │ Python 3.11 + spyne          │
└──────────────────────┘   └──────────────────────────────┘
```

| Componente | Tecnología | Ubicación | Puerto | Responsabilidad |
|---|---|---|---|---|
| Cliente | Postman / aplicación web | Externo | — | Consume los recursos de la API REST con peticiones HTTP + JSON. |
| API REST del hotel | Java 21, Spring Boot 4.1.3, Spring Data JPA, JAX-WS 4.0.5 | `api/` | 8080 | Fachada: gestiona habitaciones, huéspedes y reservas (disponibilidad, capacidad, ciclo de vida) y orquesta los servicios SOAP para cotizar, cobrar, facturar y reembolsar. |
| Servicio de Divisas | Python 3.11 + spyne | `soap/divisas_service.py` | 8001 | Servicio heredado: lista monedas, consulta tipos de cambio y convierte importes entre MXN y otras monedas. |
| Servicio de Pagos y Facturación | Python 3.11 + spyne | `soap/pagos_service.py` | 8002 | Servicio heredado: autoriza cobros con tokens de prueba (pasarela simulada), consulta pagos, reembolsa y emite facturas. |
| Base de datos | MySQL 8.4 | Motor relacional | 3306 | Guarda habitaciones, huéspedes y reservas (incluidos folios de pago y factura). |

# 2. Inventario de servicios

Cada componente actúa como **proveedor** (publica un contrato y expone operaciones) o como
**consumidor** (las invoca). La API REST cumple ambos papeles: es consumidora de los servicios
SOAP de Divisas y Pagos, y proveedora de recursos REST para el cliente final.

| Servicio | Tipo | Responsabilidad | Operaciones o recursos | Quién lo consume | Contrato |
|---|---|---|---|---|---|
| Divisas (`soap/divisas_service.py`, 8001) | SOAP | Convierte importes entre MXN y otras monedas | `listarMonedas`, `obtenerTipoCambio`, `convertir` | API REST (8080) | <http://localhost:8001/?wsdl> |
| Pagos y facturación (`soap/pagos_service.py`, 8002) | SOAP | Cobra con token de prueba, reembolsa y factura | `autorizarPago`, `consultarPago`, `reembolsarPago`, `emitirFactura` | API REST (8080) | <http://localhost:8002/?wsdl> |
| API REST del hotel (`api/`, 8080) | REST | Habitaciones, huéspedes y reservas; compone divisas y pagos | `/api/v1/habitaciones`, `/api/v1/huespedes`, `/api/v1/reservas`, `/api/v1/divisas` | Cliente (Postman o app web) | OpenAPI (springdoc): <http://localhost:8080/v3/api-docs> y Swagger UI en <http://localhost:8080/swagger-ui.html> |

# 3. Contratos

## 3.1 Contratos de los servicios SOAP

### Servicio de Divisas

- **WSDL:** <http://localhost:8001/?wsdl> · **Aplicación / clase:** `Divisas` / `DivisasService`
- **Espacio de nombres (tns):** `http://hotelcolibri.mx/divisas`
- **Protocolo:** SOAP 1.1 con validación `lxml` (si falta un parámetro obligatorio responde
  `Client.SchemaValidationError` antes de ejecutar la operación).
- **Tasas ficticias en MXN por unidad:** MXN 1.00, USD 18.00, EUR 21.00, CAD 13.00.
- **Regla de conversión:** monto × tasa(origen) ÷ tasa(destino), con redondeo medio hacia arriba
  (`ROUND_HALF_UP`). Ejemplo: 5,400 MXN = 300.00 USD = 257.14 EUR = 415.38 CAD.

| Operación | Entrada | Salida | SOAP Faults |
|---|---|---|---|
| `listarMonedas()` | — | Lista de códigos: MXN, USD, EUR, CAD | `Client.SchemaValidationError` |
| `obtenerTipoCambio(origen, destino)` | `origen`, `destino` (xs:string) | Decimal con 6 decimales | `Client.MonedaNoSoportada`, `Client.SchemaValidationError` |
| `convertir(monto, origen, destino)` | `monto` (xs:decimal), `origen`, `destino` (xs:string) | Decimal con 2 decimales | `Client.MonedaNoSoportada`, `Client.MontoInvalido`, `Client.SchemaValidationError` |

### Servicio de Pagos y Facturación

- **WSDL:** <http://localhost:8002/?wsdl> · **Aplicación / clase:** `Pagos` / `PagosService`
- **Espacio de nombres (tns):** `http://hotelcolibri.mx/pagos`
- **Tokens de prueba:** `tok_aprobada` aprueba el cargo; `tok_fondos_insuficientes` y
  `tok_rechazada` devuelven `Client.PagoRechazado`; cualquier otro token devuelve `Client.TokenInvalido`.
- **Folios consecutivos:** pagos `PAG-000001`, `PAG-000002`…; facturas `FAC-000001`…
- **RFC válido:** 3 o 4 letras + 6 dígitos + 3 caracteres alfanuméricos (persona moral o física).

| Operación | Entrada | Salida | SOAP Faults |
|---|---|---|---|
| `autorizarPago(referencia, monto, moneda, tokenTarjeta)` | Referencia de la reserva (`RES-1`), monto, moneda, token | Folio de pago (`PAG-000001`) | `Client.MontoInvalido`, `Client.MonedaNoSoportada`, `Client.TokenInvalido`, `Client.PagoDuplicado`, `Client.PagoRechazado` |
| `consultarPago(folioPago)` | `folioPago` | Estado del pago: `APROBADO` o `REEMBOLSADO` | `Client.PagoInexistente` |
| `reembolsarPago(folioPago)` | `folioPago` | `true` | `Client.PagoInexistente`, `Client.PagoYaReembolsado` |
| `emitirFactura(folioPago, rfc, razonSocial)` | `folioPago`, `rfc`, `razonSocial` | Folio de factura (`FAC-000001`) | `Client.PagoInexistente`, `Client.RfcInvalido`, `Client.PagoNoFacturable`, `Client.FacturaDuplicada` |

## 3.2 Recursos REST (API REST · puerto 8080)

Las URIs usan sustantivos y el método HTTP indica la acción. Las acciones del ciclo de vida (pago,
factura, cancelación, llegada y salida) se modelan como **subrecursos que se crean con POST**.
Los errores se responden con **ProblemDetail** (RFC 9457) sin trazas internas.

| Método | URI | Cuerpo | Respuesta | Códigos |
|---|---|---|---|---|
| GET | `/api/v1/habitaciones` | — | Lista de habitaciones | 200 |
| GET | `/api/v1/habitaciones?entrada=2027-01-15&salida=2027-01-18&huespedes=2` | — | Habitaciones disponibles | 200, 400 |
| GET | `/api/v1/habitaciones/{numero}` | — | Detalle de la habitación | 200, 404 |
| POST | `/api/v1/habitaciones` | `{numero, tipo, capacidad, precioNoche}` | Habitación creada + `Location` | 201, 400, 409 (número repetido) |
| PUT | `/api/v1/habitaciones/{numero}` | `{numero, tipo, capacidad, precioNoche}` | Habitación actualizada | 200, 400, 404 |
| PATCH | `/api/v1/habitaciones/{numero}` | `{"activa": false}` (las habitaciones no se borran, se desactivan) | Habitación desactivada | 200, 400, 404 |
| POST | `/api/v1/huespedes` | `{nombre, email, telefono}` | Huésped creado + `Location` | 201, 400, 409 (correo repetido) |
| GET | `/api/v1/huespedes/{id}` | — | Detalle del huésped | 200, 404 |
| POST | `/api/v1/reservas` | `{huesped, habitacion, fechaEntrada, fechaSalida, numHuespedes}` (el cliente **nunca** envía el precio) | Reserva `PENDIENTE` + `Location` | 201, 400, 404, 409 (habitación ocupada), 422 (capacidad excedida o habitación inactiva) |
| GET | `/api/v1/reservas?estado=PENDIENTE&huesped=1` | — | Reservas filtradas | 200 |
| GET | `/api/v1/reservas/{id}` | — | Detalle de la reserva | 200, 404 |
| GET | `/api/v1/divisas` | — | Monedas disponibles | 200, 503 |
| GET | `/api/v1/reservas/{id}/cotizacion?moneda=USD` | — | Precio en la moneda pedida (`PriceSpecification`) | 200, 400 (moneda no soportada), 404, 502, 503 |
| POST | `/api/v1/reservas/{id}/pago` | `{moneda, tokenTarjeta}` | Reserva `CONFIRMADA` con `folioPago` | 200, 400 (datos o token inválidos), 402 (pago rechazado), 404, 409 (no está `PENDIENTE`), 502, 503 |
| POST | `/api/v1/reservas/{id}/factura` | `{rfc, razonSocial}` | Factura (`Invoice`) con su folio | 201, 400 (RFC inválido), 404, 409 (sin pago válido o ya facturada), 502, 503 |
| POST | `/api/v1/reservas/{id}/cancelacion` | — | Reserva `CANCELADA` (si estaba `CONFIRMADA` se reembolsa) | 200, 404, 409, 502, 503 |
| POST | `/api/v1/reservas/{id}/llegada` | — | Reserva `EN_CURSO` | 200, 404, 409 |
| POST | `/api/v1/reservas/{id}/salida` | — | Reserva `FINALIZADA` | 200, 404, 409 |

**Traducción de SOAP Faults a códigos HTTP** (la hacen `DivisasCliente` y `PagosCliente`):

| SOAP Fault o situación | HTTP |
|---|---|
| `Client.MontoInvalido`, `Client.TokenInvalido`, `Client.RfcInvalido`, `Client.MonedaNoSoportada` | 400 Bad Request |
| `Client.PagoRechazado` | 402 Payment Required |
| `Client.PagoInexistente` | 404 Not Found |
| `Client.PagoDuplicado`, `Client.PagoYaReembolsado`, `Client.PagoNoFacturable`, `Client.FacturaDuplicada` | 409 Conflict |
| Fault inesperado del servicio SOAP | 502 Bad Gateway |
| Servicio SOAP apagado (no se puede conectar) | 503 Service Unavailable |

# 4. Composición del pago (orquestación)

La API REST orquesta el pago al recibir `POST /api/v1/reservas/{id}/pago` con `{moneda, tokenTarjeta}`:

1. **MySQL (3306):** busca la reserva; si no existe responde 404 y si no está `PENDIENTE`, 409.
2. **Divisas (8001):** si la moneda no es MXN, llama a `convertir(total, "MXN", moneda)` para saber
   cuánto cobrar en esa moneda.
3. **Pagos (8002):** llama a `autorizarPago("RES-{id}", monto, moneda, tokenTarjeta)`. Si el servicio
   responde un Fault, la API lo traduce a 400, 402 o 409.
4. **MySQL (3306):** cambia la reserva a `CONFIRMADA` y guarda `folioPago`, moneda y monto pagado.
   Todo ocurre dentro de una transacción (`@Transactional`).

**Flujo compensatorio (cancelación):** al recibir `POST /api/v1/reservas/{id}/cancelacion` de una
reserva `CONFIRMADA`, la API primero llama a `reembolsarPago(folioPago)` en el servicio de pagos y
solo después marca la reserva como `CANCELADA`. Si el reembolso falla (por ejemplo, 503), la
reserva no se cancela, así nunca queda cancelada sin devolver el dinero. Una reserva cancelada
libera la habitación para nuevas reservas.

**Facturación:** `POST /api/v1/reservas/{id}/factura` exige una reserva con pago válido y sin factura
previa; llama a `emitirFactura(folioPago, rfc, razonSocial)` y guarda `folioFactura` en la reserva.

# 5. Principios SOA aplicados

- **Contrato estandarizado:** los servicios SOAP se describen con WSDL (<http://localhost:8001/?wsdl>
  y <http://localhost:8002/?wsdl>) y la API REST con OpenAPI 3 generado por springdoc.
- **Bajo acoplamiento:** la API consume los servicios en Python solo a través de su WSDL, con un
  cliente generado por `wsimport`; no conoce su lógica interna. El cliente externo solo intercambia JSON.
- **Abstracción:** la API oculta los puertos internos (8001, 8002, 3306), el XML y los SOAP Faults
  detrás de respuestas HTTP y ProblemDetail.
- **Autonomía:** cada servicio corre en su propio proceso y puerto; si Divisas o Pagos se detienen,
  la API sigue respondiendo y devuelve 503 solo en las operaciones que los necesitan.
- **Reutilización y composición:** los servicios atómicos de Divisas y Pagos se reutilizan en los
  flujos de cotización, pago, facturación y cancelación.
- **Sin estado en los servicios:** cada petición REST lleva todo lo necesario; el estado de las
  reservas vive en MySQL y no en la sesión.

# 6. Glosario de datos (schema.org)

Las respuestas de la API usan **JSON-LD** con `"@context": "https://schema.org"` y `@type`, con los
nombres de propiedades estándar de schema.org, para que buscadores, agencias de viaje o
calendarios entiendan los datos sin un acuerdo previo.

| Concepto del hotel | Tipo schema.org (`@type`) | Propiedades schema.org | Propiedades propias |
|---|---|---|---|
| Reserva | `LodgingReservation` | `reservationId`, `reservationStatus`, `checkinTime`, `checkoutTime`, `underName`, `reservationFor`, `totalPrice`, `priceCurrency`, `numAdults` | `estadoHotel`, `folioPago`, `folioFactura` |
| Habitación | `HotelRoom` | `identifier`, `name`, `occupancy` (`QuantitativeValue` con `maxValue`), `offers` (`Offer` con `price` y `priceCurrency`) | — |
| Huésped | `Person` | `identifier`, `name`, `email`, `telephone` | — |
| Cotización | `PriceSpecification` | `price`, `priceCurrency`, `description` | — |
| Factura | `Invoice` | `identifier`, `referencesOrder`, `customer` (`Organization` con `taxID` y `name`), `totalPaymentDue`, `priceCurrency` | `paymentId` |
| Estado de la reserva | `ReservationStatusType` | `ReservationPending`, `ReservationConfirmed`, `ReservationCancelled` | `estadoHotel` |

## Propiedades propias

- **`estadoHotel`**: texto con `PENDIENTE`, `CONFIRMADA`, `EN_CURSO`, `FINALIZADA` o `CANCELADA`.
  Existe porque schema.org no distingue entre una reserva confirmada, una estancia en curso y una
  estancia finalizada.
- **`folioPago`**: folio que devuelve el servicio de pagos al autorizar el cobro (`PAG-000001`); es
  `null` mientras la reserva no se paga. Sirve para reembolsar y facturar.
- **`folioFactura`**: folio que devuelve el servicio de pagos al emitir la factura (`FAC-000001`); es
  `null` mientras la reserva no se factura.
- **`paymentId`** (en `Invoice`): folio del pago que se facturó; relaciona la factura con su cobro.

**Mapeo de `estadoHotel` a `reservationStatus`:** `PENDIENTE` → `https://schema.org/ReservationPending`;
`CONFIRMADA`, `EN_CURSO` y `FINALIZADA` → `https://schema.org/ReservationConfirmed`;
`CANCELADA` → `https://schema.org/ReservationCancelled`.

## Ciclo de vida de una reserva

```
PENDIENTE ──pago──► CONFIRMADA ──llegada──► EN_CURSO ──salida──► FINALIZADA
    │                   │
    └───cancelación─────┴──► CANCELADA  (si estaba CONFIRMADA, se reembolsa)
```

Cualquier otra transición responde **409 Conflict**.

## Habitaciones iniciales

- Habitación 101: SENCILLA, capacidad 1, 1,200.00 MXN por noche
- Habitación 102: DOBLE, capacidad 2, 1,800.00 MXN por noche
- Habitación 201: SUITE, capacidad 4, 3,500.00 MXN por noche

## Ejemplos en JSON-LD

Reserva pagada y facturada:

```json
{
  "@context": "https://schema.org",
  "@type": "LodgingReservation",
  "reservationId": "RES-1",
  "reservationStatus": "https://schema.org/ReservationConfirmed",
  "checkinTime": "2027-01-15",
  "checkoutTime": "2027-01-18",
  "numAdults": 2,
  "underName": { "@type": "Person", "identifier": "1", "name": "Ana Torres", "email": "ana@correo.mx" },
  "reservationFor": { "@type": "HotelRoom", "identifier": "102", "name": "Habitación 102 · DOBLE" },
  "totalPrice": 5400.00,
  "priceCurrency": "MXN",
  "estadoHotel": "CONFIRMADA",
  "folioPago": "PAG-000001",
  "folioFactura": "FAC-000001"
}
```

Factura:

```json
{
  "@context": "https://schema.org",
  "@type": "Invoice",
  "identifier": "FAC-000001",
  "referencesOrder": "RES-1",
  "paymentId": "PAG-000001",
  "customer": { "@type": "Organization", "taxID": "XAXX010101000", "name": "Ana Torres" },
  "totalPaymentDue": 300.00,
  "priceCurrency": "USD"
}
```

# 7. Decisiones técnicas y lecciones aprendidas

## Decisiones

| Decisión | Por qué | Alternativa descartada |
|---|---|---|
| Tipos exactos para dinero (`Decimal` en Python, `BigDecimal` en Java) | Evita errores de precisión (257.13 en lugar de 257.14) | `float` / `double` |
| Redondeo `ROUND_HALF_UP` | Lo exige el contrato de divisas | `ROUND_HALF_EVEN` (por defecto en Python) |
| Errores SOAP como `Fault` con código `Client.*` | El código viaja en el XML y la API lo traduce a HTTP | Excepciones genéricas que spyne oculta como error interno |
| Clientes SOAP generados con `wsimport` desde WSDL **locales** | Lo pide la rúbrica; la API arranca aunque un servicio esté apagado y puede responder 503 | `jaxb-maven-plugin` + Spring WS, o leer el WSDL remoto al arrancar |
| Traducción de cada Fault a un código HTTP en `DivisasCliente` y `PagosCliente` | El cliente REST nunca ve detalles SOAP; recibe un ProblemDetail claro | Devolver 500 con el error SOAP |
| Pago rechazado → 402 Payment Required | Es el código que describe "el cobro no se pudo hacer" | 422 o 400 |
| Acciones del ciclo de vida como `POST /reservas/{id}/pago`, `/llegada`, `/salida`, `/cancelacion` | Cada acción tiene reglas y efectos propios (llamar a SOAP) | `PATCH` con `{"estado": ...}` (permitiría saltarse reglas) |
| Reembolso **antes** de cancelar | Una reserva nunca queda cancelada sin devolver el dinero | Cancelar primero y reembolsar después |
| Total calculado por el servidor y guardado en la reserva | El cliente no puede alterar el precio | Recibir el precio del cliente |
| Regla de traslape con `<` y `>` estrictos, ignorando canceladas, y bloqueo pesimista de la habitación | La salida de una reserva puede coincidir con la entrada de otra; dos reservas simultáneas no se enciman | `<=`/`>=` o sin bloqueo |
| Contraseña de MySQL en la variable `DB_PASSWORD` | Nunca se sube al repositorio | Escribirla en `application.properties` |

## Lecciones aprendidas

- **spyne solo funciona con Python 3.11**; con 3.12 o superior falla, por eso cada servicio usa su
  propio entorno virtual creado con `py -3.11`.
- **El paquete correcto de JAX-WS importa:** con Spring Boot 4 se usa `com.sun.xml.ws:jaxws-maven-plugin`
  4.x (espacio `jakarta.*`); el plugin antiguo de `org.codehaus.mojo` genera clases `javax.*` que no compilan.
- **Probar los casos de error es tan importante como el caso feliz:** la mayoría de las 18 pruebas
  de pagos y de los casos de Postman son errores (402, 409, 400, 503), que es donde se comprueban las reglas.
- **Diseñar el glosario desde el Avance 1** evitó cambiar el formato JSON de las respuestas en la entrega final.
- **Trabajar con una rama por integrante y Pull Requests** permitió avanzar en paralelo; hay que
  revisar cada merge para no perder cambios (por ejemplo, en el README).

# 8. Evidencias de las pruebas

## 8.1 Servicio SOAP de Divisas (8001)

![Contrato WSDL del servicio de divisas en http://localhost:8001/?wsdl.](evidencias/divisas_01_wsdl.png)

![listarMonedas devuelve MXN, USD, EUR y CAD.](evidencias/divisas_02_listar.png)

![convertir 5400 MXN a USD = 300.00.](evidencias/divisas_03_usd.png)

![convertir 5400 MXN a EUR = 257.14.](evidencias/divisas_04_eur.png)

![convertir 5400 MXN a CAD = 415.38.](evidencias/divisas_05_cad.png)

![Moneda no soportada (JPY): Fault Client.MonedaNoSoportada.](evidencias/divisas_06_jpy.png)

![Monto inválido (0): Fault Client.MontoInvalido.](evidencias/divisas_07_monto0.png)

## 8.2 Servicio SOAP de Pagos (8002)

![Cliente zeep: 18 de 18 pruebas correctas del servicio de pagos.](evidencias/reservas_y_divisas/18%20pruebas/Pruebas.png)

## 8.3 API REST: huéspedes, reservas y divisas

![POST /api/v1/huespedes: huésped creado (201).](evidencias/reservas_y_divisas/crear%20huesped.png)

![POST /api/v1/reservas: reserva RES-1 creada en estado PENDIENTE (201).](evidencias/reservas_y_divisas/crear%20reserva.png)

![GET /api/v1/divisas: monedas disponibles (200).](evidencias/reservas_y_divisas/Divisas.png)

![Cotización de RES-1 en USD (200).](evidencias/reservas_y_divisas/Cotizar/USD.png)

![Cotización de RES-1 en EUR (200).](evidencias/reservas_y_divisas/Cotizar/EUR.png)

![Cotización de RES-1 en CAD (200).](evidencias/reservas_y_divisas/Cotizar/CAD.png)

![Cotización con moneda no soportada JPY (400).](evidencias/reservas_y_divisas/ErrorValidacion/JPY.png)

![Cotización de una reserva inexistente (404).](evidencias/reservas_y_divisas/ErrorValidacion/Reserva999.png)

![Cotización con el servicio de divisas apagado (503).](evidencias/reservas_y_divisas/ServicioApagado/ServicioApagado.png)

## 8.4 API REST: flujo completo de RES-1 (pago, factura, llegada y salida)

![Pago rechazado con tok_fondos_insuficientes (402).](evidencias/Flujo%20RES-1/Pago/Pago%20Rechazado.png)

![Pago aprobado en USD: RES-1 pasa a CONFIRMADA con folio de pago (200).](evidencias/Flujo%20RES-1/Pago/Pago%20Aprobado.png)

![Segundo pago de una reserva ya CONFIRMADA (409).](evidencias/Flujo%20RES-1/Pago/Pago%20Duplicado.png)

![Factura con RFC inválido (400).](evidencias/Flujo%20RES-1/Factura/RFC%20Invalido.png)

![Factura válida: Invoice con folio FAC-000001 (201).](evidencias/Flujo%20RES-1/Factura/Facturar%20Valido.png)

![Factura duplicada (409).](evidencias/Flujo%20RES-1/Factura/Facturar%20Duplicado.png)

![Llegada (check-in): RES-1 pasa a EN_CURSO (200).](evidencias/Flujo%20RES-1/EntradaSalida/Entrada.png)

![Salida (check-out): RES-1 pasa a FINALIZADA (200).](evidencias/Flujo%20RES-1/EntradaSalida/Salida.png)

![Cancelar una reserva FINALIZADA (409).](evidencias/Flujo%20RES-1/EntradaSalida/CancelarReservaFinalizada.png)

## 8.5 API REST: flujo de RES-2 (cancelación con reembolso y servicio apagado)

![Creación de la reserva RES-2 (201).](evidencias/Flujo%20RES-2/Crear%20RES-2.png)

![Pago de RES-2: pasa a CONFIRMADA (200).](evidencias/Flujo%20RES-2/Pagar%20RES-2.png)

![Cancelación de RES-2 con reembolso en el servicio de pagos: CANCELADA (200).](evidencias/Flujo%20RES-2/Cancelar%20RES-2.png)

![Consulta de reservas con filtro por estado y huésped (200).](evidencias/Flujo%20RES-2/ConsultarListadoFiltrado.png)

![Pago con un servicio SOAP apagado (503).](evidencias/Flujo%20RES-2/ServicioApagado.png)

# 9. Uso de inteligencia artificial

Se usó Claude (Anthropic) como asesor: para explicar conceptos, organizar el trabajo del equipo y
revisar el código. Cada integrante puede explicar y modificar la parte que le tocó.
