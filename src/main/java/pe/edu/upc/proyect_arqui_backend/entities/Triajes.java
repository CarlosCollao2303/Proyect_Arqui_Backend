package pe.edu.upc.proyect_arqui_backend.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Cada consulta al asistente de sintomas (IA): que escribio el usuario, que
// especialidad se le sugirio y con que urgencia. Sirve como historial del paciente
// y como evidencia de los datos que usa la IA.
@Entity
@Table(name = "triajes")
public class Triajes {

    public static final String URGENCIA_BAJA = "BAJA";
    public static final String URGENCIA_MEDIA = "MEDIA";
    public static final String URGENCIA_ALTA = "ALTA";
    public static final String URGENCIA_EMERGENCIA = "EMERGENCIA";

    // Quien decidio el resultado: el modelo de IA o la regla de signos de alarma
    public static final String ORIGEN_IA = "IA";
    public static final String ORIGEN_ALARMA = "ALARMA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_triaje")
    private int idTriaje;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuarios usuario;

    @Column(name = "sintomas", nullable = false, columnDefinition = "TEXT")
    private String sintomas;

    // Null cuando es una emergencia: ahi no se recomienda agendar una cita
    @ManyToOne
    @JoinColumn(name = "especialidad_id")
    private Especialidades especialidad;

    @Column(name = "urgencia", nullable = false, length = 20)
    private String urgencia;

    @Column(name = "motivo", columnDefinition = "TEXT")
    private String motivo;

    @Column(name = "recomendaciones", columnDefinition = "TEXT")
    private String recomendaciones;

    @Column(name = "origen", nullable = false, length = 20)
    private String origen;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;

    public Triajes() {
    }

    public int getIdTriaje() {
        return idTriaje;
    }

    public void setIdTriaje(int idTriaje) {
        this.idTriaje = idTriaje;
    }

    public Usuarios getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuarios usuario) {
        this.usuario = usuario;
    }

    public String getSintomas() {
        return sintomas;
    }

    public void setSintomas(String sintomas) {
        this.sintomas = sintomas;
    }

    public Especialidades getEspecialidad() {
        return especialidad;
    }

    public void setEspecialidad(Especialidades especialidad) {
        this.especialidad = especialidad;
    }

    public String getUrgencia() {
        return urgencia;
    }

    public void setUrgencia(String urgencia) {
        this.urgencia = urgencia;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public String getRecomendaciones() {
        return recomendaciones;
    }

    public void setRecomendaciones(String recomendaciones) {
        this.recomendaciones = recomendaciones;
    }

    public String getOrigen() {
        return origen;
    }

    public void setOrigen(String origen) {
        this.origen = origen;
    }

    public LocalDateTime getFechaRegistro() {
        return fechaRegistro;
    }

    public void setFechaRegistro(LocalDateTime fechaRegistro) {
        this.fechaRegistro = fechaRegistro;
    }
}
