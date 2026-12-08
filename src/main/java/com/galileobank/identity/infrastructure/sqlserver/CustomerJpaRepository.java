package com.galileobank.identity.infrastructure.sqlserver;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Consultas de Spring Data sobre {@link CustomerRecord}. Solo se ven las cuentas {@code PENDING} y {@code ACTIVE}:
 * una cuenta suspendida o cerrada se comporta como inexistente (en el login da «credenciales incorrectas», que es
 * lo seguro), y su documento queda libre (la base solo exige documento único entre las no cerradas).
 */
interface CustomerJpaRepository extends JpaRepository<CustomerRecord, Long> {

    String OPEN = "c.status in ('PENDING', 'ACTIVE')";

    @Query("select c from CustomerRecord c where c.publicId = :id and " + OPEN)
    Optional<CustomerRecord> findOpenByPublicId(@Param("id") UUID id);

    /** Igual que la anterior pero bloquea la fila hasta terminar la transacción: cambios simultáneos no se pisan. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CustomerRecord c where c.publicId = :id and " + OPEN)
    Optional<CustomerRecord> findOpenByPublicIdForUpdate(@Param("id") UUID id);

    @Query("select c from CustomerRecord c where c.username = :username and " + OPEN)
    Optional<CustomerRecord> findOpenByUsername(@Param("username") String username);

    /** Puede haber varias con el mismo correo sin verificar (la base solo exige unicidad entre las verificadas). */
    @Query("select c from CustomerRecord c where c.email = :email and " + OPEN + " order by c.customerId")
    List<CustomerRecord> findOpenByEmail(@Param("email") String email);

    @Query("select count(c) > 0 from CustomerRecord c where c.username = :username")
    boolean existsByUsername(@Param("username") String username);

    @Query("select count(c) > 0 from CustomerRecord c where c.email = :email and " + OPEN)
    boolean existsOpenByEmail(@Param("email") String email);

    @Query("select count(c) > 0 from CustomerRecord c where c.documentTypeId = :type and c.documentNumber = :number and "
            + OPEN)
    boolean existsOpenByDocument(@Param("type") short type, @Param("number") String number);
}
