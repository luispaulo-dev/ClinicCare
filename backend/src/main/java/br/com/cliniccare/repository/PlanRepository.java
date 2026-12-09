package br.com.cliniccare.repository;
import br.com.cliniccare.domain.Plan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface PlanRepository extends JpaRepository<Plan, UUID> { Optional<Plan> findByCodeAndActiveTrue(String code); List<Plan> findAllByActiveTrueOrderByMonthlyPriceAsc(); }
