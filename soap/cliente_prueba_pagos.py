"""
cliente_prueba_pagos.py · Hotel Colibrí — Pruebas del servicio SOAP de pagos
===========================================================================
Ejecuta con zeep los 18 casos de prueba obligatorios directo contra el
servicio SOAP de pagos y facturación (puerto 8002) antes de integrarlo
en Spring Boot.

Requisito: pagos_service.py recién iniciado en otra terminal.
Ejecutar:  python cliente_prueba_pagos.py
"""

from decimal import Decimal

from zeep import Client
from zeep.exceptions import Fault

WSDL = "http://localhost:8002/?wsdl"


def probar(nombre, llamada, esperado):
    """Ejecuta una llamada SOAP y compara su salida con el valor o Fault esperado."""
    try:
        obtenido = llamada()
    except Fault as f:
        # zeep entrega el código como "soap11env:Client.X"; extraemos "Client.X".
        obtenido = f"Fault {f.code.split(':')[-1]}"
    ok = str(obtenido) == str(esperado)
    print(f"[{'OK ' if ok else 'ERR'}] {nombre:<46} -> {obtenido}   (esperado: {esperado})")
    return ok


def main():
    cliente = Client(WSDL)
    s = cliente.service

    casos = [
        # --- Autorización de pagos ---
        ("1. autorizarPago(RES-1, 5400 MXN, aprobada)",
         lambda: s.autorizarPago("RES-1", Decimal("5400.00"), "MXN", "tok_aprobada"),
         "PAG-000001"),
        ("2. autorizarPago(RES-2, 300 USD, aprobada)",
         lambda: s.autorizarPago("RES-2", Decimal("300.00"), "USD", "tok_aprobada"),
         "PAG-000002"),
        ("3. autorizarPago(monto 0 -> MontoInvalido)",
         lambda: s.autorizarPago("RES-3", Decimal("0.00"), "MXN", "tok_aprobada"),
         "Fault Client.MontoInvalido"),
        ("4. autorizarPago(JPY -> MonedaNoSoportada)",
         lambda: s.autorizarPago("RES-3", Decimal("1500.00"), "JPY", "tok_aprobada"),
         "Fault Client.MonedaNoSoportada"),
        ("5. autorizarPago(token -> TokenInvalido)",
         lambda: s.autorizarPago("RES-3", Decimal("1500.00"), "MXN", "tok_desconocida"),
         "Fault Client.TokenInvalido"),
        ("6. autorizarPago(RES-1 -> PagoDuplicado)",
         lambda: s.autorizarPago("RES-1", Decimal("5400.00"), "MXN", "tok_aprobada"),
         "Fault Client.PagoDuplicado"),
        ("7. autorizarPago(fondos_insuf -> Rechazado)",
         lambda: s.autorizarPago("RES-3", Decimal("1500.00"), "MXN", "tok_fondos_insuficientes"),
         "Fault Client.PagoRechazado"),
        ("8. autorizarPago(rechazada -> PagoRechazado)",
         lambda: s.autorizarPago("RES-3", Decimal("1500.00"), "MXN", "tok_rechazada"),
         "Fault Client.PagoRechazado"),

        # --- Consulta de pagos ---
        ("9. consultarPago(PAG-000001 -> APROBADO)",
         lambda: s.consultarPago("PAG-000001"),
         "APROBADO"),
        ("10. consultarPago(PAG-999999 -> Inexistente)",
         lambda: s.consultarPago("PAG-999999"),
         "Fault Client.PagoInexistente"),

        # --- Facturación ---
        ("11. emitirFactura(PAG-000001 -> FAC-000001)",
         lambda: s.emitirFactura("PAG-000001", "XAXX010101000", "Ana Torres"),
         "FAC-000001"),
        ("12. emitirFactura(PAG-000001 -> Duplicada)",
         lambda: s.emitirFactura("PAG-000001", "XAXX010101000", "Ana Torres"),
         "Fault Client.FacturaDuplicada"),
        ("13. emitirFactura(RFC ABC123 -> RfcInvalido)",
         lambda: s.emitirFactura("PAG-000001", "ABC123", "Ana Torres"),
         "Fault Client.RfcInvalido"),
        ("14. emitirFactura(PAG-999999 -> Inexistente)",
         lambda: s.emitirFactura("PAG-999999", "XAXX010101000", "Ana Torres"),
         "Fault Client.PagoInexistente"),

        # --- Reembolsos y bloqueo de facturación posterior ---
        ("15. reembolsarPago(PAG-000002 -> True)",
         lambda: s.reembolsarPago("PAG-000002"),
         "True"),
        ("16. consultarPago(PAG-000002 -> REEMBOLSADO)",
         lambda: s.consultarPago("PAG-000002"),
         "REEMBOLSADO"),
        ("17. reembolsarPago(PAG-000002 -> YaReembolsado)",
         lambda: s.reembolsarPago("PAG-000002"),
         "Fault Client.PagoYaReembolsado"),
        ("18. emitirFactura(PAG-000002 -> NoFacturable)",
         lambda: s.emitirFactura("PAG-000002", "XAXX010101000", "Carlos Ruiz"),
         "Fault Client.PagoNoFacturable"),
    ]

    resultados = [probar(*caso) for caso in casos]
    print(f"\n{sum(resultados)} de {len(resultados)} pruebas correctas")


if __name__ == "__main__":
    main()