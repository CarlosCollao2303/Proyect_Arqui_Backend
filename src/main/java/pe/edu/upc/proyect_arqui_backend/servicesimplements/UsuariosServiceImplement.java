package pe.edu.upc.proyect_arqui_backend.servicesimplements;

import pe.edu.upc.proyect_arqui_backend.entities.Usuarios;
import pe.edu.upc.proyect_arqui_backend.repositories.IUsuariosRepository;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.IUsuariosService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class UsuariosServiceImplement implements IUsuariosService {

    private final IUsuariosRepository uR;

    public UsuariosServiceImplement(IUsuariosRepository uR) {
        this.uR = uR;
    }

    @Override
    public void insert(Usuarios u) {
        uR.save(u);
    }

    @Override
    public void delete(int id) {
        uR.deleteById(id);
    }

    @Override
    public void update(Usuarios u) {
        uR.save(u);
    }

    @Override
    public List<Usuarios> list() {
        return uR.findAll();
    }

    @Override
    public Optional<Usuarios> listId(int id) {
        return uR.findById(id);
    }

    @Override
    public Optional<Usuarios> listByCorreo(String correo) {
        return uR.findByCorreo(correo);
    }

    @Override
    public boolean existsByRol(int idRol) {
        return uR.existsByRolIdRol(idRol);
    }

    @Override
    public boolean existsByCorreo(String correo) {
        return uR.existsByCorreoIgnoreCase(correo);    }

    @Override
    public boolean existsByCorreoEnOtroUsuario(String correo, int idUsuario) {
        return uR.existsByCorreoIgnoreCaseAndIdUsuarioNot(correo, idUsuario);
    }

    @Override
    public boolean existsByDni(String dni) {
        return uR.existsByDni(dni);
    }

    @Override
    public List<Usuarios> listByRol(String nombreRol) {
        return uR.findByRol_NombreOrderByApellidosAscNombresAsc(nombreRol);
    }

    @Override
    public List<Usuarios> listPacientesDelMedico(String correoMedico) {
        return uR.findPacientesDelMedico(correoMedico);
    }

    @Override
    public List<Usuarios> buscarPorNombreODni(String texto, String rol) {
        return uR.buscarPorNombreODni(texto, rol);
    }
}
