package pe.edu.upc.proyect_arqui_backend.controllers;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import pe.edu.upc.proyect_arqui_backend.dtos.TriajeHistorialDTO;
import pe.edu.upc.proyect_arqui_backend.dtos.TriajeRequestDTO;
import pe.edu.upc.proyect_arqui_backend.dtos.TriajeResponseDTO;
import pe.edu.upc.proyect_arqui_backend.entities.Triajes;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.ITriajeService;

import java.util.List;

// Asistente de sintomas con IA: orienta al paciente sobre que especialidad
// consultar y con que urgencia, antes de agendar una cita.
@RestController
@RequestMapping("/api/triaje")
public class TriajeController {
    private final ITriajeService tS;

    public TriajeController(ITriajeService tS) {
        this.tS = tS;
    }

    // El usuario sale del token (subject del JWT), no del request
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('MEDICO') or hasAuthority('PACIENTE')")
    @PostMapping("/Analizar")
    public ResponseEntity<TriajeResponseDTO> analizar(@Valid @RequestBody TriajeRequestDTO dto, Authentication auth) {
        return ResponseEntity.ok(tS.analizar(correo(auth), dto));
    }

    // Historial de consultas del usuario logueado
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('MEDICO') or hasAuthority('PACIENTE')")
    @GetMapping("/mis-consultas")
    public ResponseEntity<List<TriajeHistorialDTO>> misConsultas(Authentication auth) {
        List<TriajeHistorialDTO> lista = tS.listByCorreo(correo(auth))
                .stream()
                .map(this::convertirADTO)
                .toList();

        return ResponseEntity.ok(lista);
    }

    // Todas las consultas (para que el administrador revise como responde el asistente)
    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/Listar")
    public ResponseEntity<List<TriajeHistorialDTO>> listar() {
        List<TriajeHistorialDTO> lista = tS.list()
                .stream()
                .map(this::convertirADTO)
                .toList();

        return ResponseEntity.ok(lista);
    }

    private String correo(Authentication auth) {
        return auth == null ? null : auth.getName();
    }

    private TriajeHistorialDTO convertirADTO(Triajes t) {
        return new TriajeHistorialDTO(
                t.getIdTriaje(),
                t.getUsuario().getNombres() + " " + t.getUsuario().getApellidos(),
                t.getSintomas(),
                t.getEspecialidad() == null ? null : t.getEspecialidad().getNombre(),
                t.getUrgencia(),
                t.getMotivo(),
                t.getOrigen(),
                t.getFechaRegistro()
        );
    }
}
