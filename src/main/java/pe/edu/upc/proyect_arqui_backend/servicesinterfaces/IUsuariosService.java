package pe.edu.upc.proyect_arqui_backend.servicesinterfaces;

import pe.edu.upc.proyect_arqui_backend.entities.Usuarios;

import java.util.List;
import java.util.Optional;

public interface IUsuariosService {
    public void insert(Usuarios u);
    public void delete(int id);
    public void update(Usuarios u);
    public List<Usuarios> list();
    public Optional<Usuarios> listId(int id);
    public Optional<Usuarios> listByCorreo(String correo);
    public boolean existsByRol(int idRol);
    public boolean existsByCorreo(String correo);
    public boolean existsByCorreoEnOtroUsuario(String correo, int idUsuario);
    public boolean existsByDni(String dni);
    public List<Usuarios> listByRol(String nombreRol);
    public List<Usuarios> listPacientesDelMedico(String correoMedico);
    public List<Usuarios> buscarPorNombreODni(String texto, String rol);
}
