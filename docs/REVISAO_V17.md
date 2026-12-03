# ClinicCare v17 — portal do paciente multiclinica e convite de equipe

## 1. Como o paciente alterna entre clínicas

A conta de acesso do paciente é única (e-mail globalmente único em `app_users`), mas cada clínica mantém um cadastro `patients` separado, com prontuário, consentimentos, agenda e financeiro próprios.

No cabeçalho do Portal do Paciente existe o seletor **Clínica ativa**. O paciente escolhe uma das clínicas às quais sua conta já está vinculada. Ao trocar:

1. A API valida o vínculo exato entre usuário, clínica e cadastro de paciente.
2. A API emite um novo token de acesso e refresh token com o contexto daquela clínica e daquele cadastro de paciente.
3. O frontend atualiza a clínica ativa e recarrega a página do portal.
4. Os atendimentos futuros, o histórico, documentos, pagamentos e profissionais passam a consultar somente a clínica selecionada. Uma nova solicitação é gravada no tenant e no cadastro de paciente ativos naquele momento.

O paciente pode voltar à clínica anterior pelo mesmo seletor. Não é necessário criar outra conta nem sair e entrar novamente.

## 2. Como vincular uma clínica adicional

O paciente entra no portal com seu login habitual e clica em **+ Vincular clínica** no cabeçalho. O sistema lista clínicas ativas com o recurso Portal habilitado. Ao selecionar uma delas e confirmar:

- Se já existir um cadastro ativo na clínica com o mesmo e-mail, o sistema tenta vincular esse cadastro à conta atual, desde que ele ainda não pertença a outra conta de portal.
- Caso não exista cadastro, cria um cadastro clínico básico na clínica de destino com nome, nome social, e-mail e telefone. Registra o consentimento local de dados.
- Não copia prontuários, anexos, atendimentos, pagamentos, observações clínicas ou documentos da clínica de origem.
- A nova associação é registrada em `patient_portal_memberships`; quando o paciente solicita um horário, o backend também cria o vínculo local com o profissional em `patient_provider_links`, permitindo que ele visualize o atendimento e o paciente na própria agenda.
- Em seguida, o portal muda para a nova clínica e passa a exibir somente os dados daquele vínculo.

A recepção também pode habilitar o acesso de portal para um paciente já cadastrado. Se o e-mail já possuir uma conta `PATIENT`, a operação reutiliza a conta e cria o novo vínculo sem alterar a senha.

## 3. Isolamento de dados

- O cadastro clínico `patients` continua pertencendo a um único `tenant_id`.
- A tabela `patient_portal_memberships` relaciona a conta global do paciente (`user_id`) a um cadastro específico (`patient_id`) em uma clínica (`tenant_id`).
- Cada chamada autenticada do portal contém o `tenantId` e `patientId` do vínculo ativo.
- O filtro JWT aceita contexto de paciente diferente do tenant primário somente quando a associação exata existir na tabela de vínculos.
- A tabela de vínculos possui Row-Level Security (RLS). O contexto especial de usuário é ativado apenas para as consultas internas que precisam localizar os vínculos da conta.
- A troca de clínica revoga os refresh tokens ativos anteriores e emite um token contextualizado para a nova clínica.

Assim, selecionar outra clínica não agrega nem compartilha registros clínicos entre organizações. O histórico de uma clínica não é exibido na outra.

## 4. Cadastro de funcionário por convite

O cadastro público não permite mais que um funcionário escolha livremente uma clínica ou uma função.

Na tela **Equipe**, Proprietário ou Administrador pode clicar em **Convidar por link**, selecionar a função e gerar um endereço vinculado à clínica atual. O proprietário copia o endereço e envia diretamente à pessoa.

O link segue o formato `/cadastro?convite=TOKEN`, e determina:

- a clínica que está convidando;
- a função solicitada (administrador, coordenação, terapeuta, recepção ou apoio);
- a validade do convite (7 dias);
- uso único.

O token é aleatório e o banco armazena somente seu hash SHA-256. Convites pendentes aparecem na tela de equipe e podem ser revogados. Ao abrir o link, a própria página `/cadastro` exibe a clínica e a função, sem oferecer seletor manual de clínica. Após o cadastro, o funcionário fica pendente até a clínica revisar o perfil, configurar remuneração/jornada e ativar o acesso.

O proprietário continua criando sua própria clínica pelo cadastro separado. O paciente continua tendo cadastro aberto, podendo escolher a primeira clínica e depois vincular outras pelo portal.

## 5. Endpoints principais adicionados

### Portal do paciente

- `GET /api/portal/clinics` — clínicas já vinculadas à conta.
- `GET /api/portal/available-clinics` — diretório de clínicas ativas com Portal habilitado e ainda não vinculadas.
- `POST /api/portal/clinics/link` — cria ou associa o cadastro da clínica selecionada.
- `POST /api/portal/clinics/{tenantId}/switch` — valida o vínculo e emite nova sessão contextualizada.

### Convite de funcionário

- `POST /api/team/invitations` — gera um convite para função determinada pela clínica.
- `GET /api/team/invitations` — lista convites ainda válidos e não utilizados.
- `DELETE /api/team/invitations/{id}` — revoga um convite ainda não utilizado.
- `GET /api/auth/invitations/{token}` — apresenta nome da clínica, função e validade do convite.
- `POST /api/auth/register` — para `accountType=EMPLOYEE`, exige `invitationToken`; ignora qualquer tentativa de escolher manualmente tenant ou função.

## 6. Migrações e preservação dos dados

- `V14__patient_multiclinic_portal.sql` cria os vínculos multiclinica, adiciona contexto ao refresh token e converte automaticamente as contas de paciente já existentes em seu primeiro vínculo. Não cria contas duplicadas nem apaga prontuários.
- `V15__team_invites_and_patient_portal_multiclinic.sql` cria a tabela de convites e suas políticas RLS.
- `V16__demo_paciente_multiclinica.sql` cria um segundo cadastro clínico fictício para João Pedro Almeida na Clínica Horizonte, associa esse cadastro à mesma conta global e gera um atendimento passado e um futuro e dois lançamentos financeiros locais para demonstrar histórico, agenda e pagamentos na segunda clínica. Não copia prontuários, atendimentos ou pagamentos da Clínica Modelo para a Clínica Horizonte.
- As três migrações são aplicadas automaticamente pelo Flyway ao iniciar a API.
- Não é necessário apagar volumes. Não execute `docker compose down -v` para atualizar.

## 7. Limites conhecidos do MVP

- O diretório de clínicas e a vinculação do paciente são abertos para autoatendimento. Nesta versão não existe aprovação da clínica de destino para o vínculo iniciado pelo próprio paciente.
- A associação a um cadastro existente em outra clínica usa correspondência de e-mail; este MVP não implementa verificação de e-mail. Para produção, recomenda-se validar a identidade (por exemplo, confirmação de e-mail ou revisão da recepção) antes de associar prontuários existentes.
- Convites de equipe são links de posse, de uso único e com expiração. Quem possuir o link pode utilizá-lo primeiro. Para produção, pode-se acrescentar vínculo a e-mail específico ou envio transacional.
- A migração mantém `tenant_id` e `patient_id` antigos de `app_users` como referência primária/compatibilidade. A associação efetiva de acesso ao portal passa a ser controlada por `patient_portal_memberships`.

## 8. Roteiro de validação manual

1. Entrar com `joao.paciente@cliniccare.demo` (`ClinicCare@2026`) e confirmar que o seletor mostra Clínica Modelo e Clínica Horizonte.
2. Alternar entre as duas clínicas de demonstração. A clínica selecionada deve mudar o contexto do portal sem copiar histórico.
3. Em outra conta de paciente, vincular uma segunda clínica pelo botão **+ Vincular clínica**.
4. Alternar para a segunda clínica e conferir que atendimentos/documentos/pagamentos consultados são do vínculo selecionado.
5. Solicitar um novo agendamento e confirmar que a solicitação fica associada à clínica selecionada.
6. Alternar de volta à primeira clínica e conferir que o histórico anterior continua intacto.
7. Na tela Equipe, gerar um convite para terapeuta, copiar o link e abri-lo em janela anônima.
8. Conferir que o cadastro mostra a clínica e a função do convite, sem seletor de clínica.
9. Finalizar o cadastro e confirmar que a conta fica pendente até a clínica configurar remuneração/jornada e ativar.
10. Tentar reutilizar o convite, revogá-lo ou utilizá-lo após o vencimento; todos devem ser recusados.

## 9. Validação desta entrega

- 13 arquivos TypeScript/TSX analisados pelo transpiler do TypeScript 5.8.3: sem erros sintáticos (transpilação sintática; não substitui `tsc -b` com dependências).
- 72 fontes Java analisadas pelo parser do `javac`: sem erros sintáticos.
- O ambiente não possui Maven ou Docker. Portanto, o build completo da API, o build do frontend com dependências, a aplicação das migrations em PostgreSQL e os testes integrados ainda precisam ser executados no ambiente local.
