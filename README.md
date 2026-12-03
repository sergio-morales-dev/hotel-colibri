# Hotel Colibrí · Sistema de reservas con servicios SOAP y una API REST

Proyecto final de **Arquitectura Orientada a Servicios** (prof. Jesús Leonardo López Hernández).
El cliente solo habla con la API REST; la API guarda los datos en MySQL y consume dos servicios
SOAP heredados (divisas y pagos) a partir de sus WSDL.

## Integrantes

| Nombre | Matrícula | Responsabilidad |
|---|---|---|
| Sergio Antonio Morales Mavil | 200910011 | Líder técnico: repositorio, servicio de divisas y API REST |
| Francisco Robles | 201120012 | Servicio SOAP de pagos y facturación |
| Magaly Sánchez | 201120142 | Documento de arquitectura y evidencias |

## Tecnologías

| Parte | Tecnología |
|---|---|
| Servicios SOAP | Python **3.11**, spyne, lxml (spyne no funciona con 3.12 o superior) |
| Pruebas del SOAP | zeep y Postman |
| API REST | Java 21, Spring Boot, Maven, MySQL; cliente SOAP generado con wsimport |

## Estructura

```
hotel-colibri/
├── soap/
│   ├── divisas_service.py          ← servicio de divisas (puerto 8001)
│   ├── cliente_prueba_divisas.py   ← pruebas de divisas con zeep
│   ├── pagos_service.py            ← servicio de pagos (puerto 8002) · en desarrollo
│   └── requirements.txt
├── api/                            ← proyecto Spring Boot (puerto 8080) · en desarrollo
├── docs/
│   ├── borrador_diseno.md          ← borrador del documento de arquitectura
│   └── evidencias/                 ← capturas de Postman
├── .gitignore
└── README.md
```

## Puertos

| Componente | Puerto |
|---|---|
| Servicio de divisas | 8001 |
| Servicio de pagos | 8002 |
| API REST | 8080 |
| MySQL | 3306 |

## Cómo ejecutar los servicios SOAP (Windows · PowerShell)

1. Crear el entorno virtual con Python 3.11 (solo la primera vez):
   ```powershell
   cd soap
   py -3.11 -m venv venv
   .\venv\Scripts\Activate.ps1
   pip install -r requirements.txt
   ```
2. Arrancar el servicio de divisas (**Terminal 1**, se queda escuchando):
   ```powershell
   python divisas_service.py
   ```
   WSDL: <http://localhost:8001/?wsdl>
3. Probarlo (**Terminal 2**, con el venv activado):
   ```powershell
   python cliente_prueba_divisas.py
   ```
   Resultado esperado: `8 de 8 pruebas correctas`.

_(Pasos del servicio de pagos, de MySQL y de la API: se agregan conforme se terminan.)_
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

Documentación interactiva OpenAPI disponible al arrancar la API en `http://localhost:8080/swagger-ui.html`.

## Estado

- ✅ Servicio SOAP de divisas con WSDL, validación `lxml`, `Faults` y 8 pruebas en `zeep` (`soap/divisas_service.py`, puerto 8001)
- ✅ Servicio SOAP de pagos y facturación con `reembolsarPago`, `emitirFactura` y 18 pruebas en `zeep` (`soap/pagos_service.py`, puerto 8002)
- ✅ API REST: habitaciones, huéspedes, reservas (no traslape), cotización en divisas, pagos, facturación y ciclo de vida completo (`api/`, puerto 8080)
- ✅ Documentación OpenAPI (`springdoc`), respuestas JSON-LD (`schema.org`), manejo uniforme con `ProblemDetail` y colección de Postman (`docs/Hotel_Colibri.postman_collection.json`)

## Uso de inteligencia artificial

Se usó Claude (Anthropic) como asesor: para explicar conceptos, organizar el trabajo del equipo y
revisar el código. Cada integrante puede explicar y modificar la parte que le tocó.
