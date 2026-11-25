# Contas de demonstração — ClinicCare v14.1

> Todas as contas abaixo são fictícias e pertencem à massa de demonstração criada pelas migrations `V4` e `V10`. A migration `V10__demo_multiclinicas_equipe_completa.sql` precisa ter sido aplicada pelo Flyway para que a segunda clínica e os colaboradores adicionais apareçam no banco.

**Senha comum de todas as contas listadas:** `ClinicCare@2026`

## Clínica 1 — Clínica Modelo ClinicCare

| Nome | E-mail | Papel |
|---|---|---|
| Mariana Oliveira - Proprietária | `proprietaria@cliniccare.demo` | Proprietário (`CLINIC_OWNER`) |
| Rafael Costa - Fisioterapeuta | `terapeuta@cliniccare.demo` | Terapeuta (`THERAPIST`) |
| Camila Santos - Recepção | `recepcao@cliniccare.demo` | Recepção (`RECEPTIONIST`) |
| Terapeuta 2 - Clínica 1 | `therapist2.clinica1@cliniccare.demo` | Terapeuta (`THERAPIST`) |
| Coordenação 1 - Clínica 1 | `coordinator1.clinica1@cliniccare.demo` | Coordenação (`COORDINATOR`) |
| Coordenação 2 - Clínica 1 | `coordinator2.clinica1@cliniccare.demo` | Coordenação (`COORDINATOR`) |
| Recepção 2 - Clínica 1 | `receptionist2.clinica1@cliniccare.demo` | Recepção (`RECEPTIONIST`) |
| Apoio 1 - Clínica 1 | `staff1.clinica1@cliniccare.demo` | Apoio (`STAFF`) |
| Apoio 2 - Clínica 1 | `staff2.clinica1@cliniccare.demo` | Apoio (`STAFF`) |
| Administrador 1 - Clínica 1 | `clinic_admin1.clinica1@cliniccare.demo` | Administrador (`CLINIC_ADMIN`) |
| Administrador 2 - Clínica 1 | `clinic_admin2.clinica1@cliniccare.demo` | Administrador (`CLINIC_ADMIN`) |

O terapeuta Rafael Costa e o segundo terapeuta têm 15 pacientes vinculados cada. Os dois pacientes de exemplo originais do V4 são mantidos e o seed completa o total do terapeuta original.

## Clínica 2 — Clínica Horizonte ClinicCare

| Nome | E-mail | Papel |
|---|---|---|
| André Martins - Proprietário | `andre.proprietario@cliniccare.demo` | Proprietário (`CLINIC_OWNER`) |
| Terapeuta 1 - Clínica 2 | `therapist1.clinica2@cliniccare.demo` | Terapeuta (`THERAPIST`) |
| Terapeuta 2 - Clínica 2 | `therapist2.clinica2@cliniccare.demo` | Terapeuta (`THERAPIST`) |
| Coordenação 1 - Clínica 2 | `coordinator1.clinica2@cliniccare.demo` | Coordenação (`COORDINATOR`) |
| Coordenação 2 - Clínica 2 | `coordinator2.clinica2@cliniccare.demo` | Coordenação (`COORDINATOR`) |
| Recepção 1 - Clínica 2 | `receptionist1.clinica2@cliniccare.demo` | Recepção (`RECEPTIONIST`) |
| Recepção 2 - Clínica 2 | `receptionist2.clinica2@cliniccare.demo` | Recepção (`RECEPTIONIST`) |
| Apoio 1 - Clínica 2 | `staff1.clinica2@cliniccare.demo` | Apoio (`STAFF`) |
| Apoio 2 - Clínica 2 | `staff2.clinica2@cliniccare.demo` | Apoio (`STAFF`) |
| Administrador 1 - Clínica 2 | `clinic_admin1.clinica2@cliniccare.demo` | Administrador (`CLINIC_ADMIN`) |
| Administrador 2 - Clínica 2 | `clinic_admin2.clinica2@cliniccare.demo` | Administrador (`CLINIC_ADMIN`) |

Cada terapeuta da Clínica 2 recebe 15 pacientes fictícios vinculados.

## Inicialização e dados já existentes

- As migrations Flyway são executadas quando a API inicia. Em banco que já aplicou o V10, o Flyway não repete o seed automaticamente.
- Em banco existente da v13/v14, a migration V10 deve ser aplicada uma única vez se ainda não estiver registrada em `flyway_schema_history`.
- Recriar containers sem apagar volumes **não apaga** pacientes, prontuários, clínica ou outros dados. O ajuste de sessão da v14.2 encerra somente os logins/tokens anteriores.
- Não use `docker compose down -v` para apenas reiniciar ou atualizar a aplicação.

## Acesso de demonstração — Portal do paciente

| Nome | E-mail | Papel | Senha |
|---|---|---|---|
| João Pedro Almeida - Portal | `joao.paciente@cliniccare.demo` | Paciente (`PATIENT`) | `ClinicCare@2026` |

Os demais pacientes criados pelo seed são registros clínicos/demográficos fictícios e não recebem automaticamente uma conta de login. O acesso ao portal deles deve ser habilitado individualmente pela clínica.

## Acesso de demonstração — Superadministrador

Não há uma conta Superadministrador fixa nos seeds V4/V10. Ela só é criada quando `SUPER_ADMIN_EMAIL` e `SUPER_ADMIN_PASSWORD` estão definidos no `.env` (senha com pelo menos 14 caracteres).
