package pe.edu.upc.proyect_arqui_backend.controllers;

import jakarta.validation.Valid;
import pe.edu.upc.proyect_arqui_backend.dtos.UsuariosDTO;
import pe.edu.upc.proyect_arqui_backend.entities.Especialidades;
import pe.edu.upc.proyect_arqui_backend.entities.Roles;
import pe.edu.upc.proyect_arqui_backend.entities.Usuarios;
import pe.edu.upc.proyect_arqui_backend.exceptions.BadRequestException;
import pe.edu.upc.proyect_arqui_backend.exceptions.ResourceNotFoundException;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.IEspecialidadesService;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.IRolesService;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.IUsuariosService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/usuarios")
public class UsuariosController {

    private final IUsuariosService uS;
    private final IRolesService rS;
    private final IEspecialidadesService eS;
    private final PasswordEncoder passwordEncoder;

    public UsuariosController(IUsuariosService uS, IRolesService rS, IEspecialidadesService eS,
                              PasswordEncoder passwordEncoder) {
        this.uS = uS;
        this.rS = rS;
        this.eS = eS;
        this.passwordEncoder = passwordEncoder;
    }

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('MEDICO')")
    @GetMapping("/Listar")
    public ResponseEntity<List<UsuariosDTO>> listar() {
        List<UsuariosDTO> lista = uS.list()
                .stream()
                .map(this::convertirADTO)
                .toList();

        return ResponseEntity.ok(lista);
    }

    // Todos los pacientes: para los formularios y para la opcion "Todos los pacientes" del medico.
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('MEDICO')")
    @GetMapping("/pacientes")
    public ResponseEntity<List<UsuariosDTO>> listarPacientes() {
        return ResponseEntity.ok(convertirLista(uS.listByRol("PACIENTE")));
    }

    // Los pacientes asignados al medico logueado (los que tienen citas con el).
    // El medico sale del token, asi que nadie puede pedir los pacientes de otro.
    @PreAuthorize("hasAuthority('MEDICO')")
    @GetMapping("/mis-pacientes")
    public ResponseEntity<List<UsuariosDTO>> listarMisPacientes(Authentication auth) {
        return ResponseEntity.ok(convertirLista(uS.listPacientesDelMedico(auth.getName())));
    }

    // Los medicos, para elegir uno al registrar citas o detalles del historial.
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('MEDICO')")
    @GetMapping("/medicos")
    public ResponseEntity<List<UsuariosDTO>> listarMedicos() {
        return ResponseEntity.ok(convertirLista(uS.listByRol("MEDICO")));
    }

    // Datos del usuario logueado. El front lo usa, por ejemplo, para poner al medico
    // como autor de lo que registra sin tener que buscarlo por id.
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('MEDICO') or hasAuthority('PACIENTE')")
    @GetMapping("/perfil")
    public ResponseEntity<UsuariosDTO> perfil(Authentication auth) {
        Usuarios usuario = uS.listByCorreo(auth.getName())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "No existe el usuario con el correo: " + auth.getName()
                        )
                );

        return ResponseEntity.ok(convertirADTO(usuario));
    }

    // Busca por nombre o DNI. El ADMIN busca entre todos los usuarios; el MEDICO solo
    // entre los pacientes, porque es lo unico que puede ver en su listado.
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('MEDICO')")
    @GetMapping("/Buscar")
    public ResponseEntity<List<UsuariosDTO>> buscar(@RequestParam String texto, Authentication auth) {
        if (texto.isBlank()) {
            throw new BadRequestException("Escribe un nombre o un DNI para buscar");
        }

        String rol = tieneRol(auth, "ADMIN") ? null : "PACIENTE";

        return ResponseEntity.ok(convertirLista(uS.buscarPorNombreODni(texto.trim(), rol)));
    }

    // ADMIN y MEDICO ven a cualquiera; un PACIENTE solo a si mismo.
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('MEDICO') or hasAuthority('PACIENTE')")
    @GetMapping("/ListarPorId/{id}")
    public ResponseEntity<UsuariosDTO> listarPorId(@PathVariable int id, Authentication auth) {
        Usuarios usuario = uS.listId(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "No existe un usuario con el id: " + id
                        )
                );

        if (auth != null && !tieneRol(auth, "ADMIN") && !tieneRol(auth, "MEDICO")) {
            verificarQueEsElMismo(usuario, auth);
        }

        return ResponseEntity.ok(convertirADTO(usuario));
    }

    // El registro publico siempre crea pacientes. Un ADMIN puede elegir el rol;
    // las especialidades se asignan despues y solo a medicos.
    // permitAll: es el registro publico (tambien esta abierto en SecurityConfig).
    @PreAuthorize("permitAll()")
    @PostMapping("/Registrar")
    public ResponseEntity<UsuariosDTO> registrar(@Valid @RequestBody UsuariosDTO dto, Authentication auth) {
        // La contrasena no lleva @NotBlank en el DTO (el PUT puede omitirla),
        // asi que al registrar se exige aqui para no llamar a encode(null).
        if (dto.getContrasenaHash() == null || dto.getContrasenaHash().isBlank()) {
            throw new BadRequestException("La contrasena es obligatoria para registrar un usuario");
        }
        // HU-03 (T-04): no se permite registrar dos usuarios con el mismo correo.
        String correo = dto.getCorreo().trim();
        if (uS.existsByCorreo(correo)) {
            throw new BadRequestException("Ya existe un usuario registrado con el correo: " + correo);
        }
        // Tampoco se permiten dos cuentas con el mismo DNI.
        String dni = dto.getDni().trim();
        if (uS.existsByDni(dni)) {
            throw new BadRequestException("Ya existe un usuario registrado con el DNI: " + dni);
        }
        boolean esAdmin = tieneRol(auth, "ADMIN");

        Roles rol;
        if (esAdmin) {
            rol = obtenerRol(dto.getIdRol());
        } else {
            rol = rS.listByNombre("PACIENTE")
                    .orElseThrow(() ->
                            new ResourceNotFoundException("No existe el rol PACIENTE")
                    );
        }

        Usuarios usuario = new Usuarios();
        usuario.setRol(rol);
        usuario.setEspecialidad(null);
        usuario.setNombres(dto.getNombres());
        usuario.setApellidos(dto.getApellidos());
        usuario.setDni(dni);
        usuario.setTelefono(dto.getTelefono());
        usuario.setCorreo(correo);
        usuario.setContrasenaHash(passwordEncoder.encode(dto.getContrasenaHash()));
        // La colegiatura es solo de medicos: en el auto-registro (paciente) se ignora.
        usuario.setColegiatura(esAdmin ? dto.getColegiatura() : null);
        usuario.setRegionUbicacion(dto.getRegionUbicacion());
        // Un auto-registro queda activo; solo el ADMIN puede crear cuentas desactivadas.
        usuario.setEstado(esAdmin ? dto.isEstado() : true);

        uS.insert(usuario);

        UsuariosDTO responseDTO = convertirADTO(usuario);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(usuario.getIdUsuario())
                .toUri();

        return ResponseEntity
                .created(location)
                .body(responseDTO);
    }

    // ADMIN edita a cualquiera. Los demas solo su propio usuario, y sin poder
    // cambiarse rol, especialidad ni estado.
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('MEDICO') or hasAuthority('PACIENTE')")
    @PutMapping("/Actualizar")
    public ResponseEntity<UsuariosDTO> actualizar(@Valid @RequestBody UsuariosDTO dto, Authentication auth) {
        Optional<Usuarios> existente = uS.listId(dto.getIdUsuario());

        if (existente.isEmpty()) {
            throw new ResourceNotFoundException(
                    "No existe un usuario con el id: " + dto.getIdUsuario()
            );
        }

        Usuarios usuario = existente.get();
        boolean esAdmin = tieneRol(auth, "ADMIN");

        if (esAdmin) {
            usuario.setRol(obtenerRol(dto.getIdRol()));
            usuario.setEspecialidad(obtenerEspecialidad(dto.getIdEspecialidad()));
            usuario.setEstado(dto.isEstado());
        } else if (auth != null) {
            verificarQueEsElMismo(usuario, auth);
        }

        // HU-03 (T-04): el correo no puede pertenecer a otro usuario.
        String correo = dto.getCorreo().trim();
        if (uS.existsByCorreoEnOtroUsuario(correo, usuario.getIdUsuario())) {
            throw new BadRequestException("El correo " + correo + " ya esta en uso por otro usuario");
        }
        usuario.setNombres(dto.getNombres());
        usuario.setApellidos(dto.getApellidos());
        usuario.setDni(dto.getDni());
        usuario.setTelefono(dto.getTelefono());
        usuario.setCorreo(correo);
        // Solo se re-encripta si el cliente mando una contrasena nueva; si viene vacia
        // se conserva la que ya tenia. Sin esto, un PUT normal re-hashearia el hash.
        if (dto.getContrasenaHash() != null && !dto.getContrasenaHash().isBlank()) {
            usuario.setContrasenaHash(passwordEncoder.encode(dto.getContrasenaHash()));
        }

        usuario.setColegiatura(dto.getColegiatura());
        usuario.setRegionUbicacion(dto.getRegionUbicacion());

        uS.update(usuario);

        UsuariosDTO responseDTO = convertirADTO(usuario);

        return ResponseEntity.ok(responseDTO);
    }

    // Cambia solo el rol de un usuario, sin tener que mandar todos sus datos como en
    // /Actualizar. Un ADMIN no puede cambiarse su propio rol para no quitarse el acceso.
    @PreAuthorize("hasAuthority('ADMIN')")
    @PutMapping("/AsignarRol/{idUsuario}/{idRol}")
    public ResponseEntity<UsuariosDTO> asignarRol(@PathVariable int idUsuario, @PathVariable int idRol,
                                                  Authentication auth) {
        Usuarios usuario = uS.listId(idUsuario)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "No existe un usuario con el id: " + idUsuario
                        )
                );

        if (auth != null && usuario.getCorreo().equals(auth.getName())) {
            throw new BadRequestException("No puedes cambiar tu propio rol");
        }

        usuario.setRol(obtenerRol(idRol));

        uS.update(usuario);

        return ResponseEntity.ok(convertirADTO(usuario));
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @PutMapping("/AsignarEspecialidad/{idUsuario}/{idEspecialidad}")
    public ResponseEntity<UsuariosDTO> asignarEspecialidad(
            @PathVariable int idUsuario,
            @PathVariable int idEspecialidad) {
        Usuarios usuario = uS.listId(idUsuario)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "No existe un usuario con el id: " + idUsuario
                        )
                );

        if (!"MEDICO".equals(usuario.getRol().getNombre())) {
            throw new BadRequestException("Solo se puede asignar especialidad a un medico");
        }

        usuario.setEspecialidad(obtenerEspecialidad(idEspecialidad));
        uS.update(usuario);

        return ResponseEntity.ok(convertirADTO(usuario));
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable int id) {
        Usuarios usuario = uS.listId(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "No existe un usuario con el id: " + id
                        )
                );

        uS.delete(usuario.getIdUsuario());
        return ResponseEntity.noContent().build();
    }

    private Roles obtenerRol(Integer idRol) {
        if (idRol == null) {
            throw new BadRequestException("El id del rol es obligatorio");
        }

        return rS.listId(idRol)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "No existe el rol con el id: " + idRol
                        )
                );
    }

    // auth es null cuando la peticion no trae token (registro publico).
    private boolean tieneRol(Authentication auth, String rol) {
        return auth != null && auth.getAuthorities()
                .stream()
                .anyMatch(a -> a.getAuthority().equals(rol));
    }

    // El subject del JWT es el correo (ver JwtTokenService).
    private void verificarQueEsElMismo(Usuarios usuario, Authentication auth) {
        if (!usuario.getCorreo().equals(auth.getName())) {
            throw new AccessDeniedException("Solo puedes acceder a tu propio usuario");
        }
    }

    private Especialidades obtenerEspecialidad(Integer idEspecialidad) {
        if (idEspecialidad == null) {
            return null;
        }

        return eS.listId(idEspecialidad)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "No existe la especialidad con el id: " + idEspecialidad
                        )
                );
    }

    private List<UsuariosDTO> convertirLista(List<Usuarios> usuarios) {
        return usuarios.stream()
                .map(this::convertirADTO)
                .toList();
    }

    private UsuariosDTO convertirADTO(Usuarios usuario) {
        UsuariosDTO dto = new UsuariosDTO();
        dto.setIdUsuario(usuario.getIdUsuario());
        dto.setIdRol(usuario.getRol().getIdRol());
        dto.setIdEspecialidad(
                usuario.getEspecialidad() != null
                        ? usuario.getEspecialidad().getIdEspecialidad()
                        : null
        );
        dto.setNombres(usuario.getNombres());
        dto.setApellidos(usuario.getApellidos());
        dto.setDni(usuario.getDni());
        dto.setTelefono(usuario.getTelefono());
        dto.setCorreo(usuario.getCorreo());
        // La contrasena no se copia al DTO: es WRITE_ONLY y nunca sale en las respuestas.
        dto.setColegiatura(usuario.getColegiatura());
        dto.setRegionUbicacion(usuario.getRegionUbicacion());
        dto.setEstado(usuario.isEstado());
        return dto;
    }
}
