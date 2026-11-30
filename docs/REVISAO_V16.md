# ClinicCare v16 — cadastro, agenda e produção PJ

## 1. Cadastro público por tipo de perfil

A página `/cadastro` começa perguntando se a pessoa é paciente, funcionário ou proprietário de clínica.

- **Proprietário:** informa o nome da clínica; o sistema cria a clínica, o perfil `CLINIC_OWNER` e a assinatura de avaliação conforme o fluxo anterior.
- **Paciente:** escolhe uma clínica ativa e cria simultaneamente o cadastro `patients` e o usuário `PATIENT`, com acesso ao portal.
- **Funcionário:** escolhe a clínica e solicita uma das funções operacionais disponíveis (terapeuta, coordenação, recepção ou apoio). A conta nasce inativa e sem remuneração configurada. O proprietário/administrador precisa revisar a solicitação, cadastrar o regime, a remuneração e, para terapeutas, a disponibilidade, e só então ativar o acesso. Não há escolha de salário ou tarifa pelo próprio funcionário.

Endpoint público auxiliar: `GET /api/auth/clinics`, que retorna somente nome e slug de clínicas ativas.

## 2. Visão geral da recepção

O dashboard da recepção permanece na rota inicial `/app`. A recepcionista não é mais redirecionada automaticamente para `/app/agenda`; a agenda continua disponível pelo menu e pelos atalhos.

## 3. Bloqueio de conclusão antecipada

O backend rejeita as transições para `IN_PROGRESS`, `COMPLETED`, `NO_SHOW` e `NO_SHOW_NOTICE` quando o horário de início do agendamento ainda não foi alcançado. A interface também oculta essas opções antes do início. A validação no servidor é a regra definitiva, inclusive para chamadas diretas à API.

## 4. Disponibilidade no portal do paciente

- O paciente seleciona um profissional ativo e consulta o calendário mensal.
- Dias e horários disponíveis são verdes; horários ocupados, passados ou fora da jornada são vermelhos e não podem ser selecionados.
- Um dia só fica verde quando possui ao menos um horário livre.
- O endpoint de disponibilidade retorna apenas data, hora e estado de disponibilidade. Não retorna nome, identificador ou qualquer dado dos pacientes que ocupam os horários.
- A solicitação é revalidada no servidor (jornada, duração, futuro e conflito) antes de criar o agendamento com status `REQUESTED`.
- Solicitações pendentes também ocupam o horário, evitando que outro paciente solicite o mesmo período.

A disponibilidade é gerada com sessões de 60 minutos, em incrementos de 60 minutos a partir do início da jornada configurada do profissional. Quando a jornada não está cadastrada em perfis antigos, o sistema usa o padrão anterior de segunda a sexta, 09h–18h, até que o proprietário configure a jornada real.

## 5. Agenda e privacidade dos funcionários

- Terapeutas consultam somente os próprios agendamentos e pacientes vinculados a eles.
- A rota `GET /api/team/me/calendar?month=AAAA-MM` gera uma grade mensal com horários livres/ocupados. A lista de pacientes é obtida somente a partir dos agendamentos cujo `therapistId` corresponde ao profissional autenticado.
- Dias com horário livre são verdes; dias de jornada sem horários livres são vermelhos. O funcionário pode abrir dias vermelhos para consultar seus próprios atendimentos; dias fora da jornada ficam desabilitados.
- Horários livres são verdes, ocupados vermelhos e horários passados sem atendimento ficam neutros. Um horário ocupado abre o prontuário do paciente daquele próprio profissional.
- A rota é restrita ao perfil `THERAPIST` e não retorna pacientes, nomes ou dados de outros profissionais.
- A API de agendamentos também filtra itens por profissional para perfis de terapeuta; a agenda de apoio não expõe dados pessoais de pacientes.
- O dashboard da recepção e os perfis administrativos mantêm a visão operacional da clínica, conforme permissões já existentes.

## 6. Produção e remuneração PJ

- Terapeutas PJ têm a página **Minha produção** (`/app/minha-producao`) com filtros de data inicial e final, quantidade de atendimentos concluídos, horas realizadas, agendamentos e faltas no período.
- A estimativa variável é calculada por horas de atendimentos efetivamente concluídos multiplicadas pela tarifa horária cadastrada pela clínica. Agendamentos futuros, cancelamentos e faltas aparecem separadamente e não geram remuneração por sessão não realizada.
- A tarifa é definida pelo proprietário/administrador na gestão da equipe. Funcionários não recebem endpoint ou controle para editar a própria tarifa.
- PJ administrativo (coordenação, recepção, apoio e administração) continua no regime de valor bruto mensal fixo, sem depender de produção clínica.
- CLT continua com salário mensal fixo; faltas ficam registradas na agenda para auditoria e não alteram automaticamente o salário nesta versão.
- O relatório da folha e o detalhe do colaborador usam o mesmo critério de PJ terapeuta: somente atendimentos concluídos.

## 7. Arquivos principais alterados

- `backend/src/main/java/br/com/cliniccare/service/AuthService.java`
- `backend/src/main/java/br/com/cliniccare/controller/AuthController.java`
- `backend/src/main/java/br/com/cliniccare/controller/PortalController.java`
- `backend/src/main/java/br/com/cliniccare/controller/AppointmentController.java`
- `backend/src/main/java/br/com/cliniccare/controller/TeamController.java` (calendário individual mensal)
- `backend/src/main/java/br/com/cliniccare/controller/ReportsController.java`
- `frontend/src/pages/AuthPages.tsx`
- `frontend/src/pages/Pages.tsx` (calendário mensal individual do terapeuta)
- `frontend/src/styles.css` (cores e apresentação do calendário individual)
- `frontend/src/pages/MyPayrollPage.tsx`
- `frontend/src/pages/DetailPages.tsx`
- `frontend/src/App.tsx`
- `frontend/src/layouts/AppLayout.tsx`

## 8. Validação desta entrega

- 13 arquivos TypeScript/TSX analisados pelo parser do TypeScript: sem erros sintáticos.
- Fontes Java analisadas pelo parser do `javac`: sem diagnósticos sintáticos. O processo de compilação completa interrompe na ausência das dependências Spring/JPA no ambiente.
- `mvn` e `docker` não estão instalados neste ambiente; portanto, não foi possível executar o build Spring Boot, o build Docker nem os testes de integração contra PostgreSQL.
- O projeto deve ser validado localmente com Docker Compose antes de considerar os fluxos integrados aprovados.

## 9. Atualização local

Na pasta que contém `docker-compose.yml`:

```bash
sudo docker compose up -d --build --force-recreate
sudo docker compose ps
sudo docker compose logs --tail=200 api frontend
```

Não executar `docker compose down -v`; os dados e volumes existentes devem ser preservados.


> **Nota de versão:** a afirmação de que cada usuário possui vínculo com uma única clínica descreve o comportamento anterior à v17. A v17 introduz conta global de paciente com vínculos clínicos separados e seletor de clínica no Portal. Funcionários continuam vinculados a uma única clínica e passam a se cadastrar por convite. Consulte `docs/REVISAO_V17.md`.
