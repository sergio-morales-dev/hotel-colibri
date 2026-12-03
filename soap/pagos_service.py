"""
pagos_service.py · Hotel Colibrí
Servicio SOAP heredado de pagos y facturación (puerto 8002).
Simula una pasarela con tokens de prueba, almacena operaciones en memoria
y publica su contrato WSDL en http://localhost:8002/?wsdl.

Depende de: Python 3.11 (spyne no es compatible con 3.12+), spyne y lxml.
Ejecutar: python pagos_service.py (con el entorno virtual venv activado)
"""

from decimal import Decimal as D
import re
from wsgiref.simple_server import make_server

from spyne import Application, Boolean, Decimal, Fault, ServiceBase, Unicode, rpc
from spyne.protocol.soap import Soap11
from spyne.server.wsgi import WsgiApplication

# Puerto fijo exigido por el contrato del proyecto.
PUERTO = 8002

# Monedas soportadas por el hotel.
MONEDAS = ("MXN", "USD", "EUR", "CAD")

# Tokens de prueba permitidos por la pasarela simulada.
TOKENS_VALIDOS = ("tok_aprobada", "tok_fondos_insuficientes", "tok_rechazada")

# Patrón oficial de RFC (persona moral 3 letras o física 4 letras + 6 dígitos + 3 alfanuméricos).
PATRON_RFC = re.compile(r"^[A-ZÑ&]{3,4}[0-9]{6}[A-Z0-9]{3}$")

# Almacenamiento en memoria: {folioPago: {"referencia", "monto", "moneda", "estado", "folioFactura"}}
pagos = {}

# Contadores consecutivos para folios de pago y de factura.
contador_pagos = 0
contador_facturas = 0


def obtener_pago_o_fallar(folio_pago):
    """Busca un pago por su folio y lanza Client.PagoInexistente si no existe.
    Se extrae como función auxiliar porque la usan consultar, reembolsar y facturar."""
    if folio_pago not in pagos:
        raise Fault(
            faultcode="Client.PagoInexistente",
            faultstring=f"No existe un pago con el folio {folio_pago}."
        )
    return pagos[folio_pago]


class PagosService(ServiceBase):

    @rpc(
        Unicode(min_occurs=1, nillable=False),
        Decimal(min_occurs=1, nillable=False),
        Unicode(min_occurs=1, nillable=False),
        Unicode(min_occurs=1, nillable=False),
        _returns=Unicode
    )
    def autorizarPago(ctx, referencia, monto, moneda, tokenTarjeta):
        global contador_pagos

        # 1. El monto debe ser estrictamente mayor que cero.
        if monto <= D("0"):
            raise Fault(
                faultcode="Client.MontoInvalido",
                faultstring="El monto debe ser mayor que cero."
            )

        # 2. Solo se aceptan las divisas configuradas en el hotel.
        if moneda not in MONEDAS:
            raise Fault(
                faultcode="Client.MonedaNoSoportada",
                faultstring=f"La moneda {moneda} no está soportada."
            )

        # 3. El token debe pertenecer al catálogo de tokens de prueba.
        if tokenTarjeta not in TOKENS_VALIDOS:
            raise Fault(
                faultcode="Client.TokenInvalido",
                faultstring="El token de tarjeta no es válido."
            )

        # 4. Una misma reserva (ej. RES-1) no puede tener dos pagos APROBADO.
        for pago in pagos.values():
            if pago["referencia"] == referencia and pago["estado"] == "APROBADO":
                raise Fault(
                    faultcode="Client.PagoDuplicado",
                    faultstring=f"La referencia {referencia} ya tiene un pago aprobado."
                )

        # 5. Simulamos el rechazo bancario para fondos insuficientes o tarjeta rechazada.
        if tokenTarjeta != "tok_aprobada":
            raise Fault(
                faultcode="Client.PagoRechazado",
                faultstring="El pago fue rechazado por la pasarela."
            )

        # 6. Solo incrementamos el folio cuando el cobro es aprobado.
        contador_pagos += 1
        folio = f"PAG-{contador_pagos:06d}"

        pagos[folio] = {
            "referencia": referencia,
            "monto": monto,
            "moneda": moneda,
            "estado": "APROBADO",
            "folioFactura": None
        }

        return folio

    @rpc(
        Unicode(min_occurs=1, nillable=False),
        _returns=Unicode
    )
    def consultarPago(ctx, folioPago):
        pago = obtener_pago_o_fallar(folioPago)
        return pago["estado"]

    @rpc(
        Unicode(min_occurs=1, nillable=False),
        _returns=Boolean
    )
    def reembolsarPago(ctx, folioPago):
        # 1. Verificar que el folio exista.
        pago = obtener_pago_o_fallar(folioPago)

        # 2. No se puede reembolsar dos veces el mismo pago.
        if pago["estado"] == "REEMBOLSADO":
            raise Fault(
                faultcode="Client.PagoYaReembolsado",
                faultstring=f"El pago {folioPago} ya fue reembolsado."
            )

        # 3. Actualizar estado en memoria y devolver true.
        pago["estado"] = "REEMBOLSADO"
        return True

    @rpc(
        Unicode(min_occurs=1, nillable=False),
        Unicode(min_occurs=1, nillable=False),
        Unicode(min_occurs=1, nillable=False),
        _returns=Unicode
    )
    def emitirFactura(ctx, folioPago, rfc, razonSocial):
        global contador_facturas

        # 1. Verificar que el pago exista.
        pago = obtener_pago_o_fallar(folioPago)

        # 2. Validar el formato del RFC en mayúsculas antes de revisar reglas de estado.
        rfc_normalizado = rfc.strip().upper()
        if not PATRON_RFC.match(rfc_normalizado):
            raise Fault(
                faultcode="Client.RfcInvalido",
                faultstring=f"El RFC {rfc} no tiene un formato válido."
            )

        # 3. Solo se facturan pagos en estado APROBADO (un reembolsado no es facturable).
        if pago["estado"] != "APROBADO":
            raise Fault(
                faultcode="Client.PagoNoFacturable",
                faultstring=f"El pago {folioPago} está en estado {pago['estado']} y no puede facturarse."
            )

        # 4. Cada pago admite únicamente una factura.
        if pago["folioFactura"] is not None:
            raise Fault(
                faultcode="Client.FacturaDuplicada",
                faultstring=f"El pago {folioPago} ya cuenta con la factura {pago['folioFactura']}."
            )

        # 5. Generar folio consecutivo de factura y vincularlo al pago.
        contador_facturas += 1
        folio_factura = f"FAC-{contador_facturas:06d}"
        pago["folioFactura"] = folio_factura

        return folio_factura


# Configuración SOAP 1.1 con validación estricta de esquema mediante lxml.
application = Application(
    [PagosService],
    tns="http://hotelcolibri.mx/pagos",
    name="Pagos",
    in_protocol=Soap11(validator="lxml"),
    out_protocol=Soap11()
)

wsgi_application = WsgiApplication(application)

if __name__ == "__main__":
    server = make_server("0.0.0.0", PUERTO, wsgi_application)
    print(f"Servicio de pagos y facturación escuchando en http://localhost:{PUERTO}")
    print(f"WSDL disponible en http://localhost:{PUERTO}/?wsdl")
    print("Detener con Ctrl + C")
    server.serve_forever()