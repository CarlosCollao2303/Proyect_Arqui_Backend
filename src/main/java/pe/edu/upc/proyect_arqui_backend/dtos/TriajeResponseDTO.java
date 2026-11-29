package pe.edu.upc.proyect_arqui_backend.dtos;

import java.time.LocalDateTime;
import java.util.List;

// Resultado del asistente: especialidad sugerida, urgencia, explicacion y los
// medicos activos de esa especialidad para poder agendar la cita.
// fueraDeTema = true cuando el mensaje no era sobre sintomas: en ese caso solo
// viene el mensaje de rechazo en "motivo" y el resto va vacio.
public record TriajeResponseDTO(
        int idTriaje,
        Integer idEspecialidad,
        String especialidad,
        String urgencia,
        String motivo,
        List<String> recomendaciones,
        String aviso,
        String origen,
        List<MedicoPorEspecialidadDTO> medicos,
        LocalDateTime fechaRegistro,
        boolean fueraDeTema
) {
}
