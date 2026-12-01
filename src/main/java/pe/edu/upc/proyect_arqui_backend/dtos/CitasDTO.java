package pe.edu.upc.proyect_arqui_backend.dtos;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.LocalDateTime;

public class CitasDTO {
    private int idCita;

    // Sin @NotNull: si quien registra es PACIENTE se ignora y se usa su propio id.
    // CitasController lo exige a mano para ADMIN y MEDICO.
    private Integer idPaciente;

    // Sin @NotNull: si quien registra es MEDICO se ignora y se usa su propio id.
    // CitasController lo exige a mano para ADMIN y PACIENTE.
    private Integer idMedico;

    // Fecha y hora de la teleconsulta, sin zona horaria: "2026-12-01T15:30:00" (hora de Peru).
    @NotNull(message = "La fecha y hora programada es obligatoria")
    private LocalDateTime fechaHoraProgramada;

    @PositiveOrZero(message = "El tiempo de espera no puede ser negativo")
    private int tiempoEsperaMinutos;

    private String estado;

    public int getIdCita() {
        return idCita;
    }

    public void setIdCita(int idCita) {
        this.idCita = idCita;
    }

    public Integer getIdPaciente() {
        return idPaciente;
    }

    public void setIdPaciente(Integer idPaciente) {
        this.idPaciente = idPaciente;
    }

    public Integer getIdMedico() {
        return idMedico;
    }

    public void setIdMedico(Integer idMedico) {
        this.idMedico = idMedico;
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
}
