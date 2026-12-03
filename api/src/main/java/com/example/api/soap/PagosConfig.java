// ============================================================================
// PagosConfig.java · Configuración del cliente SOAP de pagos y facturación
// Qué es: Clase de configuración de Spring que crea una única instancia
//         del port SOAP de pagos con su URL y tiempos límite de espera.
// De qué depende: Clases generadas por wsimport (mx.hotelcolibri.pagos.*)
//                 y la propiedad pagos.soap.url en application.properties.
// ============================================================================
package com.example.api.soap;

import jakarta.xml.ws.BindingProvider;
import mx.hotelcolibri.pagos.Pagos;
import mx.hotelcolibri.pagos.PagosService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PagosConfig {

    @Value("${pagos.soap.url}")
    private String urlServicioPagos;

    @Bean
    public Pagos pagosPort() {
        // Lee /wsdl/pagos.wsdl desde el classpath local para que la API
        // arranque sin fallar aunque el servicio Python esté apagado.
        PagosService servicio = new PagosService();
        Pagos port = servicio.getPagos();

        BindingProvider bp = (BindingProvider) port;
        bp.getRequestContext().put(BindingProvider.ENDPOINT_ADDRESS_PROPERTY, urlServicioPagos);
        bp.getRequestContext().put("com.sun.xml.ws.connect.timeout", 3000);
        bp.getRequestContext().put("com.sun.xml.ws.request.timeout", 5000);

        return port;
    }
}