package com.example.api.repository;

import com.example.api.model.EstadoReserva;
import com.example.api.model.Habitacion;
import com.example.api.model.Reserva;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    @Query("""
            SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END
            FROM Reserva r
            WHERE r.habitacion = :habitacion
              AND r.estado <> com.example.api.model.EstadoReserva.CANCELADA
              AND r.fechaEntrada < :salida
              AND r.fechaSalida > :entrada
            """)
    boolean existeTraslape(@Param("habitacion") Habitacion habitacion,
                           @Param("entrada") LocalDate entrada,
                           @Param("salida") LocalDate salida);

    @Query("""
            SELECT r FROM Reserva r
            WHERE (:estado IS NULL OR r.estado = :estado)
              AND (:huespedId IS NULL OR r.huesped.id = :huespedId)
            ORDER BY r.id ASC
            """)
    List<Reserva> buscarConFiltros(@Param("estado") EstadoReserva estado,
                                   @Param("huespedId") Long huespedId);
}