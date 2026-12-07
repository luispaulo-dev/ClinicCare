# ClinicCare v19 — massa de demonstração autônoma e correção do convite

## 1. Dois consultórios autônomos de demonstração

A migration `V18__demo_autonomos_com_agenda.sql` cria dois espaços independentes em `operating_mode = 'SOLO'`:

- **Espaço Movimento - Ana Ribeiro** (`demo-autonomo-ana`)
- **Consultório Vida Ativa - Marcos Lima** (`demo-autonomo-marcos`)

Cada espaço tem um único usuário com papel `CLINIC_OWNER`, atuando também como profissional responsável; 15 pacientes fictícios; vínculos paciente-profissional; unidade; especialidade; centro de custo; e receitas demonstrativas.

A agenda é gerada para 30 dias anteriores e 60 dias futuros, em dias de trabalho de segunda a sábado. São **sete atendimentos por dia útil por profissional**, nos horários 08h, 09h, 10h, 11h, 14h, 15h e 16h, com duração de uma hora. A janela de 91 dias contém 78 dias de trabalho (segunda a sábado): 546 atendimentos por consultório e 1.092 no total. Atendimentos em dias anteriores à data da migration ficam `COMPLETED`; os de hoje e futuros ficam `SCHEDULED`.

## 2. Credenciais

| Perfil | E-mail | Senha |
|---|---|---|
| Autônoma / proprietária | `autonomo.ana@cliniccare.demo` | `ClinicCare@2026` |
| Autônomo / proprietário | `autonomo.marcos@cliniccare.demo` | `ClinicCare@2026` |

As senhas são exclusivas do ambiente local de demonstração. Não usar em produção.

## 3. Correção do link de convite

### Causa

A tela `RegisterPage` redirecionava qualquer usuário já autenticado para o painel (`/app`, `/portal` ou `/admin`), mesmo quando a URL continha `?convite=...`. Ao abrir o link no mesmo navegador em que o proprietário estava conectado, o convite era descartado visualmente e o usuário retornava ao painel da clínica.

### Correção

Quando existe um token de convite e já há sessão ativa, a tela agora:

1. Consulta e exibe a clínica, a função e a validade do convite.
2. Identifica a conta que está conectada no navegador.
3. Explica que o convite pertence a outra pessoa.
4. Oferece **Sair e continuar com o convite**.
5. Após logout local/remoto, mantém a mesma URL e exibe o formulário do funcionário.

Sem token de convite, o redirecionamento normal de usuários autenticados permanece igual. O token continua sendo validado no backend, vinculado à clínica e à função, com expiração de sete dias e uso único.

## 4. Verificações necessárias no ambiente local

1. Aplicar a migration V18 pelo Flyway e conferir que os dois tenants estão com `operating_mode = SOLO`.
2. Entrar com cada conta autônoma e verificar sete horários ocupados em cada dia útil da agenda demonstrativa.
3. Conferir que os dias de domingo ficam fora da jornada.
4. Conferir que os atendimentos anteriores estão concluídos, e que hoje/futuro permanecem agendados.
5. Abrir a tela Equipe em cada consultório e confirmar que não há colaboradores nem opção de convite.
6. Com uma conta de proprietário da clínica TEAM, gerar um convite, copiar o link e abri-lo na mesma janela em que o proprietário está conectado.
7. Confirmar que aparece a etapa **Convite recebido**, com a clínica e a função corretas.
8. Clicar em **Sair e continuar com o convite**; confirmar que o formulário de funcionário aparece com o convite preservado.
9. Completar cadastro com outro e-mail e confirmar que o funcionário fica pendente para aprovação na clínica convidante.
10. Confirmar que o convite utilizado deixa de aparecer entre os convites pendentes.

## 5. Limites de validação desta entrega

A migration e o fluxo foram revisados estaticamente. A compilação completa do frontend e do backend e a execução em PostgreSQL/Docker devem ser confirmadas pelo `docker compose up -d --build` no ambiente local. Não considerar a execução integrada aprovada antes disso.
