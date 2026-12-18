package br.com.cliniccare.controller;

import br.com.cliniccare.domain.*; import br.com.cliniccare.repository.*; import br.com.cliniccare.tenant.*;
import com.fasterxml.jackson.databind.JsonNode; import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.springframework.beans.factory.annotation.Value; import org.springframework.core.io.*; import org.springframework.http.*; import org.springframework.transaction.annotation.Transactional; import org.springframework.web.bind.annotation.*; import org.springframework.web.multipart.MultipartFile;
import java.nio.file.*; import java.security.*; import java.time.Instant; import java.util.*; import java.util.zip.ZipFile; import javax.xml.parsers.DocumentBuilderFactory;

@RestController @RequestMapping("/api/clinical-records")
public class ClinicalController {
 private static final Set<String> TYPES=Set.of("EVOLUTION","EVALUATION","ANAMNESIS","DISCHARGE","REPORT","PRESCRIPTION");
 private static final Set<String> MIME=Set.of("application/pdf","image/jpeg","image/png","text/plain","application/vnd.openxmlformats-officedocument.wordprocessingml.document");
 private final ClinicalRecordRepository records;private final ClinicalAttachmentRepository attachments;private final PatientRepository patients;private final AppointmentRepository appointments;private final br.com.cliniccare.repository.AppUserRepository users;private final org.springframework.jdbc.core.JdbcTemplate jdbc;private final TenantScope scope;private final Path uploads;private final br.com.cliniccare.service.TherapistAccessService therapistAccess;private final br.com.cliniccare.service.AuditService auditService;private final br.com.cliniccare.service.TenantPlanService planService;
 public ClinicalController(ClinicalRecordRepository r,ClinicalAttachmentRepository a,PatientRepository p,AppointmentRepository appointments,br.com.cliniccare.repository.AppUserRepository users,org.springframework.jdbc.core.JdbcTemplate jdbc,TenantScope s,@Value("${app.uploads-dir}") String dir,br.com.cliniccare.service.TherapistAccessService tas,br.com.cliniccare.service.AuditService auditService,br.com.cliniccare.service.TenantPlanService planService){records=r;attachments=a;patients=p;this.appointments=appointments;this.users=users;this.jdbc=jdbc;scope=s;uploads=Paths.get(dir).toAbsolutePath().normalize();therapistAccess=tas;this.auditService=auditService;this.planService=planService;}
 public record RecordRequest(UUID patientId,UUID appointmentId,String specialtyCode,String templateCode,String title,JsonNode content,String recordType){}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINICAL_READ')")
 @GetMapping @Transactional public List<ClinicalRecord> list(@RequestParam UUID patientId){planService.requireFeature("prontuario","Prontuário");UUID t=TenantAccess.tenantId();scope.activate(t);therapistAccess.requirePatient(t,patientId);List<ClinicalRecord> found=records.findAllByTenantIdAndPatientIdOrderByCreatedAtDesc(t,patientId);auditService.log(t,TenantAccess.userId(),"CLINICAL_RECORD_LIST","clinical_record",null,Map.of("patientId",patientId.toString(),"count",found.size()));return found;}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINICAL_WRITE')")
 @PostMapping @Transactional public ClinicalRecord create(@RequestBody RecordRequest r){
  planService.requireFeature("prontuario","Prontuário");
  if(!isClinicalAuthor()) throw new org.springframework.security.access.AccessDeniedException("Somente profissionais assistenciais podem criar registros clínicos.");
  UUID t=TenantAccess.tenantId();scope.activate(t);if(r.patientId()==null)throw new IllegalArgumentException("Selecione o paciente.");Patient patient=patients.findByIdAndTenantId(r.patientId(),t).orElseThrow(()->new IllegalArgumentException("Paciente não pertence a esta clínica."));if(!"ACTIVE".equals(patient.getStatus()))throw new IllegalArgumentException("Não é possível criar prontuário para paciente inativo ou anonimizado.");validateRecordText(r);therapistAccess.requirePatient(t,r.patientId());String resolvedSpecialty=r.specialtyCode();if(r.appointmentId()!=null){Appointment ap=appointments.findByIdAndTenantId(r.appointmentId(),t).orElseThrow(()->new IllegalArgumentException("Agendamento não pertence a esta clínica."));if(!r.patientId().equals(ap.getPatientId()))throw new IllegalArgumentException("O agendamento selecionado pertence a outro paciente.");if(!TenantAccess.userId().equals(ap.getTherapistId()))throw new org.springframework.security.access.AccessDeniedException("Somente o profissional responsável pelo atendimento pode criar seu registro clínico.");if(ap.getSpecialtyCode()!=null&&!ap.getSpecialtyCode().isBlank())resolvedSpecialty=ap.getSpecialtyCode();else resolvedSpecialty=users.findByIdAndTenantId(ap.getTherapistId(),t).map(AppUser::getSpecialtyCode).orElse(resolvedSpecialty);}else if(resolvedSpecialty==null||resolvedSpecialty.isBlank()){resolvedSpecialty=users.findByIdAndTenantId(TenantAccess.userId(),t).map(AppUser::getSpecialtyCode).orElse(null);if(resolvedSpecialty==null||resolvedSpecialty.isBlank()){List<String> assignedSpecialties=jdbc.query("SELECT u.specialty_code FROM patient_provider_links l JOIN app_users u ON u.id=l.user_id WHERE l.tenant_id=? AND l.patient_id=? AND u.active=TRUE ORDER BY u.full_name LIMIT 1",(rs,rowNum)->rs.getString(1),t,r.patientId());if(!assignedSpecialties.isEmpty())resolvedSpecialty=assignedSpecialties.get(0);}}String type=r.recordType()==null||r.recordType().isBlank()?"EVOLUTION":r.recordType().trim().toUpperCase(Locale.ROOT);if(!TYPES.contains(type))throw new IllegalArgumentException("Tipo de registro inválido.");ClinicalRecord c=new ClinicalRecord();c.setTenantId(t);c.setPatientId(r.patientId());c.setAppointmentId(r.appointmentId());c.setAuthorId(TenantAccess.userId());c.setSpecialtyCode(resolvedSpecialty);c.setTemplateCode(r.templateCode());c.setTitle(r.title()==null||r.title().isBlank()?"Registro clínico":r.title().trim());c.setContent(r.content()==null?JsonNodeFactory.instance.objectNode():r.content());c.setRecordType(type);return records.save(c);}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINICAL_READ')")
 @GetMapping("/{id}") @Transactional public ClinicalRecord get(@PathVariable UUID id){planService.requireFeature("prontuario","Prontuário");UUID t=TenantAccess.tenantId();scope.activate(t);ClinicalRecord record=records.findByIdAndTenantId(id,t).orElseThrow(()->new NoSuchElementException("Registro clínico não encontrado."));therapistAccess.requirePatient(t,record.getPatientId());auditService.log(t,TenantAccess.userId(),"CLINICAL_RECORD_VIEW","clinical_record",record.getId(),Map.of("patientId",record.getPatientId().toString()));return record;}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINICAL_WRITE')")
 @PutMapping("/{id}") @Transactional public ClinicalRecord update(@PathVariable UUID id,@RequestBody RecordRequest r){ClinicalRecord c=get(id);if(!TenantAccess.userId().equals(c.getAuthorId()))throw new org.springframework.security.access.AccessDeniedException("Somente o autor pode editar o próprio rascunho.");if(!"DRAFT".equals(c.getStatus()))throw new IllegalArgumentException("Somente rascunhos podem ser alterados.");if(!isClinicalAuthor())throw new org.springframework.security.access.AccessDeniedException("Somente o profissional autor pode editar o rascunho.");validateRecordText(r);if(r.title()!=null)c.setTitle(r.title().trim());if(r.content()!=null)c.setContent(r.content());if(r.templateCode()!=null)c.setTemplateCode(r.templateCode());auditService.log(TenantAccess.tenantId(),TenantAccess.userId(),"CLINICAL_RECORD_UPDATE","clinical_record",c.getId(),Map.of("status","DRAFT"));return records.save(c);}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINICAL_WRITE')")
 @PostMapping("/{id}/sign") @Transactional public Map<String,Object> sign(@PathVariable UUID id){
  ClinicalRecord c=get(id);
  UUID signerId=TenantAccess.userId();
  String signerRole=TenantAccess.principal().role();
  if(!isClinicalAuthor() || !signerId.equals(c.getAuthorId()))
   throw new org.springframework.security.access.AccessDeniedException("Somente o profissional autor deste registro pode assiná-lo.");
  if("SIGNED".equals(c.getStatus()))return Map.of("status","SIGNED","signedAt",c.getSignedAt(),"signedBy",c.getSignedBy()==null?c.getAuthorId():c.getSignedBy(),"signatureHash",c.getSignatureHash());
  Instant now=Instant.now();c.setSignedAt(now);c.setSignedBy(signerId);c.setStatus("SIGNED");
  c.setSignatureHash(sha256(c.getId()+"|"+c.getTenantId()+"|"+c.getPatientId()+"|"+c.getAppointmentId()+"|"+c.getRecordType()+"|"+c.getTitle()+"|"+c.getAuthorId()+"|"+signerId+"|"+now+"|"+c.getContent()+"|DECLARACAO_ATENDIMENTO_CONCLUIDO"));
  records.save(c);
  auditService.log(c.getTenantId(),signerId,"CLINICAL_RECORD_SIGN","clinical_record",c.getId(),Map.of("signedBy",signerId.toString(),"signedAt",now.toString()));
  return Map.of("status",c.getStatus(),"signedAt",now,"signedBy",signerId,"signatureHash",c.getSignatureHash(),"declaracao","Ao assinar, o profissional declara que o atendimento descrito neste registro foi efetivamente realizado e que as informações registradas correspondem ao atendimento prestado.","observacao","Assinatura eletrônica simples para registro de integridade; não equivale a certificado ICP-Brasil. Integração com gov.br poderá ser adicionada futuramente.");
 }
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINICAL_WRITE')")
 @PostMapping(value="/{id}/attachments",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @Transactional public Map<String,Object> upload(@PathVariable UUID id,@RequestParam("file") MultipartFile file) throws Exception {planService.requireFeature("prontuario","Prontuário");UUID t=TenantAccess.tenantId();scope.activate(t);ClinicalRecord record=get(id);requireAttachmentManager(record);if("SIGNED".equals(record.getStatus()))throw new IllegalArgumentException("Não é permitido adicionar anexos após a assinatura do registro.");if(file.isEmpty()||file.getSize()>15L*1024*1024)throw new IllegalArgumentException("O arquivo deve possuir conteúdo e ter até 15 MB.");String mime=file.getContentType()==null?"application/octet-stream":file.getContentType();if(!MIME.contains(mime)||!matchesFileSignature(file,mime))throw new IllegalArgumentException("Tipo de arquivo não permitido ou conteúdo incompatível. Envie PDF, JPG, PNG, TXT ou DOCX válido.");String original=Optional.ofNullable(file.getOriginalFilename()).orElse("anexo").replaceAll("[\\r\\n\\\\/]","_");if(original.length()>180)original=original.substring(original.length()-180);jdbc.queryForObject("select pg_advisory_xact_lock(hashtext(?))",Object.class,t+":uploads");Long recordCount=jdbc.queryForObject("SELECT count(*) FROM clinical_attachments WHERE tenant_id=? AND clinical_record_id=?",Long.class,t,id);Long tenantBytes=jdbc.queryForObject("SELECT coalesce(sum(size_bytes),0) FROM clinical_attachments WHERE tenant_id=?",Long.class,t);if(recordCount!=null&&recordCount>=20)throw new IllegalArgumentException("Limite de 20 anexos por registro atingido.");br.com.cliniccare.domain.Plan plan=planService.currentPlan();long quotaBytes=attachmentQuotaBytes(plan.getCode());if(tenantBytes!=null&&tenantBytes+file.getSize()>quotaBytes)throw new IllegalArgumentException("Cota de anexos do plano "+plan.getName()+" atingida ("+(quotaBytes/(1024L*1024*1024))+" GB). Faça upgrade do plano para enviar mais anexos; os arquivos já enviados continuam acessíveis.");String stored=UUID.randomUUID().toString();Path folder=uploads.resolve(t.toString()).resolve(id.toString()).normalize();if(!folder.startsWith(uploads))throw new IllegalArgumentException("Caminho inválido.");Files.createDirectories(folder);Path target=folder.resolve(stored);Files.copy(file.getInputStream(),target,StandardCopyOption.REPLACE_EXISTING);ClinicalAttachment a=new ClinicalAttachment();a.setTenantId(t);a.setClinicalRecordId(id);a.setOriginalName(original);a.setStoredName(stored);a.setContentType(mime);a.setSizeBytes(file.getSize());a.setStoragePath(target.toString());a.setUploadedBy(TenantAccess.userId());attachments.save(a);return Map.of("id",a.getId(),"originalName",original,"contentType",mime,"sizeBytes",a.getSizeBytes());}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINICAL_READ')")
 @GetMapping("/{id}/attachments") @Transactional public List<Map<String,Object>> listAttachments(@PathVariable UUID id){UUID t=TenantAccess.tenantId();scope.activate(t);get(id);return attachments.findAllByTenantIdAndClinicalRecordIdOrderByCreatedAtDesc(t,id).stream().map(a->Map.<String,Object>of("id",a.getId(),"originalName",a.getOriginalName(),"contentType",a.getContentType(),"sizeBytes",a.getSizeBytes(),"createdAt",a.getCreatedAt())).toList();}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINICAL_WRITE')")
 @DeleteMapping("/attachments/{attachmentId}") @Transactional
 public Map<String,String> deleteAttachment(@PathVariable UUID attachmentId) throws Exception {
  planService.requireFeature("prontuario","Prontuário");UUID t=TenantAccess.tenantId();scope.activate(t);
  ClinicalAttachment attachment=attachments.findByIdAndTenantId(attachmentId,t)
      .orElseThrow(()->new NoSuchElementException("Anexo não encontrado."));
  ClinicalRecord record=records.findByIdAndTenantId(attachment.getClinicalRecordId(),t)
      .orElseThrow(()->new NoSuchElementException("Registro clínico não encontrado."));
  therapistAccess.requirePatient(t,record.getPatientId());requireAttachmentManager(record);
  if("SIGNED".equals(record.getStatus()))throw new IllegalArgumentException("Não é permitido excluir anexos de um registro assinado.");
  Path path=Paths.get(attachment.getStoragePath()).toAbsolutePath().normalize();
  if(!path.startsWith(uploads))throw new IllegalArgumentException("Caminho do anexo inválido.");
  Files.deleteIfExists(path);
  attachments.delete(attachment);
  return Map.of("mensagem","Anexo excluído com sucesso.");
 }

 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINICAL_READ')")
 @GetMapping("/attachments/{attachmentId}/download") @Transactional
 public ResponseEntity<Resource> download(@PathVariable UUID attachmentId) throws Exception {
  planService.requireFeature("prontuario","Prontuário");UUID t=TenantAccess.tenantId();scope.activate(t);
  ClinicalAttachment a=attachments.findByIdAndTenantId(attachmentId,t).orElseThrow(()->new NoSuchElementException("Anexo não encontrado."));
  ClinicalRecord record=records.findByIdAndTenantId(a.getClinicalRecordId(),t).orElseThrow(()->new NoSuchElementException("Registro clínico não encontrado."));
  therapistAccess.requirePatient(t,record.getPatientId());
  auditService.log(t,TenantAccess.userId(),"CLINICAL_ATTACHMENT_DOWNLOAD","clinical_attachment",a.getId(),Map.of("recordId",record.getId().toString()));
  Path path=Paths.get(a.getStoragePath()).toAbsolutePath().normalize();
  if(!path.startsWith(uploads)||!Files.exists(path))throw new NoSuchElementException("Arquivo não encontrado.");
  Resource resource=new UrlResource(path.toUri());
  return ResponseEntity.ok().contentType(MediaType.parseMediaType(a.getContentType()))
      .header(HttpHeaders.CONTENT_DISPOSITION,(a.getContentType().startsWith("image/")?ContentDisposition.inline():ContentDisposition.attachment()).filename(a.getOriginalName()).build().toString())
      .header(HttpHeaders.CACHE_CONTROL,"no-store").body(resource);
 }

 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINICAL_READ')")
 @GetMapping(value="/attachments/{attachmentId}/preview",produces=MediaType.TEXT_HTML_VALUE) @Transactional
 public ResponseEntity<String> previewDocx(@PathVariable UUID attachmentId) throws Exception {
  planService.requireFeature("prontuario","Prontuário");UUID t=TenantAccess.tenantId();scope.activate(t);
  ClinicalAttachment a=attachments.findByIdAndTenantId(attachmentId,t).orElseThrow(()->new NoSuchElementException("Anexo não encontrado."));
  ClinicalRecord record=records.findByIdAndTenantId(a.getClinicalRecordId(),t).orElseThrow(()->new NoSuchElementException("Registro clínico não encontrado."));
  therapistAccess.requirePatient(t,record.getPatientId());
  auditService.log(t,TenantAccess.userId(),"CLINICAL_ATTACHMENT_PREVIEW","clinical_attachment",a.getId(),Map.of("recordId",record.getId().toString()));
  if(!"application/vnd.openxmlformats-officedocument.wordprocessingml.document".equals(a.getContentType()))
      throw new IllegalArgumentException("A pré-visualização HTML é exclusiva de documentos DOCX.");
  Path path=Paths.get(a.getStoragePath()).toAbsolutePath().normalize();
  if(!path.startsWith(uploads)||!Files.exists(path))throw new NoSuchElementException("Arquivo não encontrado.");
  StringBuilder html=new StringBuilder("<!doctype html><html lang='pt-BR'><meta charset='utf-8'><style>body{font:15px Arial,sans-serif;line-height:1.65;color:#25344a;padding:28px;max-width:900px;margin:auto}p{margin:0 0 12px}</style><body>");
  try(ZipFile zip=new ZipFile(path.toFile())) {
   var entry=zip.getEntry("word/document.xml"); if(entry==null)throw new IllegalArgumentException("Documento DOCX inválido.");
   DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();factory.setNamespaceAware(true);
   factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
   factory.setFeature("http://xml.org/sax/features/external-general-entities",false);
   factory.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
   if(entry.getSize()>5L*1024*1024)throw new IllegalArgumentException("Documento DOCX expandido excede o limite de pré-visualização.");byte[] xml;try(var in=zip.getInputStream(entry)){xml=in.readNBytes(5*1024*1024+1);}if(xml.length>5*1024*1024)throw new IllegalArgumentException("Documento DOCX expandido excede o limite de pré-visualização.");var doc=factory.newDocumentBuilder().parse(new java.io.ByteArrayInputStream(xml));
   var paragraphs=doc.getElementsByTagNameNS("http://schemas.openxmlformats.org/wordprocessingml/2006/main","p");
   for(int i=0;i<paragraphs.getLength();i++) { var p=paragraphs.item(i);var texts=((org.w3c.dom.Element)p).getElementsByTagNameNS("http://schemas.openxmlformats.org/wordprocessingml/2006/main","t");StringBuilder line=new StringBuilder();for(int j=0;j<texts.getLength();j++)line.append(texts.item(j).getTextContent());if(!line.isEmpty())html.append("<p>").append(escapeHtml(line.toString())).append("</p>"); }
  }
  html.append("</body></html>");
  return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).header(HttpHeaders.CACHE_CONTROL,"no-store").body(html.toString());
 }
 private void validateRecordText(RecordRequest r){if(r.title()!=null&&r.title().trim().length()>180)throw new IllegalArgumentException("O título deve ter até 180 caracteres.");if(r.content()!=null&&r.content().toString().length()>100000)throw new IllegalArgumentException("O conteúdo do prontuário excede o tamanho permitido.");}
 private void requireAttachmentManager(ClinicalRecord record){if(!TenantAccess.userId().equals(record.getAuthorId())&&!"CLINIC_OWNER".equals(TenantAccess.principal().role()))throw new org.springframework.security.access.AccessDeniedException("Somente o autor do registro ou o proprietário pode gerenciar anexos.");}
 private String escapeHtml(String value){return value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
 private boolean isClinicalAuthor(){
  String role=TenantAccess.principal().role();
  if("THERAPIST".equals(role))return true;
  if(!"CLINIC_OWNER".equals(role))return false;
  return users.findByIdAndTenantId(TenantAccess.userId(),TenantAccess.tenantId())
      .map(u->u.getSpecialtyCode()!=null&&!u.getSpecialtyCode().isBlank()).orElse(false);
 }
 private boolean matchesFileSignature(MultipartFile file,String mime) throws Exception {byte[] bytes=file.getBytes();if(bytes.length==0)return false;return switch(mime){case "application/pdf" -> startsWith(bytes,new byte[]{0x25,0x50,0x44,0x46,0x2D});case "image/png" -> startsWith(bytes,new byte[]{(byte)0x89,0x50,0x4E,0x47,0x0D,0x0A,0x1A,0x0A});case "image/jpeg" -> bytes.length>=3&&(bytes[0]&0xFF)==0xFF&&(bytes[1]&0xFF)==0xD8&&(bytes[2]&0xFF)==0xFF;case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> startsWith(bytes,new byte[]{0x50,0x4B,0x03,0x04});case "text/plain" -> {String sample=new String(bytes,java.nio.charset.StandardCharsets.UTF_8);yield !sample.contains("\uFFFD")&&sample.indexOf('\0')<0&&!sample.toLowerCase(Locale.ROOT).contains("<script")&&!sample.toLowerCase(Locale.ROOT).contains("<html");}default -> false;};}
 private boolean startsWith(byte[] value,byte[] prefix){if(value.length<prefix.length)return false;for(int i=0;i<prefix.length;i++)if(value[i]!=prefix[i])return false;return true;}
 private String sha256(String v){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(v.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}

 // Cota total de anexos por plano: prontuário tem guarda longa por lei, então o
 // teto acompanha o plano (trial já nasce no plano Clínica). Código desconhecido
 // cai na menor cota, sem barrar leitura/download do que já existe.
 private long attachmentQuotaBytes(String planCode){
  long gb=1024L*1024*1024;
  return switch(planCode==null?"":planCode){
   case "REDE" -> 200*gb;
   case "CLINICA" -> 50*gb;
   case "CONSULTORIO" -> 10*gb;
   default -> 2*gb; // SOLO e qualquer código legado/desconhecido
  };
 }
}
