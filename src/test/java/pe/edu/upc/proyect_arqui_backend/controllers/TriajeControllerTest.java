package pe.edu.upc.proyect_arqui_backend.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pe.edu.upc.proyect_arqui_backend.dtos.MedicoPorEspecialidadDTO;
import pe.edu.upc.proyect_arqui_backend.dtos.TriajeRequestDTO;
import pe.edu.upc.proyect_arqui_backend.dtos.TriajeResponseDTO;
import pe.edu.upc.proyect_arqui_backend.entities.Especialidades;
import pe.edu.upc.proyect_arqui_backend.entities.Roles;
import pe.edu.upc.proyect_arqui_backend.entities.Triajes;
import pe.edu.upc.proyect_arqui_backend.entities.Usuarios;
import pe.edu.upc.proyect_arqui_backend.exceptions.IaException;
import pe.edu.upc.proyect_arqui_backend.securities.SecurityConfig;
import pe.edu.upc.proyect_arqui_backend.servicesinterfaces.ITriajeService;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TriajeController.class)
@Import(SecurityConfig.class)
class TriajeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ITriajeService tS;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static final String PEDIDO = """
            {"sintomas": "Tengo manchas rojas en el brazo que me pican", "duracion": "3 dias", "edad": 30}
            """;

    private static RequestPostProcessor token(String correo, String rol) {
        return jwt().jwt(j -> j.subject(correo)).authorities(new SimpleGrantedAuthority(rol));
    }

    private TriajeResponseDTO resultado() {
        return new TriajeResponseDTO(5, 3, "Dermatología", "BAJA",
                "Las manchas en la piel las evalua un dermatologo.",
                List.of("Evita rascarte"), "No es un diagnostico", Triajes.ORIGEN_IA,
                List.of(new MedicoPorEspecialidadDTO(7, "Eva", "Diaz", "Dermatología")),
                LocalDateTime.of(2026, 11, 27, 10, 0), false);
    }

    @Test
    void paciente_analizaSusSintomas_200ConEspecialidadYMedicos() throws Exception {
        when(tS.analizar(eq("ana@mail.com"), any(TriajeRequestDTO.class))).thenReturn(resultado());

        mockMvc.perform(post("/api/triaje/Analizar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PEDIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idTriaje").value(5))
                .andExpect(jsonPath("$.especialidad").value("Dermatología"))
                .andExpect(jsonPath("$.urgencia").value("BAJA"))
                .andExpect(jsonPath("$.medicos[0].idMedico").value(7))
                .andExpect(jsonPath("$.recomendaciones[0]").value("Evita rascarte"));
    }

    @Test
    void analizar_usaElCorreoDelTokenYNoUnoDelRequest() throws Exception {
        when(tS.analizar(anyString(), any(TriajeRequestDTO.class))).thenReturn(resultado());

        mockMvc.perform(post("/api/triaje/Analizar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PEDIDO))
                .andExpect(status().isOk());

        verify(tS).analizar(eq("ana@mail.com"), any(TriajeRequestDTO.class));
    }

    @Test
    void analizar_sintomasVacios_400() throws Exception {
        mockMvc.perform(post("/api/triaje/Analizar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sintomas\": \"   \"}"))
                .andExpect(status().isBadRequest());

        verify(tS, never()).analizar(anyString(), any(TriajeRequestDTO.class));
    }

    @Test
    void analizar_edadFueraDeRango_400() throws Exception {
        mockMvc.perform(post("/api/triaje/Analizar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sintomas\": \"Me duele la garganta y tengo tos\", \"edad\": 150}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void analizar_iaNoDisponible_502() throws Exception {
        when(tS.analizar(anyString(), any(TriajeRequestDTO.class)))
                .thenThrow(new IaException("No se configuro la API key de Gemini (variable de entorno GEMINI_API_KEY)"));

        mockMvc.perform(post("/api/triaje/Analizar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PEDIDO))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("No se configuro la API key de Gemini (variable de entorno GEMINI_API_KEY)"));
    }

    @Test
    void sinToken_analizar_401() throws Exception {
        mockMvc.perform(post("/api/triaje/Analizar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PEDIDO))
                .andExpect(status().isUnauthorized());

        verify(tS, never()).analizar(anyString(), any(TriajeRequestDTO.class));
    }

    @Test
    void paciente_misConsultas_200() throws Exception {
        Triajes t = new Triajes();
        t.setIdTriaje(5);
        t.setUsuario(new Usuarios(1, new Roles(3, "PACIENTE"), null, "Ana", "Torres", "12345678",
                "999999999", "ana@mail.com", "hash", null, null, true));
        t.setSintomas("Manchas en la piel");
        t.setEspecialidad(new Especialidades(3, "Dermatología"));
        t.setUrgencia("BAJA");
        t.setOrigen(Triajes.ORIGEN_IA);
        t.setFechaRegistro(LocalDateTime.of(2026, 11, 27, 10, 0));
        when(tS.listByCorreo("ana@mail.com")).thenReturn(List.of(t));

        mockMvc.perform(get("/api/triaje/mis-consultas").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].usuario").value("Ana Torres"))
                .andExpect(jsonPath("$[0].especialidad").value("Dermatología"));
    }

    @Test
    void paciente_noPuedeListarTodasLasConsultas_403() throws Exception {
        mockMvc.perform(get("/api/triaje/Listar").with(token("ana@mail.com", "PACIENTE")))
                .andExpect(status().isForbidden());

        verify(tS, never()).list();
    }

    @Test
    void admin_listaTodasLasConsultas_200() throws Exception {
        when(tS.list()).thenReturn(List.of());

        mockMvc.perform(get("/api/triaje/Listar").with(token("admin@clinica.pe", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void analizar_preguntaFueraDeTema_200ConMensajeDeRechazo() throws Exception {
        when(tS.analizar(anyString(), any(TriajeRequestDTO.class))).thenReturn(new TriajeResponseDTO(
                0, null, null, null, "Soy el asistente de síntomas de SaludCerca.", List.of(),
                "No es un diagnostico", Triajes.ORIGEN_IA, List.of(), LocalDateTime.of(2026, 11, 27, 10, 0), true));

        mockMvc.perform(post("/api/triaje/Analizar").with(token("ana@mail.com", "PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sintomas\": \"cual es la temperatura de San Miguel hoy\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fueraDeTema").value(true))
                .andExpect(jsonPath("$.especialidad").doesNotExist())
                .andExpect(jsonPath("$.medicos.length()").value(0));
    }
}
