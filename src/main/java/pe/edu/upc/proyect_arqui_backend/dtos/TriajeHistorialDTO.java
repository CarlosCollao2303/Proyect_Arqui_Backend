package pe.edu.upc.proyect_arqui_backend.dtos;

import java.time.LocalDateTime;

// Una consulta anterior al asistente (para el historial)
public record TriajeHistorialDTO(
        int idTriaje,
        String usuario,
        String sintomas,
        String especialidad,
        String urgencia,
        String motivo,
        String origen,
        LocalDateTime fechaRegistro
) {
}
