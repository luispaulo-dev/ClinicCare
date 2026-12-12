# API REST

Base local: `http://localhost:8080/api`. A maioria das rotas exige `Authorization: Bearer <accessToken>`. O Swagger UI está em `/swagger-ui/index.html`.

## Autenticação

| Método | Rota | Descrição |
|---|---|---|
| POST | `/auth/register` | Cria clínica, proprietário, plano Básico trial e sessão. |
| POST | `/auth/login` | Autentica e emite tokens. |
| POST | `/auth/refresh` | Rotaciona refresh token. |
| POST | `/auth/logout` | Revoga refresh token enviado. |
| GET | `/auth/me` | Dados do principal autenticado. |
| POST | `/auth/change-password` | Altera senha e revoga refresh tokens. |

## Plataforma e clínica

- `GET /platform/plans` — planos disponíveis.
- `GET /platform/features` — recursos/limites do plano atual.
- `GET /platform/subscription` — assinatura atual.
- `POST /platform/subscription/plan` — `{ "planCode": "PRO" }`.
- `POST /platform/billing/simulate-payment` — simula pagamento e renova vencimento.
- `POST /platform/subscription/cancel` — cancela assinatura.
- `GET /clinic` e `PUT /clinic` — dados da clínica.
- `GET /super-admin/tenants`, `PATCH /super-admin/tenants/{id}/status`, `GET /super-admin/plans` — administração da plataforma.

## Pessoas e equipe

- `GET/POST /patients`, `GET/PUT/DELETE /patients/{id}` — gestão de pacientes; DELETE executa anonimização.
- `PATCH /patients/{id}/consent` — consentimento.
- O vínculo multi-clínica do portal é criado pela equipe via `POST /patients/{id}/portal-access`; `POST /portal/clinics/link` retorna acesso negado e não cria vínculos por correspondência de e-mail.
- `GET /patients/{id}/data-export` — exportação para solicitação de dados.
- `POST /patients/{id}/portal-access` — cria/reativa acesso do paciente.
- `GET/POST /patients/{patientId}/providers`, `DELETE /patients/{patientId}/providers/{userId}` — vínculos clínicos.
- `GET/POST /team`, `PUT /team/{id}`, `PATCH /team/{id}/status` — colaboradores. No POST/PUT, informe `employmentType` (`CLT` ou `SERVICE_PROVIDER`) e o campo de remuneração correspondente. Para CLT, inclua também `workDays` (lista de `MONDAY` a `SUNDAY`), `workStartTime`, `workEndTime`, `cltAbsenceCount` e `cltAbsenceMonth` (`AAAA-MM`). Para prestador, informe `hourlyRate`.

## Agenda e cadastros

- `GET /appointments/resources` — profissionais/unidades disponíveis conforme perfil.
- `GET /appointments?from=...&to=...` — agenda por intervalo ISO-8601; `GET /appointments?patientId=...` — histórico por paciente. Proprietário e recepção consultam a agenda geral; profissionais consultam somente os agendamentos atribuídos a si.
- `POST /appointments`, `PUT /appointments/{id}` e `DELETE /appointments/{id}` são exclusivos de proprietário e recepção, também protegidos no backend.
- `PATCH /appointments/{id}/status` aceita `SCHEDULED`, `CONFIRMED`, `IN_PROGRESS`, `COMPLETED`, `NO_SHOW_NOTICE`, `NO_SHOW`, `CANCELED` e `CANCELED_BY_PROFESSIONAL`. Profissionais só podem alterar os próprios atendimentos para `IN_PROGRESS`, `COMPLETED` ou `CANCELED_BY_PROFESSIONAL`.
- `GET/POST /catalog/{category}`, `PUT/DELETE /catalog/{category}/{id}`. Categorias aceitas: `specialties`, `sectors`, `rooms`, `availability`, `clinical-templates`, `questionnaires`, `scales`, `communications`, `schedule-blocks`.
- `GET/POST /units`, `PUT /units/{id}`.
- `GET/POST /cost-centers`, `PUT /cost-centers/{id}`.
- `GET /staff/schedule?from=...&to=...` — agenda simplificada para STAFF, sem dados do paciente e restrita a horários vinculados ao próprio usuário.

## Prontuário e portal

- `GET /clinical-records?patientId=...`, `POST /clinical-records`, `GET/PUT /clinical-records/{id}`.
- `POST /clinical-records/{id}/sign` — assina com hash de integridade.
- `POST /clinical-records/{id}/attachments` (multipart, campo `file`); `GET /clinical-records/{id}/attachments`; `GET /clinical-records/attachments/{attachmentId}/download`.
- Portal: `GET /portal/profile`, `/portal/appointments`, `/portal/records`, `/portal/payments`, `/portal/professionals`; `POST /portal/appointment-requests`; listagem/download de anexos em `/portal/records/{recordId}/attachments` e `/portal/documents/{attachmentId}/download`.

## Financeiro, relatórios e avisos

- Financeiro: `GET/POST /finance/entries`, `GET/PUT/DELETE /finance/entries/{id}`, `PATCH /finance/entries/{id}/settle`, `GET /finance/summary`. `GET /finance/entries` e `/finance/summary` aceitam `from`, `to`, `type=INCOME|EXPENSE|ALL` e `employmentType=CLT|SERVICE_PROVIDER|ALL`. Para associar uma despesa a colaborador, envie `employeeId`; vínculo é permitido somente em despesas.
- Relatórios: `GET /reports/overview`, `/reports/finance.csv`, `/reports/appointments.csv`, `/reports/payroll?month=AAAA-MM` e `/reports/payroll.csv?month=AAAA-MM`. A folha agrupa sessões `SCHEDULED`, `CONFIRMED`, `IN_PROGRESS`, `COMPLETED`, `NO_SHOW_NOTICE` e `NO_SHOW` no mês; `CANCELED` e `CANCELED_BY_PROFESSIONAL` ficam fora. CLT recebe o salário mensal fixo cadastrado. Para prestadores, as horas agendadas entram como previsão e a regra salva define quais faltas também são remuneradas; o valor é horas consideradas × valor/hora.
- Notificações: `GET /notifications`, `PATCH /notifications/{id}/read`, `POST /notifications/read-all`.
- Auditoria: `GET /audit?limit=100`.

## Convenções

- Datas e horários devem ser enviados em ISO-8601. A agenda armazena instantes UTC; a apresentação usa fuso brasileiro.
- IDs são UUID.
- Valores monetários são decimais em reais.
- Erros de validação retornam objeto com campo `erro`; conflitos de integridade retornam HTTP 409; falta de permissão retorna HTTP 403. Erros de comprimento excedido, campo obrigatório, referência inexistente e duplicidade são traduzidos em mensagens específicas sem expor SQL interno.
- O detalhe de autorização de cada operação está implementado no backend; esconder itens de menu na interface não é o controle de segurança.


### Folha e classificação de ausências (v6)

- `PATCH /api/team/{id}/payroll-policy` recebe `{"payrollAbsencePolicy":"INTEGRAL|WITHOUT_ABSENCES|WITHOUT_JUSTIFIED_ABSENCES"}` e grava a regra do prestador. `WITHOUT_JUSTIFIED_ABSENCES` desconta faltas com aviso prévio e paga faltas sem aviso.
- `PATCH /api/appointments/{id}/status` aceita `NO_SHOW_NOTICE` para falta justificada (com aviso prévio) e `NO_SHOW` para falta injustificada (sem aviso).
- `GET /api/reports/payroll?month=AAAA-MM` apresenta sessões agendadas, sessões concluídas, faltas com/sem aviso, horas separadas por situação, horas consideradas, regra individual e valor previsto.
- `DELETE /api/clinical-records/attachments/{attachmentId}` exclui o arquivo e o vínculo no banco, validando tenant, acesso ao paciente e caminho de armazenamento.

A regra de pagamento afeta apenas prestadores; CLT permanece com salário fixo mensal nesta versão.

- `GET /api/appointments?patientId={uuid}` retorna o histórico de atendimentos de um paciente, respeitando o vínculo do terapeuta e o tenant. Os filtros `from` e `to` continuam disponíveis para consultas por período.


### Agenda por perfil e jornada CLT (v8)

- Proprietário e recepção visualizam o quadro geral do dia e podem consultar períodos diferentes. Somente esses dois perfis podem criar, editar ou remover agendamentos.
- Terapeutas visualizam exclusivamente a própria agenda; abrir um atendimento redireciona ao prontuário do paciente com o atendimento selecionado.
- `CANCELED_BY_PROFESSIONAL` diferencia cancelamento pelo profissional de cancelamento administrativo (`CANCELED`).
- Para colaboradores CLT, `workDays`, `workStartTime`, `workEndTime`, `cltAbsenceCount` e `cltAbsenceMonth` são gravados em `app_users`. A jornada e a contagem de faltas são informativas, não alteram o salário fixo automaticamente.
- Filtros financeiros por regime consideram despesas com `employeeId` associado.

## v18 — Espaço autônomo sem equipe

### Cadastro público

`POST /api/auth/register` aceita `accountType: "SOLO"` para criar um espaço autônomo. Além dos dados de conta e do nome do espaço, envie `specialtyCode`, `workDays` (CSV com dias em inglês: `MONDAY,TUESDAY,...`), `workStartTime` e `workEndTime` no formato `HH:mm`. O sistema cria o tenant em modo `SOLO` e usa a conta `CLINIC_OWNER` como único profissional.

### Consulta do modo da clínica

`GET /api/clinic` inclui `operatingMode` (`TEAM` ou `SOLO`) e `soloMode` (booleano).

### Atualização da disponibilidade do proprietário

`GET /api/profile` informa `soloMode`, `workDays`, `workStartTime` e `workEndTime` para o proprietário de um tenant `SOLO`.

`PUT /api/profile/professional-settings` aceita:

```json
{
  "specialtyCode": "FISIO",
  "workDays": ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"],
  "workStartTime": "09:00",
  "workEndTime": "18:00"
}
```

O endpoint é exclusivo do proprietário no modo `SOLO`. As regras de disponibilidade são aproveitadas pela agenda administrativa e pelo calendário público do portal de pacientes.

### Restrições de equipe

Em tenants `SOLO`, `GET /api/team` e `GET /api/team/invitations` retornam listas vazias. Criação, edição, ativação, desligamento, geração e revogação de convites são bloqueadas no backend.
