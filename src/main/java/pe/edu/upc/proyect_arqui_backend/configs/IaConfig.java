package pe.edu.upc.proyect_arqui_backend.configs;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

// Cliente HTTP para la API de Gemini (Google AI). La API key sale de la propiedad
// ia.api-key (variable de entorno GEMINI_API_KEY). Igual que con Resend, si esta
// vacia la app arranca normal: el error aparece recien al usar el asistente.
@Configuration
public class IaConfig {
    @Value("${ia.url:https://generativelanguage.googleapis.com/v1beta}")
    private String url;

    @Bean
    public RestClient iaRestClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(10));
        // Si el modelo tarda mas que esto, se pasa al modelo de respaldo
        requestFactory.setReadTimeout(Duration.ofSeconds(25));

        return RestClient.builder()
                .baseUrl(url)
                .requestFactory(requestFactory)
                .build();
    }
}
