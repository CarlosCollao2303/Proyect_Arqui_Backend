package pe.edu.upc.proyect_arqui_backend.servicesinterfaces;

import pe.edu.upc.proyect_arqui_backend.dtos.TriajeRequestDTO;
import pe.edu.upc.proyect_arqui_backend.dtos.TriajeResponseDTO;
import pe.edu.upc.proyect_arqui_backend.entities.Triajes;

import java.util.List;

public interface ITriajeService {
    public TriajeResponseDTO analizar(String correo, TriajeRequestDTO dto);
    public List<Triajes> listByCorreo(String correo);
    public List<Triajes> list();
}
