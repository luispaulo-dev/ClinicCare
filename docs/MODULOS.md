# Módulos e cobertura funcional

| Módulo | Cobertura incluída |
|---|---|
| Plataforma SaaS | Planos Básico, Profissional e Enterprise; trial de 14 dias; assinatura; alteração de plano; simulação de pagamento; lembretes em 10, 5, 3 dias e no vencimento. |
| Multi-tenancy | `tenant_id` em dados de domínio; contexto transacional; RLS e FORCE RLS nas tabelas clínicas/financeiras principais. |
| Identidade e segurança | Cadastro, login, JWT, refresh rotativo, logout, troca de senha, roles e matriz de permissões. |
| Gestão da clínica | Dados cadastrais, unidades, setores, especialidades, salas, disponibilidade e bloqueios em catálogo. |
| Pessoas | Pacientes, colaboradores, perfis, especialidades, vínculo paciente-profissional, consentimento, exportação e anonimização. |
| Agenda | Calendário com operações de criação/edição/cancelamento/status, recorrência semanal até 12 ocorrências, prevenção de conflitos de terapeuta/paciente/sala. |
| Prontuário | Evolução, avaliação, anamnese, alta, relatório e prescrição; conteúdo JSON por template; assinatura simples de integridade; anexos validados por tipo/tamanho. |
| Financeiro | Receitas, despesas, contas a receber/pagar, baixa, centros de custo, resumo de caixa e exportação. Disponível em Profissional e Enterprise. |
| Portal do paciente | Perfil, agenda, solicitação de agendamento, documentos assinados e pagamentos. Disponível em Profissional e Enterprise. |
| Relatórios | Visão geral, exportação CSV de agenda/financeiro e folha mensal automática separada em CLT (salário fixo) e prestadores (horas consideradas conforme a regra individual de faltas × valor/hora), com subtotais e total geral. Disponível em Profissional e Enterprise. |
| Notificações | Central interna; lembretes de vencimento. |
| Superadmin | Consulta de clínicas, status da clínica e listagem de planos. |

## Perfis

| Papel | Escopo principal |
|---|---|
| `SUPER_ADMIN` | Administração da plataforma. |
| `CLINIC_OWNER` | Todas as permissões da clínica. |
| `CLINIC_ADMIN` | Administração operacional, equipe, pessoas, clínica, leitura da agenda, prontuário, financeiro, planos, cadastros e relatórios. Na matriz atual não possui permissão para criar, editar ou cancelar agendamentos. |
| `COORDINATOR` | Gestão de pacientes, leitura da equipe/agenda, escrita clínica, cadastros e leitura financeira/relatórios. Não agenda, não altera status e não escreve no financeiro. |
| `THERAPIST` | Pacientes vinculados, agenda própria, prontuário e mudança de status dos próprios atendimentos dentro das transições permitidas. PJ também possui demonstrativo de produção. |
| `RECEPTIONIST` | Cadastro/edição administrativa de pacientes e gestão de agenda; não acessa conteúdo de prontuário, equipe ou financeiro. |
| `STAFF` | Acesso muito restrito à agenda simplificada e notificações. Não recebe dados de pacientes nessa agenda e não acessa outros módulos administrativos. |
| `PATIENT` | Portal de paciente com uma identidade de acesso global e um vínculo/cadastro local independente por clínica; troca de clínica no portal usa contexto autenticado próprio. |

## Como interpretar Cadastros e estrutura

- **Unidades** representam locais físicos de atendimento e podem ser associadas a agendamentos.
- **Centros de custo** guardam classificações administrativas/financeiras; a seleção do centro no formulário do lançamento ainda precisa ser ligada à interface.
- **Especialidades, setores e salas** são cadastros de referência. Nesta versão, especialidade ainda pode ser digitada diretamente no colaborador/atendimento, setor não altera permissões e sala ainda é informada como texto livre na agenda.
- **Templates, questionários e escalas** guardam configurações JSON. A tela de prontuário ainda não monta formulários automaticamente a partir desses registros.
- **Disponibilidade e bloqueios** são armazenados, mas não são aplicados automaticamente na validação de conflitos da agenda.
- **Mensagens** guardam modelos; envio automático por e-mail/WhatsApp não está conectado.

## Limites e pontos de extensão

1. A cobrança é simulada: não existe gateway real, emissão de boleto, PIX ou captura de cartão.
2. As notificações persistem dentro da aplicação. E-mail e WhatsApp estão previstos como canais, mas exigem implementação de adaptador e credenciais do provedor.
3. A assinatura de prontuário usa hash SHA-256 de integridade, não certificado digital ICP-Brasil nem assinatura qualificada/avançada regulamentada.
4. Templates, escalas e questionários são cadastros configuráveis em JSON; instrumentos clínicos padronizados por especialidade ainda precisam de desenho, versionamento e validação profissional.
5. Disponibilidade e bloqueios são armazenados como cadastros; os conflitos de agenda atualmente verificam sobreposição de terapeuta, paciente e sala, mas ainda não aplicam integralmente janelas de disponibilidade, feriados e regras de antecedência.
6. O storage de anexos é local ao volume Docker; ainda não há storage de objetos, antivírus, DLP ou política automatizada de retenção.
7. Os relatórios incluídos são agregados básicos e CSV; não há engine de BI avançada.
8. A folha de pagamento calcula apenas o valor-base cadastrado: salário mensal fixo para CLT ou horas consideradas pela regra individual de faltas multiplicadas pelo valor da hora do prestador. Não calcula encargos, impostos, benefícios, descontos, férias, 13º salário ou regras de convenção coletiva.
9. A interface inclui tema claro/escuro persistido no navegador, páginas de detalhe para pacientes, colaboradores, atendimentos, prontuários e lançamentos financeiros, além de detalhamento de indicadores e relatórios. Ainda requer testes com utilizadores e acessibilidade antes da adoção.


## Navegação e páginas de detalhe

- Os cartões de indicadores da Visão geral e do Financeiro abrem listas/relatórios com os registros que compõem cada total.
- Os itens de Pacientes, Equipe, Agenda, Prontuários e Financeiro abrem páginas próprias com dados associados e atalhos contextuais.
- O detalhe de um atendimento reúne informações administrativas e os registros clínicos do paciente vinculados ao atendimento ou à mesma data.
- O menu Workspace identifica o tenant ativo e oferece atalhos de configuração. Usuários internos pertencem a um tenant por sessão; pacientes podem possuir vínculos em várias clínicas e alternar o contexto no Portal do Paciente por emissão de novo token contextualizado.
- Relatórios possuem páginas de detalhamento por domínio e permitem revisar período/mês antes de exportar ou consultar os registros.


### Ficha do paciente e histórico

A ficha do paciente lista todos os atendimentos históricos; cada item abre o detalhe do atendimento. A ficha do colaborador consolida, por mês, sessões concluídas, faltas justificadas (com aviso prévio) e faltas injustificadas (sem aviso). Os atendimentos listados são clicáveis.

### Folha de prestadores

A regra configurável do prestador pode remunerar todas as horas não canceladas; somente sessões realizadas e ainda agendadas; ou sessões realizadas/agendadas mais faltas injustificadas (sem aviso), descontando faltas justificadas (com aviso). O relatório usa a duração agendada em horas multiplicada pelo valor-hora. CLT permanece com remuneração fixa mensal.

### Cadastros e estrutura

É uma área de cadastro, edição e desativação. Unidades alimentam os recursos da Agenda e centros de custo são usados na classificação financeira. Especialidades, setores e salas ficam registrados como referência; templates, questionários, escalas, disponibilidade, bloqueios e mensagens são configurações armazenadas sem automação completa nesta versão.


### Prévia de folha de prestadores
As horas das sessões SCHEDULED, CONFIRMED e IN_PROGRESS entram como previsão até que sejam concluídas, canceladas ou classificadas como falta. Sessões CANCELED são excluídas. As três regras selecionáveis controlam quais faltas são remuneradas.


A migração `V7__sincronizar_catalogos_e_ajustar_folha.sql` copia os setores e as especialidades já existentes nas tabelas legadas para `catalog_records`, que é a fonte consultada pela tela de Cadastros e estrutura. As linhas originais são preservadas.


## Agenda por perfil e jornada de trabalho (v8)

O proprietário, o administrador, a coordenação e a recepção podem consultar o quadro geral de atendimentos, com dia atual por padrão e filtros por período. Apenas proprietário e recepção podem criar, editar e cancelar agendamentos; a coordenação e o administrador possuem consulta somente leitura. Cada profissional visualiza somente os próprios horários, pode consultar outros períodos e abre o prontuário do paciente ao selecionar o atendimento.

O ciclo de status distingue presença confirmada, falta avisada, não comparecimento sem aviso, cancelamento pela recepção e cancelamento pelo profissional. A agenda é ordenada por horário.

Para colaboradores CLT, o cadastro inclui dias da semana, horário de entrada/saída e quantidade mensal de faltas. Esses campos são informativos no MVP; salário CLT permanece fixo e as faltas não geram desconto automático.

No Financeiro, os filtros podem restringir por período, gastos/recebíveis e regime do colaborador. O filtro de regime se aplica às despesas associadas por `employeeId`; despesas sem associação são exibidas com regime “Todos”.


## Testes e qualidade (v19)

- Testes unitários backend: JUnit 5/Mockito para permissões, acesso por vínculo paciente-clínica e política de transição de status.
- Testes de integração: Spring Boot + MockMvc + Testcontainers/PostgreSQL 16 para migrations/seeds, autenticação, convites, multi-clínica, escopo de tenant e permissões. A classe de integração exige Docker/Testcontainers e falha explicitamente se o socket não estiver acessível; confirmar execução sem testes ignorados no relatório Maven.
- Frontend: Vitest para navegação por papel/modo solo/recursos do plano; Playwright para login/navegação por papel, troca de clínica do paciente e convite de funcionário.
- Roadmap manual completo por perfil e módulo: `docs/ROADMAP_TESTES_MANUAIS.md`. Plano e comandos de automação: `docs/PLANO_TESTES_AUTOMATIZADOS.md`.

A suíte automatizada desta versão é uma base de regressão, não demonstra 100% de cobertura funcional. Os casos ainda não automatizados devem ser executados pelo roteiro manual e convertidos em testes automatizados progressivamente.
