package pe.edu.upc.proyect_arqui_backend.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pe.edu.upc.proyect_arqui_backend.dtos.CitaEstadoDTO;
import pe.edu.upc.proyect_arqui_backend.dtos.CitaMedicoDTO;
import org.mockito.ArgumentCaptor;
import pe.edu.upc.proyect_arqui_backend.entities.Citas;
import pe.edu.upc.proyect_arqui_backend.entities.Roles;
import pe.edu.upc.proyect_arqui_backend.entities.Usuarios;
import pe.edu.upc.proyect_arqui_backend.exceptions.BadRequestException;
import pe.edu.upc.proyect_arqui_backend.exceptions.CorreoException;
import pe.edu.upc.proyect_arqui_backend.exceptions.ResourceNotFoundException;
import pe.edu.upc.proyect_arqui_backend.securities.SecurityConfig;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.ICitasService;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.INotificacionesService;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.IUsuariosService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CitasController.class)
@Import(SecurityConfig.class)
class CitasControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ICitasService cS;

    @MockitoBean
    private IUsuariosService uS;

    @MockitoBean
    private INotificacionesService nS;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private final CitaEstadoDTO estado = new CitaEstadoDTO(
            1, LocalDateTime.of(2026, 10, 5, 9, 30), "PENDIENTE",
            "Ana Torres", "Luis Rojas", "Cardiologia"
    );

    private static RequestPostProcessor token(String correo, String rol) {
        return jwt().jwt(j -> j.subject(correo)).authorities(new SimpleGrantedAuthority(rol));
    }

    @Test
    void admin_consultaCualquierCita_200() throws Exception {
        when(cS.consultarEstado(1, "admin@clinica.pe", true)).thenReturn(estado);

        mockMvc.perform(get("/api/citas/1/estado").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idCita").value(1))
                .andExpect(jsonPath("$.fecha").value("2026-10-05"))
                .andExpect(jsonPath("$.hora").value("09:30:00"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.paciente").value("Ana Torres"))
                .andExpect(jsonPath("$.medico").value("Luis Rojas"))
                .andExpect(jsonPath("$.especialidad").value("Cardiologia"));
    }

    @Test
    void admin_listaTodasLasCitasDeUnaFecha() throws Exception {
        when(cS.listarTodasLasCitasPorFecha(LocalDate.of(2026, 10, 5))).thenReturn(List.of(
                new pe.edu.upc.proyect_arqui_backend.dtos.CitaPacienteDTO(
                        1, LocalDateTime.of(2026, 10, 5, 9, 30), "PENDIENTE",
                        "Ana Torres", "Luis Rojas", "Cardiologia")
        ));

        mockMvc.perform(get("/api/citas/paciente/mis-citas")
                        .param("fecha", "2026-10-05")
                        .with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].paciente").value("Ana Torres"))
                .andExpect(jsonPath("$[0].medico").value("Luis Rojas"));

        verify(cS).listarTodasLasCitasPorFecha(LocalDate.of(2026, 10, 5));
        verify(cS, never()).listarCitasDelPacientePorFecha(anyString(), any());
    }

    @Test
    void medico_puedeVerTodas_200() throws Exception {
        when(cS.consultarEstado(1, "luis@clinica.pe", true)).thenReturn(estado);

        mockMvc.perform(get("/api/citas/1/estado").with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isOk());
    }

    @Test
    void paciente_consultaSuCita_200() throws Exception {
        when(cS.consultarEstado(1, "ana@mail.com", false)).thenReturn(estado);

        mockMvc.perform(get("/api/citas/1/estado").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));

        verify(cS).consultarEstado(1, "ana@mail.com", false);
    }

    @Test
    void paciente_citaDeOtro_403() throws Exception {
        when(cS.consultarEstado(1, "otro@mail.com", false))
                .thenThrow(new AccessDeniedException("Solo puedes consultar el estado de tus propias citas"));

        mockMvc.perform(get("/api/citas/1/estado").with(token("otro@mail.com", "PACIENTE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Solo puedes consultar el estado de tus propias citas"));
    }

    @Test
    void citaInexistente_404() throws Exception {
        when(cS.consultarEstado(99, "admin@clinica.pe", true))
                .thenThrow(new ResourceNotFoundException("La cita con id 99 no existe"));

        mockMvc.perform(get("/api/citas/99/estado").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("La cita con id 99 no existe"))
                .andExpect(jsonPath("$.path").value("/api/citas/99/estado"));
    }

    @Test
    void rolSinPermiso_403() throws Exception {
        mockMvc.perform(get("/api/citas/1/estado").with(token("x@mail.com", "RECEPCION")))
                .andExpect(status().isForbidden());

        verify(cS, never()).consultarEstado(anyInt(), anyString(), anyBoolean());
    }

    @Test
    void sinToken_401() throws Exception {
        mockMvc.perform(get("/api/citas/1/estado"))
                .andExpect(status().isUnauthorized());

        verify(cS, never()).consultarEstado(anyInt(), any(), anyBoolean());
    }

    private static final String MIS_CITAS_MEDICO = "/api/citas/medico/mis-citas";

    @Test
    void medico_listaSusCitas_200() throws Exception {
        when(cS.listarCitasDelMedico("luis@clinica.pe", null, null, null)).thenReturn(List.of(
                new CitaMedicoDTO(1, LocalDateTime.of(2026, 10, 5, 9, 30), "PENDIENTE",
                        "Ana Torres", "Cardiologia")
        ));

        mockMvc.perform(get(MIS_CITAS_MEDICO).with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idCita").value(1))
                .andExpect(jsonPath("$[0].fecha").value("2026-10-05"))
                .andExpect(jsonPath("$[0].hora").value("09:30:00"))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"))
                .andExpect(jsonPath("$[0].paciente").value("Ana Torres"))
                .andExpect(jsonPath("$[0].especialidad").value("Cardiologia"));
    }

    @Test
    void medico_pasaFiltrosAlServiceConElCorreoDelToken() throws Exception {
        when(cS.listarCitasDelMedico(any(), any(), any(), any())).thenReturn(List.of());

        mockMvc.perform(get(MIS_CITAS_MEDICO)
                        .param("estado", "ATENDIDA")
                        .param("inicio", "2026-10-01")
                        .param("fin", "2026-10-31")
                        .with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isOk());

        verify(cS).listarCitasDelMedico("luis@clinica.pe", "ATENDIDA",
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));
    }

    @Test
    void medico_sinCitas_404() throws Exception {
        when(cS.listarCitasDelMedico("luis@clinica.pe", null, null, null))
                .thenThrow(new ResourceNotFoundException("No tienes citas programadas"));

        mockMvc.perform(get(MIS_CITAS_MEDICO).with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("No tienes citas programadas"))
                .andExpect(jsonPath("$.path").value(MIS_CITAS_MEDICO));
    }

    @Test
    void medico_inicioPosteriorAFin_400() throws Exception {
        when(cS.listarCitasDelMedico("luis@clinica.pe", null,
                LocalDate.of(2026, 10, 31), LocalDate.of(2026, 10, 1)))
                .thenThrow(new BadRequestException("La fecha de inicio no puede ser posterior a la fecha de fin"));

        mockMvc.perform(get(MIS_CITAS_MEDICO)
                        .param("inicio", "2026-10-31")
                        .param("fin", "2026-10-01")
                        .with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La fecha de inicio no puede ser posterior a la fecha de fin"));
    }

    @Test
    void medico_fechaConFormatoInvalido_400() throws Exception {
        mockMvc.perform(get(MIS_CITAS_MEDICO)
                        .param("inicio", "10-2026")
                        .with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El parametro 'inicio' tiene un formato invalido (use yyyy-MM-dd)"));

        verify(cS, never()).listarCitasDelMedico(any(), any(), any(), any());
    }

    @Test
    void paciente_noPuedeUsarMisCitasDeMedico_403() throws Exception {
        mockMvc.perform(get(MIS_CITAS_MEDICO).with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isForbidden());

        verify(cS, never()).listarCitasDelMedico(any(), any(), any(), any());
    }

    @Test
    void admin_noPuedeUsarMisCitasDeMedico_403() throws Exception {
        mockMvc.perform(get(MIS_CITAS_MEDICO).with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isForbidden());

        verify(cS, never()).listarCitasDelMedico(any(), any(), any(), any());
    }

    @Test
    void misCitasMedico_sinToken_401() throws Exception {
        mockMvc.perform(get(MIS_CITAS_MEDICO))
                .andExpect(status().isUnauthorized());
    }

    private final Usuarios ana = new Usuarios(1, new Roles(3, "PACIENTE"), null, "Ana", "Torres", "12345678",
            "999999999", "ana@mail.com", "hash", null, null, true);
    private final Usuarios luis = new Usuarios(2, new Roles(2, "MEDICO"), null, "Luis", "Rojas", "87654321",
            "988888888", "luis@clinica.pe", "hash", null, null, true);

    // Una semana despues, a una hora fija dentro del horario de atencion (08:00 a 17:30)
    private static LocalDateTime proximaSemanaALas(int hora, int minuto) {
        return LocalDate.now().plusDays(7).atTime(hora, minuto);
    }

    private static String cita(LocalDateTime fechaHora) {
        return """
                {"idMedico": 2, "fechaHoraProgramada": "%s"}
                """.formatted(fechaHora.withNano(0));
    }

    // Cita la proxima semana, como la registraria un ADMIN o MEDICO (que si mandan idPaciente).
    private static String citaConPaciente(int idPaciente, int tiempoEsperaMinutos) {
        return """
                {"idPaciente": %d, "idMedico": 2, "fechaHoraProgramada": "%s",
                 "tiempoEsperaMinutos": %d}
                """.formatted(idPaciente, proximaSemanaALas(10, 0), tiempoEsperaMinutos);
    }

    @Test
    void paciente_registraCitaEnElPasado_400() throws Exception {
        mockMvc.perform(post("/api/citas/Registrar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(LocalDateTime.now().minusDays(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No se puede registrar una cita en una fecha y hora pasada"));

        verify(cS, never()).insert(any());
    }

    @Test
    void paciente_registraCitaFutura_201() throws Exception {
        when(uS.listByCorreo("ana@mail.com")).thenReturn(Optional.of(ana));
        when(uS.listId(2)).thenReturn(Optional.of(luis));

        mockMvc.perform(post("/api/citas/Registrar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(proximaSemanaALas(10, 0))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idPaciente").value(1))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));

        verify(cS).insert(any());
    }

    // ---- La cita guarda fecha Y hora (teleconsulta) ----

    @Test
    void paciente_registraCita_guardaLaHoraElegida() throws Exception {
        when(uS.listByCorreo("ana@mail.com")).thenReturn(Optional.of(ana));
        when(uS.listId(2)).thenReturn(Optional.of(luis));
        LocalDateTime fechaHora = LocalDateTime.now().plusDays(7).withHour(15).withMinute(30).withSecond(0).withNano(0);

        mockMvc.perform(post("/api/citas/Registrar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMedico": 2, "fechaHoraProgramada": "%sT15:30:00"}
                                """.formatted(fechaHora.toLocalDate())))
                .andExpect(status().isCreated())
                // el front toma la hora con substring(11, 16)
                .andExpect(jsonPath("$.fechaHoraProgramada").value(startsWith(fechaHora.toLocalDate() + "T15:30")));

        ArgumentCaptor<Citas> guardada = ArgumentCaptor.forClass(Citas.class);
        verify(cS).insert(guardada.capture());
        assertEquals(fechaHora, guardada.getValue().getFechaHoraProgramada());
    }

    @Test
    void paciente_registraCitaHoyEnUnaHoraQueYaPaso_400() throws Exception {
        LocalDateTime haceUnaHora = LocalDateTime.now(ZoneId.of("America/Lima")).minusHours(1);

        mockMvc.perform(post("/api/citas/Registrar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(haceUnaHora)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No se puede registrar una cita en una fecha y hora pasada"));

        verify(cS, never()).insert(any());
    }

    // ---- Horario de atencion y cruces (el paciente agenda solo) ----

    @Test
    void paciente_registraCitaAntesDeLas8_400() throws Exception {
        mockMvc.perform(post("/api/citas/Registrar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(proximaSemanaALas(7, 30))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Las teleconsultas se atienden de 08:00 a 18:00: elige una hora entre las 08:00 y las 17:30"));

        verify(cS, never()).insert(any());
    }

    @Test
    void paciente_registraCitaALas18_400() throws Exception {
        mockMvc.perform(post("/api/citas/Registrar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(proximaSemanaALas(18, 0))))
                .andExpect(status().isBadRequest());

        verify(cS, never()).insert(any());
    }

    @Test
    void paciente_registraCitaALas1730_ultimaHoraDelDia_201() throws Exception {
        when(uS.listByCorreo("ana@mail.com")).thenReturn(Optional.of(ana));
        when(uS.listId(2)).thenReturn(Optional.of(luis));

        mockMvc.perform(post("/api/citas/Registrar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(proximaSemanaALas(17, 30))))
                .andExpect(status().isCreated());

        verify(cS).insert(any());
    }

    @Test
    void paciente_registraCitaQueSeCruzaConOtraDelMedico_400() throws Exception {
        when(uS.listByCorreo("ana@mail.com")).thenReturn(Optional.of(ana));
        when(uS.listId(2)).thenReturn(Optional.of(luis));
        LocalDateTime fechaHora = proximaSemanaALas(10, 0);
        when(cS.existeCruceDeHorario(2, fechaHora, 0)).thenReturn(true);

        mockMvc.perform(post("/api/citas/Registrar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(fechaHora)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "El medico ya tiene una cita cerca de esa hora (cada teleconsulta dura 30 minutos). Elige otro horario"));

        verify(cS, never()).insert(any());
    }

    @Test
    void admin_registraCitaConUnMedicoComoPaciente_400() throws Exception {
        Usuarios otroMedico = new Usuarios(5, new Roles(2, "MEDICO"), null, "Eva", "Diaz", "11223344",
                "977777777", "eva@clinica.pe", "hash", null, null, true);
        when(uS.listId(5)).thenReturn(Optional.of(otroMedico));
        when(uS.listId(2)).thenReturn(Optional.of(luis));

        mockMvc.perform(post("/api/citas/Registrar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaConPaciente(5, 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El usuario con id 5 no es paciente"));

        verify(cS, never()).insert(any());
    }

    @Test
    void admin_registraCitaConPaciente_201() throws Exception {
        when(uS.listId(1)).thenReturn(Optional.of(ana));
        when(uS.listId(2)).thenReturn(Optional.of(luis));

        mockMvc.perform(post("/api/citas/Registrar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaConPaciente(1, 15)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idPaciente").value(1))
                .andExpect(jsonPath("$.tiempoEsperaMinutos").value(15));

        verify(cS).insert(any());
    }

    @Test
    void registrar_sinToken_401() throws Exception {
        mockMvc.perform(post("/api/citas/Registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaConPaciente(1, 0)))
                .andExpect(status().isUnauthorized());

        verify(cS, never()).insert(any());
    }

    @Test
    void registrar_tiempoDeEsperaNegativo_400() throws Exception {
        mockMvc.perform(post("/api/citas/Registrar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaConPaciente(1, -30)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("tiempoEsperaMinutos: El tiempo de espera no puede ser negativo"));

        verify(cS, never()).insert(any());
    }

    // ---- Videollamada (Jitsi) y correo al registrar (Resend) ----

    private Citas citaConSala(String estado, String sala) {
        Citas cita = new Citas(1, ana, luis, LocalDateTime.of(2026, 12, 1, 0, 0), 0, estado);
        cita.setSalaVideollamada(sala);
        return cita;
    }

    @Test
    void registrar_creaSalaDeVideollamadaYNotificaAlPaciente() throws Exception {
        when(uS.listId(1)).thenReturn(Optional.of(ana));
        when(uS.listId(2)).thenReturn(Optional.of(luis));

        mockMvc.perform(post("/api/citas/Registrar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaConPaciente(1, 0)))
                .andExpect(status().isCreated());

        ArgumentCaptor<Citas> guardada = ArgumentCaptor.forClass(Citas.class);
        verify(cS).insert(guardada.capture());
        String sala = guardada.getValue().getSalaVideollamada();
        assertTrue(sala.matches("SaludCerca-[0-9a-f]{32}"));

        verify(nS).notificarCita(any(Citas.class), eq("CITA_REGISTRADA"),
                eq("https://meet.jit.si/" + sala));
    }

    @Test
    void registrar_siFallaElCorreoLaCitaIgualSeRegistra_201() throws Exception {
        when(uS.listId(1)).thenReturn(Optional.of(ana));
        when(uS.listId(2)).thenReturn(Optional.of(luis));
        when(nS.notificarCita(any(), anyString(), anyString()))
                .thenThrow(new CorreoException("No se pudo enviar el correo"));

        mockMvc.perform(post("/api/citas/Registrar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaConPaciente(1, 0)))
                .andExpect(status().isCreated());

        verify(cS).insert(any());
    }

    @Test
    void videollamada_devuelveDominioSalaYEnlace_200() throws Exception {
        when(cS.listId(1)).thenReturn(Optional.of(citaConSala("PENDIENTE", "SaludCerca-abc123")));

        mockMvc.perform(get("/api/citas/1/videollamada").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idCita").value(1))
                .andExpect(jsonPath("$.dominio").value("meet.jit.si"))
                .andExpect(jsonPath("$.sala").value("SaludCerca-abc123"))
                .andExpect(jsonPath("$.enlace").value("https://meet.jit.si/SaludCerca-abc123"))
                .andExpect(jsonPath("$.paciente").value("Ana Torres"))
                .andExpect(jsonPath("$.medico").value("Luis Rojas"))
                .andExpect(jsonPath("$.fecha").value("2026-12-01"))
                .andExpect(jsonPath("$.hora").exists());

        verify(cS, never()).update(any());
    }

    @Test
    void videollamada_citaAntiguaSinSala_seLeCreaUna() throws Exception {
        Citas cita = citaConSala("PENDIENTE", null);
        when(cS.listId(1)).thenReturn(Optional.of(cita));

        mockMvc.perform(get("/api/citas/1/videollamada").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sala").value(org.hamcrest.Matchers.startsWith("SaludCerca-")));

        verify(cS).update(cita);
    }

    @Test
    void videollamada_citaCancelada_400() throws Exception {
        when(cS.listId(1)).thenReturn(Optional.of(citaConSala("CANCELADA", "SaludCerca-abc123")));

        mockMvc.perform(get("/api/citas/1/videollamada").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La cita fue cancelada, no tiene videollamada"));
    }

    @Test
    void videollamada_pacienteDeOtraCita_403() throws Exception {
        when(cS.listId(1)).thenReturn(Optional.of(citaConSala("PENDIENTE", "SaludCerca-abc123")));

        mockMvc.perform(get("/api/citas/1/videollamada").with(token("otro@mail.com", "PACIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void videollamada_medicoDeLaCita_200() throws Exception {
        when(cS.listId(1)).thenReturn(Optional.of(citaConSala("PENDIENTE", "SaludCerca-abc123")));

        mockMvc.perform(get("/api/citas/1/videollamada").with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isOk());
    }

    @Test
    void videollamada_citaInexistente_404() throws Exception {
        when(cS.listId(99)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/citas/99/videollamada").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void videollamada_sinToken_401() throws Exception {
        mockMvc.perform(get("/api/citas/1/videollamada"))
                .andExpect(status().isUnauthorized());

        verify(cS, never()).listId(anyInt());
    }

    @Test
    void estadoPorEspecialidad_convierteCadaFilaEnDTO() throws Exception {
        // Las filas llegan como Object[] desde la query nativa (Long en PostgreSQL)
        when(cS.contarCitasPorEspecialidadYEstado()).thenReturn(List.of(
                new Object[]{"Cardiologia", 2L, 1L, 1L, 4L},
                new Object[]{"Sin especialidad", 0L, 0L, 1L, 1L}));

        mockMvc.perform(get("/api/citas/estado-por-especialidad").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].especialidad").value("Cardiologia"))
                .andExpect(jsonPath("$[0].atendidas").value(2))
                .andExpect(jsonPath("$[0].pendientes").value(1))
                .andExpect(jsonPath("$[0].canceladas").value(1))
                .andExpect(jsonPath("$[0].total").value(4))
                .andExpect(jsonPath("$[1].especialidad").value("Sin especialidad"));
    }

    @Test
    void estadoPorEspecialidad_aceptaSumasComoBigDecimal() throws Exception {
        // Algunas bases devuelven SUM como BigDecimal: igual se convierte a numero entero
        when(cS.contarCitasPorEspecialidadYEstado()).thenReturn(List.<Object[]>of(
                new Object[]{"Pediatria", new java.math.BigDecimal("3"), 0, 2, 5L}));

        mockMvc.perform(get("/api/citas/estado-por-especialidad").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].atendidas").value(3))
                .andExpect(jsonPath("$[0].canceladas").value(2));
    }

    @Test
    void estadoPorEspecialidad_sinCitasDevuelveListaVacia() throws Exception {
        when(cS.contarCitasPorEspecialidadYEstado()).thenReturn(List.of());

        mockMvc.perform(get("/api/citas/estado-por-especialidad").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void estadoPorEspecialidad_paciente_403() throws Exception {
        mockMvc.perform(get("/api/citas/estado-por-especialidad").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isForbidden());

        verify(cS, never()).contarCitasPorEspecialidadYEstado();
    }

    @Test
    void esperaPorMedico_convierteCadaFilaEnDTO() throws Exception {
        // El promedio llega como BigDecimal (ROUND de PostgreSQL) y el maximo como Integer
        when(cS.obtenerEsperaPromedioPorMedico()).thenReturn(List.<Object[]>of(
                new Object[]{"Jorge Salazar", "Cardiologia", 6L, new java.math.BigDecimal("24.5"), 40},
                new Object[]{"Lucia Fernandez", "Pediatria", 9L, new java.math.BigDecimal("8.3"), 15}));

        mockMvc.perform(get("/api/citas/espera-por-medico").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].medico").value("Jorge Salazar"))
                .andExpect(jsonPath("$[0].especialidad").value("Cardiologia"))
                .andExpect(jsonPath("$[0].citasAtendidas").value(6))
                .andExpect(jsonPath("$[0].esperaPromedio").value(24.5))
                .andExpect(jsonPath("$[0].esperaMaxima").value(40))
                .andExpect(jsonPath("$[1].esperaPromedio").value(8.3));
    }

    @Test
    void esperaPorMedico_sinCitasAtendidasDevuelveListaVacia() throws Exception {
        when(cS.obtenerEsperaPromedioPorMedico()).thenReturn(List.of());

        mockMvc.perform(get("/api/citas/espera-por-medico").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void esperaPorMedico_soloAdmin_medico403() throws Exception {
        mockMvc.perform(get("/api/citas/espera-por-medico").with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isForbidden());

        verify(cS, never()).obtenerEsperaPromedioPorMedico();
    }

    @Test
    void evolucionMensual_completaLosDoceMesesConCeros() throws Exception {
        // EXTRACT de PostgreSQL devuelve el mes como BigDecimal
        when(cS.contarCitasPorMesYEstado(2026)).thenReturn(List.<Object[]>of(
                new Object[]{new java.math.BigDecimal("3"), 2L, 0L, 1L, 3L},
                new Object[]{new java.math.BigDecimal("11"), 5L, 4L, 3L, 12L}));

        mockMvc.perform(get("/api/citas/evolucion-mensual").param("anio", "2026")
                        .with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0].mes").value(1))
                .andExpect(jsonPath("$[0].total").value(0))
                .andExpect(jsonPath("$[2].mes").value(3))
                .andExpect(jsonPath("$[2].atendidas").value(2))
                .andExpect(jsonPath("$[2].canceladas").value(1))
                .andExpect(jsonPath("$[2].total").value(3))
                .andExpect(jsonPath("$[10].pendientes").value(4))
                .andExpect(jsonPath("$[10].total").value(12))
                .andExpect(jsonPath("$[11].mes").value(12))
                .andExpect(jsonPath("$[11].total").value(0));
    }

    @Test
    void evolucionMensual_sinAnioUsaElActual() throws Exception {
        int anioActual = LocalDate.now().getYear();
        when(cS.contarCitasPorMesYEstado(anioActual)).thenReturn(List.of());

        mockMvc.perform(get("/api/citas/evolucion-mensual").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12));

        verify(cS).contarCitasPorMesYEstado(anioActual);
    }

    @Test
    void evolucionMensual_anioFueraDeRango_400() throws Exception {
        mockMvc.perform(get("/api/citas/evolucion-mensual").param("anio", "1990")
                        .with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isBadRequest());

        verify(cS, never()).contarCitasPorMesYEstado(anyInt());
    }

    @Test
    void evolucionMensual_paciente_403() throws Exception {
        mockMvc.perform(get("/api/citas/evolucion-mensual").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isForbidden());

        verify(cS, never()).contarCitasPorMesYEstado(anyInt());
    }

    @Test
    void aniosConCitas_devuelveLaLista() throws Exception {
        when(cS.listarAniosConCitas()).thenReturn(List.of(2026, 2025));

        mockMvc.perform(get("/api/citas/anios-con-citas").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(2026))
                .andExpect(jsonPath("$[1]").value(2025));
    }

    // ---- Estado de las citas sin escribir el id ----

    @Test
    void estadosMias_paciente_soloLasDelToken_200() throws Exception {
        when(cS.listarEstadosDelPaciente("ana@mail.com")).thenReturn(List.of(estado));

        mockMvc.perform(get("/api/citas/estados/mias").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].paciente").value("Ana Torres"))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"));

        verify(cS).listarEstadosDelPaciente("ana@mail.com");
    }

    @Test
    void estadosMias_medico_403() throws Exception {
        mockMvc.perform(get("/api/citas/estados/mias").with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isForbidden());

        verify(cS, never()).listarEstadosDelPaciente(any());
    }

    @Test
    void estadosDePaciente_medicoEligePacientePorNombre_200() throws Exception {
        when(uS.listId(1)).thenReturn(Optional.of(ana));
        when(cS.listarEstadosDelPacientePorId(1)).thenReturn(List.of(estado));

        mockMvc.perform(get("/api/citas/estados/paciente/1").with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idCita").value(1));
    }

    @Test
    void estadosDePaciente_usuarioQueNoEsPaciente_400() throws Exception {
        when(uS.listId(2)).thenReturn(Optional.of(luis));

        mockMvc.perform(get("/api/citas/estados/paciente/2").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El usuario con id 2 no es paciente"));
    }

    @Test
    void estadosDePaciente_paciente_403() throws Exception {
        mockMvc.perform(get("/api/citas/estados/paciente/1").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void estados_admin_veTodasLasCitas() throws Exception {
        when(cS.listarEstadosDeCitas(null)).thenReturn(List.of(estado));

        mockMvc.perform(get("/api/citas/estados").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        verify(cS).listarEstadosDeCitas(null);
    }

    @Test
    void estados_medico_soloLasQueAtiende() throws Exception {
        when(cS.listarEstadosDeCitas("luis@clinica.pe")).thenReturn(List.of(estado));

        mockMvc.perform(get("/api/citas/estados").with(token("luis@clinica.pe", "MEDICO")))
                .andExpect(status().isOk());

        verify(cS).listarEstadosDeCitas("luis@clinica.pe");
    }

    // ---- El medico que registra queda guardado como medico de la cita ----

    @Test
    void medico_registraCita_quedaComoSuMedicoAunqueMandeOtroId() throws Exception {
        when(uS.listId(1)).thenReturn(Optional.of(ana));
        when(uS.listByCorreo("luis@clinica.pe")).thenReturn(Optional.of(luis));

        mockMvc.perform(post("/api/citas/Registrar").with(token("luis@clinica.pe", "MEDICO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idPaciente": 1, "idMedico": 99, "fechaHoraProgramada": "%s"}
                                """.formatted(proximaSemanaALas(10, 0))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idMedico").value(2));

        verify(uS, never()).listId(99);
    }

    @Test
    void admin_registraCitaSinMedico_400() throws Exception {
        when(uS.listId(1)).thenReturn(Optional.of(ana));

        mockMvc.perform(post("/api/citas/Registrar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idPaciente": 1, "fechaHoraProgramada": "%s"}
                                """.formatted(proximaSemanaALas(10, 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El id del medico es obligatorio"));

        verify(cS, never()).insert(any());
    }

    // ---- Aviso automatico al paciente cuando la cita cambia ----

    private static String citaActualizada(String estado, LocalDateTime fecha, int idMedico) {
        return """
                {"idCita": 1, "idPaciente": 1, "idMedico": %d, "fechaHoraProgramada": "%s",
                 "tiempoEsperaMinutos": 10, "estado": "%s"}
                """.formatted(idMedico, fecha, estado);
    }

    private void prepararActualizacion() {
        when(cS.listId(1)).thenReturn(Optional.of(citaConSala("PENDIENTE", "SaludCerca-abc123")));
        when(uS.listId(1)).thenReturn(Optional.of(ana));
        when(uS.listId(2)).thenReturn(Optional.of(luis));
    }

    @Test
    void actualizar_aCancelada_avisaAlPacienteConElMensajePreArmado() throws Exception {
        prepararActualizacion();

        mockMvc.perform(put("/api/citas/Actualizar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaActualizada("CANCELADA", LocalDateTime.of(2026, 12, 1, 0, 0), 2)))
                .andExpect(status().isOk());

        verify(nS).notificarCita(any(Citas.class), eq("CITA_CANCELADA"),
                eq("https://meet.jit.si/SaludCerca-abc123"));
    }

    @Test
    void actualizar_aAtendida_avisaAlPaciente() throws Exception {
        prepararActualizacion();

        mockMvc.perform(put("/api/citas/Actualizar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaActualizada("ATENDIDA", LocalDateTime.of(2026, 12, 1, 0, 0), 2)))
                .andExpect(status().isOk());

        verify(nS).notificarCita(any(Citas.class), eq("CITA_ATENDIDA"), anyString());
    }

    @Test
    void actualizar_pendienteConOtraFecha_avisaQueSeReprogramo() throws Exception {
        prepararActualizacion();

        mockMvc.perform(put("/api/citas/Actualizar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaActualizada("PENDIENTE", LocalDateTime.of(2026, 12, 5, 10, 0), 2)))
                .andExpect(status().isOk());

        verify(nS).notificarCita(any(Citas.class), eq("CITA_REPROGRAMADA"), anyString());
    }

    @Test
    void actualizar_pendienteMismoDiaOtraHora_avisaQueSeReprogramo() throws Exception {
        prepararActualizacion();

        mockMvc.perform(put("/api/citas/Actualizar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaActualizada("PENDIENTE", LocalDateTime.of(2026, 12, 1, 15, 30), 2)))
                .andExpect(status().isOk());

        verify(nS).notificarCita(any(Citas.class), eq("CITA_REPROGRAMADA"), anyString());
    }

    @Test
    void actualizar_reprogramarFueraDeHorario_400() throws Exception {
        prepararActualizacion();

        mockMvc.perform(put("/api/citas/Actualizar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaActualizada("PENDIENTE", LocalDateTime.of(2026, 12, 5, 20, 0), 2)))
                .andExpect(status().isBadRequest());

        verify(cS, never()).update(any());
    }

    @Test
    void actualizar_reprogramarAUnaHoraQueSeCruza_400() throws Exception {
        prepararActualizacion();
        when(cS.existeCruceDeHorario(2, LocalDateTime.of(2026, 12, 5, 10, 0), 1)).thenReturn(true);

        mockMvc.perform(put("/api/citas/Actualizar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaActualizada("PENDIENTE", LocalDateTime.of(2026, 12, 5, 10, 0), 2)))
                .andExpect(status().isBadRequest());

        verify(cS, never()).update(any());
    }

    @Test
    void actualizar_marcarAtendidaUnaCitaAntiguaFueraDeHorario_noValidaHorarioNiCruce() throws Exception {
        // La cita de prueba esta a las 00:00 (fuera de horario): igual se puede marcar ATENDIDA
        prepararActualizacion();

        mockMvc.perform(put("/api/citas/Actualizar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaActualizada("ATENDIDA", LocalDateTime.of(2026, 12, 1, 0, 0), 2)))
                .andExpect(status().isOk());

        verify(cS, never()).existeCruceDeHorario(anyInt(), any(), anyInt());
        verify(cS).update(any());
    }

    @Test
    void actualizar_sinCambiarEstadoNiFecha_noAvisa() throws Exception {
        prepararActualizacion();

        mockMvc.perform(put("/api/citas/Actualizar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaActualizada("PENDIENTE", LocalDateTime.of(2026, 12, 1, 0, 0), 2)))
                .andExpect(status().isOk());

        verify(nS, never()).notificarCita(any(), any(), any());
    }

    @Test
    void actualizar_siFallaElCorreoLaCitaIgualSeActualiza_200() throws Exception {
        prepararActualizacion();
        when(nS.notificarCita(any(), anyString(), anyString()))
                .thenThrow(new CorreoException("No se pudo enviar el correo"));

        mockMvc.perform(put("/api/citas/Actualizar").with(token("admin@clinica.pe", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaActualizada("CANCELADA", LocalDateTime.of(2026, 12, 1, 0, 0), 2)))
                .andExpect(status().isOk());

        verify(cS).update(any());
    }

    @Test
    void actualizar_medico_conservaElMedicoDeLaCita() throws Exception {
        prepararActualizacion();

        mockMvc.perform(put("/api/citas/Actualizar").with(token("luis@clinica.pe", "MEDICO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(citaActualizada("PENDIENTE", LocalDateTime.of(2026, 12, 1, 0, 0), 99)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idMedico").value(2));

        verify(uS, never()).listId(99);
    }

    // ---- Videollamada desde otro dispositivo ----

    @Test
    void videollamada_traeElQrDelEnlaceParaElCelular() throws Exception {
        when(cS.listId(1)).thenReturn(Optional.of(citaConSala("PENDIENTE", "SaludCerca-abc123")));

        mockMvc.perform(get("/api/citas/1/videollamada").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.qr").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")));
    }
}
