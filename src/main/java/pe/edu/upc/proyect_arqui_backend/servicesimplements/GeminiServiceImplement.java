package pe.edu.upc.proyect_arqui_backend.servicesimplements;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import pe.edu.upc.proyect_arqui_backend.exceptions.IaException;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.IIaService;

import java.io.IOException;
import java.util.List;
import java.util.Map;

// Consulta a Gemini (API generateContent). Se le pide que responda SOLO un JSON
// con el esquema indicado (responseMimeType + responseSchema), asi no hay que
// "adivinar" el texto que devuelve el modelo.
// Si Gemini esta saturado (503) o limita las peticiones (429), se reintenta y,
// si sigue fallando (o tarda demasiado), se usa el modelo de respaldo.
@Service
public class GeminiServiceImplement implements IIaService {

    private static final Logger log = LoggerFactory.getLogger(GeminiServiceImplement.class);

    private static final int INTENTOS_POR_MODELO = 2;
    private static final long ESPERA_ENTRE_INTENTOS_MS = 800;

    private final RestClient iaRestClient;
    private final String apiKey;
    private final String modelo;
    private final String modeloRespaldo;

    public GeminiServiceImplement(@Qualifier("iaRestClient") RestClient iaRestClient,
                                  @Value("${ia.api-key:}") String apiKey,
                                  @Value("${ia.modelo:gemini-flash-lite-latest}") String modelo,
                                  @Value("${ia.modelo-respaldo:gemini-flash-latest}") String modeloRespaldo) {
        this.iaRestClient = iaRestClient;
        this.apiKey = apiKey;
        this.modelo = modelo;
        this.modeloRespaldo = modeloRespaldo;
    }

    @Override
    public Map<String, Object> generarJson(String instrucciones, String mensaje, Map<String, Object> esquema) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IaException(
                    "No se configuro la API key de Gemini (variable de entorno GEMINI_API_KEY)"
            );
        }

        Map<String, Object> cuerpo = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", instrucciones))),
                "contents", List.of(Map.of(
                        "role", "user",
                        "parts", List.of(Map.of("text", mensaje))
                )),
                "generationConfig", Map.of(
                        // Respuestas mas estables: para clasificar no queremos creatividad
                        "temperature", 0.2,
                        "responseMimeType", "application/json",
                        "responseSchema", esquema
                )
        );

        String texto = extraerTexto(consultarConReintentos(cuerpo));
        try {
            return JsonParserFactory.getJsonParser().parseMap(texto);
        } catch (IllegalArgumentException e) {
            // JsonParseException (texto que no es JSON) tambien es una IllegalArgumentException
            throw new IaException("El asistente de IA respondio en un formato que no se pudo leer");
        }
    }

    // Prueba el modelo principal y luego el de respaldo, con reintentos solo
    // cuando el error es temporal (servicio saturado o demasiadas peticiones)
    private Map<?, ?> consultarConReintentos(Map<String, Object> cuerpo) {
        List<String> modelos = modeloRespaldo == null || modeloRespaldo.isBlank() || modeloRespaldo.equals(modelo)
                ? List.of(modelo)
                : List.of(modelo, modeloRespaldo);

        for (String m : modelos) {
            intentos:
            for (int intento = 1; intento <= INTENTOS_POR_MODELO; intento++) {
                try {
                    return consultar(m, cuerpo);
                } catch (RestClientResponseException e) {
                    int codigo = e.getStatusCode().value();
                    log.warn("Gemini ({}) respondio {} en el intento {}: {}", m, codigo, intento, e.getResponseBodyAsString());
                    if (codigo == 400 || codigo == 401 || codigo == 403) {
                        throw new IaException("La API key de Gemini no es valida o no tiene permisos (error " + codigo + ")");
                    }
                    if (!esErrorTemporal(codigo)) {
                        throw new IaException("No se pudo consultar el asistente de IA (error " + codigo + ")");
                    }
                    esperar(intento);
                } catch (RestClientException e) {
                    if (!esErrorDeConexion(e)) {
                        log.error("Error al consultar Gemini ({})", m, e);
                        throw new IaException("No se pudo consultar el asistente de IA. Intenta de nuevo en unos segundos.");
                    }
                    // Corte de conexion o demora (timeout), ya sea al enviar o al leer la
                    // respuesta: se pasa directo al modelo de respaldo, porque reintentar el
                    // mismo modelo solo haria esperar mas
                    log.warn("Gemini ({}) no respondio a tiempo en el intento {}: {}", m, intento, e.getMessage());
                    break intentos;
                }
            }
        }
        throw new IaException("El asistente de IA esta muy solicitado en este momento. Intenta de nuevo en unos segundos.");
    }

    private Map<?, ?> consultar(String modeloUsado, Map<String, Object> cuerpo) {
        return iaRestClient.post()
                .uri("/models/{modelo}:generateContent", modeloUsado)
                // La key va en una cabecera y no en la URL, para que no quede en los logs
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo)
                .retrieve()
                .body(Map.class);
    }

    // Timeout o conexion cortada: puede venir como ResourceAccessException o, si
    // falla mientras se lee la respuesta, como otra RestClientException con una
    // IOException (por ejemplo SocketTimeoutException) como causa
    private boolean esErrorDeConexion(RestClientException e) {
        if (e instanceof ResourceAccessException) {
            return true;
        }
        for (Throwable causa = e.getCause(); causa != null; causa = causa.getCause()) {
            if (causa instanceof IOException) {
                return true;
            }
        }
        return false;
    }

    // 429: demasiadas peticiones / 500, 503, 504: el servicio de Google fallo o esta saturado
    private boolean esErrorTemporal(int codigo) {
        return codigo == 429 || codigo == 500 || codigo == 503 || codigo == 504;
    }

    private void esperar(int intento) {
        try {
            Thread.sleep(ESPERA_ENTRE_INTENTOS_MS * intento);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IaException("Se interrumpio la consulta al asistente de IA");
        }
    }

    // La respuesta viene en candidates[0].content.parts[0].text
    private String extraerTexto(Map<?, ?> respuesta) {
        try {
            List<?> candidatos = (List<?>) respuesta.get("candidates");
            Map<?, ?> contenido = (Map<?, ?>) ((Map<?, ?>) candidatos.get(0)).get("content");
            List<?> partes = (List<?>) contenido.get("parts");
            String texto = (String) ((Map<?, ?>) partes.get(0)).get("text");
            if (texto == null || texto.isBlank()) {
                throw new IaException("El asistente de IA no devolvio una respuesta");
            }
            return texto;
        } catch (NullPointerException | ClassCastException | IndexOutOfBoundsException e) {
            // Por ejemplo, cuando Gemini bloquea la respuesta por sus filtros de seguridad
            throw new IaException("El asistente de IA no devolvio una respuesta");
        }
    }
}
