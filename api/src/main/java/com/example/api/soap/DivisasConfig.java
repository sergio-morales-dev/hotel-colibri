// ============================================================================
// DivisasConfig.java · Configuración del cliente SOAP de divisas
// Qué es: Clase de configuración de Spring que inicializa una única instancia
//         del port SOAP de divisas con su URL y tiempos límite de espera.
// De qué depende: Clases generadas por wsimport (mx.hotelcolibri.divisas.*)
//                 y la propiedad divisas.soap.url en application.properties.
// ============================================================================
package com.example.api.soap;

import jakarta.xml.ws.BindingProvider;
import mx.hotelcolibri.divisas.Divisas;
import mx.hotelcolibri.divisas.DivisasService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DivisasConfig {

    // Se lee la URL desde application.properties para no escribir direcciones
    // fijas en el código y poder cambiar de puerto o servidor sin recompilar.
    @Value("${divisas.soap.url}")
    private String urlServicioDivisas;

    @Bean
    public Divisas divisasPort() {
        // El constructor vacío lee /wsdl/divisas.wsdl desde el classpath local;
        // así la API arranca sin fallar aunque el servicio Python esté apagado.
        DivisasService servicio = new DivisasService();
        Divisas port = servicio.getDivisas();

        // BindingProvider permite configurar el endpoint real y los timeouts
        // sobre el objeto port generado por wsimport.
        BindingProvider bp = (BindingProvider) port;
        bp.getRequestContext().put(BindingProvider.ENDPOINT_ADDRESS_PROPERTY, urlServicioDivisas);

        // Si el servicio Python está apagado o saturado, cortamos la espera en
        // 3 s al conectar y 5 s al leer respuesta para responder 503 rápido.
        bp.getRequestContext().put("com.sun.xml.ws.connect.timeout", 3000);
        bp.getRequestContext().put("com.sun.xml.ws.request.timeout", 5000);

        return port;
    }
}