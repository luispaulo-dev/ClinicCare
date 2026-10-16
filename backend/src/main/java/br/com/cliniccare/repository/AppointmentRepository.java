package br.com.cliniccare.repository;
import br.com.cliniccare.domain.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {
 List<Appointment> findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(UUID tenantId, java.time.Instant from, java.time.Instant to);
 Optional<Appointment> findByIdAndTenantId(UUID id, UUID tenantId);
 @org.springframework.data.jpa.repository.Query("select count(a) from Appointment a where a.tenantId=:tenant and a.therapistId=:therapist and a.status not in ('CANCELED','CANCELED_BY_PROFESSIONAL','NO_SHOW','NO_SHOW_NOTICE') and a.startsAt < :endAt and a.endsAt > :startAt and (:excludeId is null or a.id <> :excludeId)")
 long countConflicts(@org.springframework.data.repository.query.Param("tenant") UUID tenant, @org.springframework.data.repository.query.Param("therapist") UUID therapist, @org.springframework.data.repository.query.Param("startAt") java.time.Instant start, @org.springframework.data.repository.query.Param("endAt") java.time.Instant end, @org.springframework.data.repository.query.Param("excludeId") UUID excludeId);
 @org.springframework.data.jpa.repository.Query("select count(a) from Appointment a where a.tenantId=:tenant and a.patientId=:patient and a.status not in ('CANCELED','CANCELED_BY_PROFESSIONAL','NO_SHOW','NO_SHOW_NOTICE') and a.startsAt < :endAt and a.endsAt > :startAt and (:excludeId is null or a.id <> :excludeId)")
 long countPatientConflicts(@org.springframework.data.repository.query.Param("tenant") UUID tenant, @org.springframework.data.repository.query.Param("patient") UUID patient, @org.springframework.data.repository.query.Param("startAt") java.time.Instant start, @org.springframework.data.repository.query.Param("endAt") java.time.Instant end, @org.springframework.data.repository.query.Param("excludeId") UUID excludeId);
 @org.springframework.data.jpa.repository.Query("select count(a) from Appointment a where a.tenantId=:tenant and :room is not null and a.room=:room and (:unit is null or a.unitId=:unit) and a.status not in ('CANCELED','CANCELED_BY_PROFESSIONAL','NO_SHOW','NO_SHOW_NOTICE') and a.startsAt < :endAt and a.endsAt > :startAt and (:excludeId is null or a.id <> :excludeId)")
 long countRoomConflicts(@org.springframework.data.repository.query.Param("tenant") UUID tenant, @org.springframework.data.repository.query.Param("unit") UUID unit, @org.springframework.data.repository.query.Param("room") String room, @org.springframework.data.repository.query.Param("startAt") java.time.Instant start, @org.springframework.data.repository.query.Param("endAt") java.time.Instant end, @org.springframework.data.repository.query.Param("excludeId") UUID excludeId);
 long countByTenantIdAndPatientId(UUID tenantId, UUID patientId);
 List<Appointment> findAllByTenantIdAndPatientIdOrderByStartsAtAsc(UUID tenantId, UUID patientId);
 long countByTenantId(UUID tenantId);
}
