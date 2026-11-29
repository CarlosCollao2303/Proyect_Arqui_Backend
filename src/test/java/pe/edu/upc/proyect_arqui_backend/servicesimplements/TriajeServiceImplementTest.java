package pe.edu.upc.proyect_arqui_backend.servicesimplements;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.edu.upc.proyect_arqui_backend.dtos.MedicoPorEspecialidadDTO;
import pe.edu.upc.proyect_arqui_backend.dtos.TriajeRequestDTO;
import pe.edu.upc.proyect_arqui_backend.dtos.TriajeResponseDTO;
import pe.edu.upc.proyect_arqui_backend.entities.Especialidades;
import pe.edu.upc.proyect_arqui_backend.entities.Roles;
import pe.edu.upc.proyect_arqui_backend.entities.Triajes;
import pe.edu.upc.proyect_arqui_backend.entities.Usuarios;
import pe.edu.upc.proyect_arqui_backend.exceptions.IaException;
import pe.edu.upc.proyect_arqui_backend.exceptions.ResourceNotFoundException;
import pe.edu.upc.proyect_arqui_backend.repositories.IEspecialidadesRepository;
import pe.edu.upc.proyect_arqui_backend.repositories.ITriajesRepository;
import pe.edu.upc.proyect_arqui_backend.repositories.IUsuariosRepository;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.IEspecialidadesService;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.IIaService;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TriajeServiceImplementTest {

    @Mock
    private IIaService iaService;
    @Mock
    private ITriajesRepository tR;
    @Mock
    private IUsuariosRepository uR;
    @Mock
    private IEspecialidadesRepository eR;
    @Mock
    private IEspecialidadesService eS;

    private TriajeServiceImplement service;

    private final Especialidades general = new Especialidades(1, "Medicina General");
    private final Especialidades cardio = new Especialidades(2, "Cardiología");
    private final Especialidades derma = new Especialidades(3, "Dermatología");

    private final Usuarios ana = new Usuarios(1, new Roles(3, "PACIENTE"), null, "Ana", "Torres", "12345678",
            "999999999", "ana@mail.com", "hash", null, null, true);

    @BeforeEach
    void setUp() {
        service = new TriajeServiceImplement(iaService, tR, uR, eR, eS);
        lenient().when(uR.findByCorreo("ana@mail.com")).thenReturn(Optional.of(ana));
        lenient().when(eR.findAll()).thenReturn(List.of(general, cardio, derma));
    }

    private TriajeRequestDTO pedido(String sintomas) {
        TriajeRequestDTO dto = new TriajeRequestDTO();
        dto.setSintomas(sintomas);
        dto.setDuracion("3 dias");
        dto.setEdad(30);
        return dto;
    }

    private void iaResponde(Object idEspecialidad, String urgencia) {
        when(iaService.generarJson(anyString(), anyString(), anyMap())).thenReturn(Map.of(
                "idEspecialidad", idEspecialidad,
                "urgencia", urgencia,
                "motivo", "Las manchas y la picazon en la piel las evalua un dermatologo.",
                "recomendaciones", List.of("Evita rascarte", "Usa ropa de algodon")
        ));
    }

    @Test
    void analizar_iaSugiereEspecialidad_devuelveEspecialidadUrgenciaYMedicos() {
        iaResponde(3, "BAJA");
        List<MedicoPorEspecialidadDTO> medicos = List.of(new MedicoPorEspecialidadDTO(7, "Eva", "Diaz", "Dermatología"));
        when(eS.listMedicosByEspecialidadId(3)).thenReturn(medicos);

        TriajeResponseDTO r = service.analizar("ana@mail.com", pedido("Tengo manchas rojas en el brazo que me pican"));

        assertEquals(3, r.idEspecialidad());
        assertEquals("Dermatología", r.especialidad());
        assertEquals("BAJA", r.urgencia());
        assertEquals(Triajes.ORIGEN_IA, r.origen());
        assertEquals(2, r.recomendaciones().size());
        assertEquals(medicos, r.medicos());
        assertNotNull(r.aviso());
        assertNotNull(r.fechaRegistro());
    }

    @Test
    void analizar_guardaLaConsultaConElUsuarioDelToken() {
        iaResponde(3, "MEDIA");

        service.analizar("ana@mail.com", pedido("Tengo manchas rojas en el brazo que me pican"));

        ArgumentCaptor<Triajes> captor = ArgumentCaptor.forClass(Triajes.class);
        verify(tR).save(captor.capture());
        Triajes guardado = captor.getValue();
        assertEquals(ana, guardado.getUsuario());
        assertEquals(derma, guardado.getEspecialidad());
        assertEquals("MEDIA", guardado.getUrgencia());
        assertTrue(guardado.getRecomendaciones().contains("Evita rascarte"));
    }

    @Test
    void analizar_signoDeAlarma_respondeEmergenciaSinLlamarALaIa() {
        TriajeResponseDTO r = service.analizar("ana@mail.com", pedido("Tengo un DOLOR EN EL PECHO muy fuerte desde hace una hora"));

        assertEquals(Triajes.URGENCIA_EMERGENCIA, r.urgencia());
        assertEquals(Triajes.ORIGEN_ALARMA, r.origen());
        assertNull(r.idEspecialidad());
        assertTrue(r.medicos().isEmpty());
        assertTrue(r.recomendaciones().get(0).contains("SAMU"));
        verify(iaService, never()).generarJson(anyString(), anyString(), anyMap());
        verify(tR).save(any(Triajes.class));
    }

    @Test
    void buscarSignoDeAlarma_ignoraTildesYMayusculas() {
        assertEquals("dificultad para respirar",
                TriajeServiceImplement.buscarSignoDeAlarma("Siento DIFICULTAD PARA RESPIRAR al caminar"));
        assertEquals("convulsion", TriajeServiceImplement.buscarSignoDeAlarma("Mi hijo tuvo una convulsión"));
        assertNull(TriajeServiceImplement.buscarSignoDeAlarma("Me duele la garganta y tengo tos"));
    }

    @Test
    void analizar_iaInventaUnaEspecialidad_usaMedicinaGeneral() {
        iaResponde(99, "BAJA");

        TriajeResponseDTO r = service.analizar("ana@mail.com", pedido("Me siento cansada todo el dia"));

        assertEquals(1, r.idEspecialidad());
        assertEquals("Medicina General", r.especialidad());
    }

    @Test
    void analizar_iaDevuelveUrgenciaNoValida_usaMedia() {
        iaResponde(2, "MUY URGENTE");

        TriajeResponseDTO r = service.analizar("ana@mail.com", pedido("Siento palpitaciones cuando subo escaleras"));

        assertEquals(Triajes.URGENCIA_MEDIA, r.urgencia());
        assertEquals("Cardiología", r.especialidad());
    }

    @Test
    void analizar_iaClasificaEmergencia_noSugiereEspecialidadYAgregaAviso() {
        iaResponde(2, "EMERGENCIA");

        TriajeResponseDTO r = service.analizar("ana@mail.com", pedido("Tengo la presion muy alta y veo borroso"));

        assertEquals(Triajes.URGENCIA_EMERGENCIA, r.urgencia());
        assertNull(r.idEspecialidad());
        assertTrue(r.recomendaciones().get(0).contains("emergencias"));
        verify(eS, never()).listMedicosByEspecialidadId(2);
    }

    @Test
    void analizar_iaFalla_propagaElErrorYNoGuarda() {
        when(iaService.generarJson(anyString(), anyString(), anyMap()))
                .thenThrow(new IaException("No se configuro la API key de Gemini"));

        assertThrows(IaException.class,
                () -> service.analizar("ana@mail.com", pedido("Me duele la garganta y tengo tos")));
        verify(tR, never()).save(any(Triajes.class));
    }

    @Test
    void analizar_usuarioInexistente_lanzaNotFound() {
        when(uR.findByCorreo("nadie@mail.com")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.analizar("nadie@mail.com", pedido("Me duele la garganta y tengo tos")));
        verify(iaService, never()).generarJson(anyString(), anyString(), anyMap());
    }

    @Test
    void analizar_elPromptIncluyeLasEspecialidadesDeLaBd() {
        iaResponde(1, "BAJA");

        service.analizar("ana@mail.com", pedido("Me duele la garganta y tengo tos"));

        ArgumentCaptor<String> instrucciones = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> mensaje = ArgumentCaptor.forClass(String.class);
        verify(iaService).generarJson(instrucciones.capture(), mensaje.capture(), anyMap());
        assertTrue(instrucciones.getValue().contains("2: Cardiología"));
        assertTrue(instrucciones.getValue().contains("3: Dermatología"));
        assertTrue(mensaje.getValue().contains("Me duele la garganta"));
        assertTrue(mensaje.getValue().contains("3 dias"));
    }

    @Test
    void analizar_preguntaFueraDeTema_rechazaSinEspecialidadNiMedicosYNoGuarda() {
        when(iaService.generarJson(anyString(), anyString(), anyMap())).thenReturn(Map.of(
                "esConsultaDeSalud", false,
                "idEspecialidad", 1,
                "urgencia", "BAJA",
                "motivo", "",
                "recomendaciones", List.of()
        ));

        TriajeResponseDTO r = service.analizar("ana@mail.com", pedido("cual es la temperatura de San Miguel hoy"));

        assertTrue(r.fueraDeTema());
        assertEquals(TriajeServiceImplement.MENSAJE_FUERA_DE_TEMA, r.motivo());
        assertNull(r.idEspecialidad());
        assertNull(r.urgencia());
        assertTrue(r.medicos().isEmpty());
        verify(tR, never()).save(any(Triajes.class));
        verify(eS, never()).listMedicosByEspecialidadId(1);
    }

    @Test
    void analizar_consultaDeSalud_noEstaFueraDeTema() {
        iaResponde(3, "BAJA");

        TriajeResponseDTO r = service.analizar("ana@mail.com", pedido("Tengo manchas rojas en el brazo que me pican"));

        assertEquals(false, r.fueraDeTema());
    }

    @Test
    void analizar_elPromptPideRechazarTemasQueNoSonDeSalud() {
        iaResponde(1, "BAJA");

        service.analizar("ana@mail.com", pedido("Me duele la garganta y tengo tos"));

        ArgumentCaptor<String> instrucciones = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Map<String, Object>> esquema = ArgumentCaptor.forClass(Map.class);
        verify(iaService).generarJson(instrucciones.capture(), anyString(), esquema.capture());
        assertTrue(instrucciones.getValue().contains("esConsultaDeSalud"));
        assertTrue(((List<?>) esquema.getValue().get("required")).contains("esConsultaDeSalud"));
    }
}
