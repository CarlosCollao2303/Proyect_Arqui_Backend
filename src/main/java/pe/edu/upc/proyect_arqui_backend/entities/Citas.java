package pe.edu.upc.proyect_arqui_backend.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "citas")
public class Citas {
    public static final String ESTADO_PENDIENTE = "PENDIENTE";
    public static final List<String> ESTADOS = List.of(ESTADO_PENDIENTE, "ATENDIDA", "CANCELADA");
    // Cada teleconsulta dura 30 minutos: dos citas del mismo medico no pueden estar mas cerca
    public static final int DURACION_MINUTOS = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int idCita;

    @ManyToOne
    @JoinColumn(name = "paciente_id", nullable = false)
    private Usuarios paciente;

    @ManyToOne
    @JoinColumn(name = "medico_id", nullable = false)
    private Usuarios medico;

    @Column(name = "fecha_hora_programada", nullable = false)
    private LocalDateTime fechaHoraProgramada;

    @Column(name = "tiempo_espera_minutos")
    private int tiempoEsperaMinutos;

    @Column(name = "estado", nullable = false)
    private String estado;

    // Nombre de la sala de Jitsi Meet de la cita. Es aleatorio para que nadie
    // pueda adivinarlo y entrar a una consulta ajena.
    @Column(name = "sala_videollamada", unique = true)
    private String salaVideollamada;

    public Citas() {
    }

    public Citas(int idCita, Usuarios paciente, Usuarios medico, LocalDateTime fechaHoraProgramada, int tiempoEsperaMinutos, String estado) {
        this.idCita = idCita;
        this.paciente = paciente;
        this.medico = medico;
        this.fechaHoraProgramada = fechaHoraProgramada;
        this.tiempoEsperaMinutos = tiempoEsperaMinutos;
        this.estado = estado;
    }

    public int getIdCita() {
        return idCita;
    }

    public void setIdCita(int idCita) {
        this.idCita = idCita;
    }

    public Usuarios getPaciente() {
        return paciente;
    }

    public void setPaciente(Usuarios paciente) {
        this.paciente = paciente;
    }

    public Usuarios getMedico() {
        return medico;
    }

    public void setMedico(Usuarios medico) {
        this.medico = medico;
    }

    public LocalDateTime getFechaHoraProgramada() {
        return fechaHoraProgramada;
    }

    public void setFechaHoraProgramada(LocalDateTime fechaHoraProgramada) {
        this.fechaHoraProgramada = fechaHoraProgramada;
    }

    public int getTiempoEsperaMinutos() {
        return tiempoEsperaMinutos;
    }

    public void setTiempoEsperaMinutos(int tiempoEsperaMinutos) {
        this.tiempoEsperaMinutos = tiempoEsperaMinutos;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getSalaVideollamada() {
        return salaVideollamada;
    }

    public void setSalaVideollamada(String salaVideollamada) {
        this.salaVideollamada = salaVideollamada;
    }
}
