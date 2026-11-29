package pe.edu.upc.proyect_arqui_backend.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.upc.proyect_arqui_backend.entities.Triajes;

import java.util.List;

@Repository
public interface ITriajesRepository extends JpaRepository<Triajes, Integer> {
    // Historial del usuario logueado, de la consulta mas reciente a la mas antigua
    List<Triajes> findByUsuarioCorreoOrderByFechaRegistroDesc(String correo);

    List<Triajes> findAllByOrderByFechaRegistroDesc();
}
