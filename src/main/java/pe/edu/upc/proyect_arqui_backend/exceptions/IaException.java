package pe.edu.upc.proyect_arqui_backend.exceptions;

// Se lanza cuando no se pudo consultar el modelo de IA (API key sin configurar,
// servicio caido, respuesta que no se puede leer, etc.).
public class IaException extends RuntimeException {
    public IaException(String message) {
        super(message);
    }
}
