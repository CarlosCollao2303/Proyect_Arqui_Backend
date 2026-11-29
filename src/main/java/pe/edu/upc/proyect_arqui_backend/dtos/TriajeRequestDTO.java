package pe.edu.upc.proyect_arqui_backend.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Lo que el usuario le cuenta al asistente de sintomas
public class TriajeRequestDTO {
    @NotBlank(message = "Describe tus sintomas")
    @Size(min = 10, max = 1000, message = "Describe tus sintomas en 10 a 1000 caracteres")
    private String sintomas;

    // Opcional: desde cuando tiene los sintomas ("2 dias", "una semana"...)
    @Size(max = 100, message = "La duracion no puede pasar de 100 caracteres")
    private String duracion;

    // Opcional: ayuda a orientar (por ejemplo, Pediatria para un nino)
    @Min(value = 0, message = "La edad no puede ser negativa")
    @Max(value = 120, message = "La edad no puede ser mayor a 120")
    private Integer edad;

    public String getSintomas() {
        return sintomas;
    }

    public void setSintomas(String sintomas) {
        this.sintomas = sintomas;
    }

    public String getDuracion() {
        return duracion;
    }

    public void setDuracion(String duracion) {
        this.duracion = duracion;
    }

    public Integer getEdad() {
        return edad;
    }

    public void setEdad(Integer edad) {
        this.edad = edad;
    }
}
