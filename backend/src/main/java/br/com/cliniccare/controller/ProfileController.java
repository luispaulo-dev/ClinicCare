package br.com.cliniccare.controller;

import br.com.cliniccare.domain.AppUser;
import br.com.cliniccare.domain.Tenant;
import br.com.cliniccare.repository.AppUserRepository;
import br.com.cliniccare.repository.TenantRepository;
import br.com.cliniccare.tenant.TenantAccess;
import br.com.cliniccare.tenant.TenantScope;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.*;
import java.util.*;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    private final AppUserRepository users;
    private final TenantScope scope;
    private final TenantRepository tenants;
    private final Path uploads;

    public ProfileController(AppUserRepository users, TenantScope scope, TenantRepository tenants, @Value("${app.uploads-dir}") String dir) {
        this.users=users; this.scope=scope; this.tenants=tenants; this.uploads=Paths.get(dir).toAbsolutePath().normalize();
    }

    @GetMapping @Transactional(readOnly=true)
    public Map<String,Object> getProfile() {
        AppUser user=current();
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("id",user.getId()); result.put("fullName",user.getFullName()); result.put("email",user.getEmail());
        result.put("role",user.getRole()); result.put("specialtyCode",user.getSpecialtyCode());
        result.put("profilePhotoAvailable",user.getProfilePhotoPath()!=null);
        Tenant tenant=tenants.findById(TenantAccess.tenantId()).orElse(null);
        boolean solo=tenant!=null&&tenant.isSoloMode()&&"CLINIC_OWNER".equals(user.getRole());
        result.put("soloMode",solo);
        if(solo){result.put("workDays",user.getWorkDays()==null?List.of():Arrays.asList(user.getWorkDays().split(",")));result.put("workStartTime",user.getWorkStartTime()==null?"09:00":user.getWorkStartTime().toString());result.put("workEndTime",user.getWorkEndTime()==null?"18:00":user.getWorkEndTime().toString());}
        return result;
    }

    public record ProfessionalSettings(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=30) String specialtyCode,
                                       @jakarta.validation.constraints.NotEmpty List<String> workDays,
                                       @jakarta.validation.constraints.NotNull java.time.LocalTime workStartTime,
                                       @jakarta.validation.constraints.NotNull java.time.LocalTime workEndTime) {}

    @PutMapping("/professional-settings") @Transactional
    public Map<String,Object> updateProfessionalSettings(@RequestBody @jakarta.validation.Valid ProfessionalSettings request) {
        AppUser user=current();
        Tenant tenant=tenants.findById(TenantAccess.tenantId()).orElseThrow();
        if(!tenant.isSoloMode()||!"CLINIC_OWNER".equals(user.getRole()))
            throw new org.springframework.security.access.AccessDeniedException("Esta configuração está disponível somente para o proprietário no modo Autônomo sem equipe.");
        Set<String> validDays=Set.of("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY");
        List<String> days=request.workDays().stream().filter(Objects::nonNull).map(String::trim).map(v -> v.toUpperCase(Locale.ROOT)).distinct().toList();
        if(days.isEmpty()||!validDays.containsAll(days))throw new IllegalArgumentException("Selecione dias de atendimento válidos.");
        if(!request.workEndTime().isAfter(request.workStartTime()))throw new IllegalArgumentException("O fim da jornada deve ser posterior ao início.");
        user.setSpecialtyCode(request.specialtyCode().trim().toUpperCase(Locale.ROOT));
        user.setWorkDays(String.join(",",days));user.setWorkStartTime(request.workStartTime());user.setWorkEndTime(request.workEndTime());
        users.save(user);
        return Map.of("mensagem","Especialidade e disponibilidade atualizadas.");
    }

    @PostMapping(value="/photo",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @Transactional
    public Map<String,Object> uploadPhoto(@RequestParam("file") MultipartFile file) throws Exception {
        AppUser user=current();
        if(file==null||file.isEmpty()||file.getSize()>5L*1024*1024) throw new IllegalArgumentException("Selecione uma foto de até 5 MB.");
        String type=file.getContentType();byte[] bytes=file.getBytes();
        boolean jpeg="image/jpeg".equals(type)&&bytes.length>=3&&(bytes[0]&255)==255&&(bytes[1]&255)==216&&(bytes[2]&255)==255;
        boolean png="image/png".equals(type)&&bytes.length>=8&&(bytes[0]&255)==137&&bytes[1]==80&&bytes[2]==78&&bytes[3]==71&&bytes[4]==13&&bytes[5]==10&&bytes[6]==26&&bytes[7]==10;
        if(!jpeg&&!png) throw new IllegalArgumentException("A foto deve ser JPG ou PNG válido.");
        Path folder=uploads.resolve("profiles").normalize();if(!folder.startsWith(uploads))throw new IllegalArgumentException("Caminho inválido.");
        Files.createDirectories(folder);
        String stored="profile-"+user.getId()+"-"+UUID.randomUUID()+(jpeg?".jpg":".png");
        Path target=folder.resolve(stored).normalize();if(!target.startsWith(folder))throw new IllegalArgumentException("Caminho inválido.");
        Files.write(target,bytes,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
        deletePrevious(user);
        user.setProfilePhotoPath(target.toString());user.setProfilePhotoContentType(type);users.save(user);
        return Map.of("mensagem","Foto de perfil atualizada.","profilePhotoAvailable",true);
    }

    @GetMapping("/photo") @Transactional(readOnly=true)
    public ResponseEntity<Resource> photo() throws Exception {
        AppUser user=current();
        if(user.getProfilePhotoPath()==null) throw new NoSuchElementException("Este perfil ainda não possui foto.");
        Path path=Paths.get(user.getProfilePhotoPath()).toAbsolutePath().normalize();
        Path profileRoot=uploads.resolve("profiles").normalize();
        if(!path.startsWith(profileRoot)||!Files.exists(path)) throw new NoSuchElementException("Foto de perfil não encontrada.");
        Resource resource=new UrlResource(path.toUri());
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(user.getProfilePhotoContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.inline().filename(path.getFileName().toString()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL,"no-store")
                .header("X-Content-Type-Options","nosniff").body(resource);
    }

    @DeleteMapping("/photo") @Transactional
    public Map<String,Object> deletePhoto() throws Exception {
        AppUser user=current();deletePrevious(user);user.setProfilePhotoPath(null);user.setProfilePhotoContentType(null);users.save(user);
        return Map.of("mensagem","Foto de perfil removida.","profilePhotoAvailable",false);
    }

    private AppUser current(){UUID tenant=TenantAccess.tenantId();scope.activate(tenant);return users.findByIdAndTenantId(TenantAccess.userId(),tenant).orElseThrow(()->new NoSuchElementException("Usuário não encontrado."));}
    private void deletePrevious(AppUser user)throws Exception{if(user.getProfilePhotoPath()!=null){Path old=Paths.get(user.getProfilePhotoPath()).toAbsolutePath().normalize();if(old.startsWith(uploads.resolve("profiles").normalize()))Files.deleteIfExists(old);}}
}
