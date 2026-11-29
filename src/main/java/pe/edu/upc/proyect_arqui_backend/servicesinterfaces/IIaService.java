package pe.edu.upc.proyect_arqui_backend.servicesinterfaces;

import java.util.Map;

public interface IIaService {
    // Envia las instrucciones y el mensaje al modelo de IA, que responde un JSON
    // con la forma de "esquema". Devuelve ese JSON ya convertido en un Map.
    public Map<String, Object> generarJson(String instrucciones, String mensaje, Map<String, Object> esquema);
}
