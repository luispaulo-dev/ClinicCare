package br.com.cliniccare;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ClinicCareApplication {
    public static void main(String[] args) { SpringApplication.run(ClinicCareApplication.class, args); }
}
