package br.com.cliniccare.controller;

import br.com.cliniccare.domain.Appointment;
import br.com.cliniccare.repository.AppointmentRepository;
import br.com.cliniccare.tenant.TenantAccess;
import br.com.cliniccare.tenant.TenantScope;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/staff/schedule")
@org.springframework.security.access.prepost.PreAuthorize("hasRole('STAFF')")
public class StaffScheduleController {
    private final AppointmentRepository appointments;
    private final TenantScope scope;
    public StaffScheduleController(AppointmentRepository appointments,TenantScope scope){this.appointments=appointments;this.scope=scope;}
    @GetMapping @Transactional(readOnly=true)
    public List<Map<String,Object>> list(@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) Instant from,@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) Instant to){
        UUID tenant=TenantAccess.tenantId();scope.activate(tenant);if(!to.isAfter(from))throw new IllegalArgumentException("O fim do período deve ser posterior ao início.");
        return appointments.findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(tenant,from,to).stream()
            .filter(a -> TenantAccess.userId().equals(a.getTherapistId()))
            .map(a->Map.<String,Object>of("id",a.getId(),"title","Atendimento","startsAt",a.getStartsAt(),"endsAt",a.getEndsAt(),"status",a.getStatus(),"room",a.getRoom()==null?"":a.getRoom())).toList();
    }
}
