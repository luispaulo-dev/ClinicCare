# Roadmap de testes manuais ponta a ponta — ClinicCare

**Versão de referência:** v21.6  
**Objetivo:** permitir que uma pessoa teste o sistema como cada tipo de usuário, do cadastro ao encerramento do fluxo, encontrando falhas funcionais, de permissão, dados, interface e integração.

> Este roteiro descreve o comportamento implementado na versão de referência. Quando houver uma limitação conhecida, ela aparece no próprio caso ou na seção final. Não considere a funcionalidade aprovada apenas porque a tela existe: execute cada passo, compare com o resultado esperado e registre a evidência.

## 0. Regras de execução e segurança dos testes

1. Teste somente em ambiente local/de demonstração com dados fictícios. Não use informações reais de pacientes.
2. Não apague os volumes Docker se precisar preservar sua massa atual. Para um ciclo totalmente limpo, faça backup antes e use uma cópia descartável do banco.
3. Registre a versão testada, perfil, clínica ativa, data/hora e navegador em cada execução.
4. Depois de cada operação que grava dados, saia da tela, volte e confirme persistência. Atualize a página e confirme que o estado não depende só do frontend.
5. Faça testes positivos e negativos. Menu oculto não basta: tente acessar também a URL e o endpoint diretamente com o usuário de menor privilégio.
6. Para cada falha, salve screenshot, horário, URL, passos, logs da API e request/response sem senha, token ou dado pessoal.
7. Use a janela anônima ou outro navegador para testar convites e contas diferentes sem sobrescrever a sessão do usuário atual.

### 0.1 Preparar a aplicação

Na raiz do projeto:

```bash
sudo bash scripts/start-demo.sh
sudo docker compose ps
sudo docker compose logs --tail=200 api frontend db
```

Confira:

- [ ] `http://localhost:8080/actuator/health` responde com status `UP`.
- [ ] `http://localhost:5174` carrega a tela pública.
- [ ] Os containers `api`, `frontend` e `db` estão em execução/saudáveis conforme o Compose.
- [ ] Não há erro de migration Flyway nos logs.
- [ ] Login, cadastro e portal estão respondendo.
- [ ] Tema claro e escuro são legíveis.

### 0.2 Contas de demonstração

A senha geral das contas de demonstração é `ClinicCare@2026`, salvo quando indicado. Consulte `CREDENCIAIS_DE_TESTE.txt` para a lista integral atualizada.

| Perfil | Login de referência | O que testar |
|---|---|---|
| Proprietário Clínica Modelo | `proprietaria@cliniccare.demo` | Clínica com equipe |
| Administrador | `clinic_admin1.clinica1@cliniccare.demo` | Administração operacional |
| Coordenador | `coordinator1.clinica1@cliniccare.demo` | Coordenação clínica |
| Terapeuta | `terapeuta@cliniccare.demo` | Agenda e prontuário próprios/vinculados |
| Recepção | `recepcao@cliniccare.demo` | Pacientes e agenda |
| Apoio | `staff1.clinica1@cliniccare.demo` | Agenda simplificada sem dados do paciente |
| Paciente multi-clínica | `joao.paciente@cliniccare.demo` | Portal e troca de clínica |
| Paciente de teste | `paciente@teste.demo` | Senha `Senha12345` |
| Autônoma Ana | `autonomo.ana@cliniccare.demo` | Espaço individual sem equipe |
| Autônomo Marcos | `autonomo.marcos@cliniccare.demo` | Segundo espaço individual |
| Proprietário Clínica Horizonte | `andre.proprietario@cliniccare.demo` | Isolamento entre empresas |

O pacote cria um SuperAdmin local no primeiro início da API usando `SUPER_ADMIN_EMAIL`, `SUPER_ADMIN_PASSWORD` e `SUPER_ADMIN_NAME` do `.env` (gerado por `scripts/start-demo.sh` a partir de `.env.example`). Use as credenciais listadas em `CREDENCIAIS_DE_TESTE.txt`. O bootstrap não sobrescreve contas já existentes.

### 0.3 Massa e preparação por cenário

- Use pacientes fictícios semeados ou cadastre pacientes com nomes facilmente identificáveis como `TESTE QA - AAAAMMDD - Nome`.
- Antes de testar conflito de agenda, escolha um terapeuta, paciente, unidade/sala e faixa de horário livres.
- Para testes de status com horário, crie um agendamento futuro e um passado. Não altere relógio do host sem necessidade.
- Para assinatura, crie um prontuário de teste dedicado. Assinatura deve ser tratada como final e pode impedir edição/exclusão.
- Para financeiro/folha, anote os valores e datas antes de alterar. Faça contas manualmente para comparar.
- Para anonimização, use exclusivamente paciente de teste que possa ser descartado.

### 0.4 Padrão de registro do resultado

Para cada ID deste documento, anote `PASSOU`, `FALHOU`, `BLOQUEADO` ou `NÃO EXECUTADO`. Acrescente versão, usuário, clínica, pré-condição, resultado esperado/real, print, horário e passos para reproduzir.

---

## 1. Cadastro público, autenticação e sessão — visitante e todos os perfis

### AUTH — cadastro e convite

| ID | Passos | Resultado esperado |
|---|---|---|
| AUTH-001 | Abrir `/cadastro`; escolher cadastro de proprietário com equipe; preencher nome, e-mail, senha e dados da clínica; enviar. | Cria tenant TEAM, conta CLINIC_OWNER, trial/plano inicial e sessão. Vai para o painel correto. |
| AUTH-002 | Criar outro proprietário com e-mail diferente e slug diferente. | Nova clínica independente; dados não se misturam com a primeira. |
| AUTH-003 | Tentar cadastrar novamente e-mail já existente. | Cadastro é recusado com mensagem compreensível; nenhuma conta duplicada. |
| AUTH-004 | Cadastrar proprietário com senha abaixo do mínimo, campos obrigatórios vazios e e-mail inválido. | Validação visível; nenhum tenant/usuário parcial fica gravado. |
| AUTH-005 | Escolher “Autônomo sem equipe”, informar nome do espaço, especialidade, dias e horários. | Cria tenant SOLO, proprietário como único profissional e sem equipe fictícia. |
| AUTH-006 | Omitir especialidade, horário ou dias obrigatórios no cadastro SOLO. | Mensagem de validação; cadastro não é concluído parcialmente. |
| AUTH-007 | Escolher cadastro de paciente, selecionar clínica e marcar explicitamente o aceite da Política de Privacidade. | Cria a conta PATIENT e o cadastro local somente com `termsAccepted=true`; sem aceite, o backend recusa o cadastro. |
| AUTH-008 | Tentar novo cadastro público com e-mail já usado por outra conta. | Cadastro é recusado; a associação a outra clínica deve ser solicitada à equipe da clínica de destino, que confirma a identidade e cria o vínculo no cadastro local. |
| AUTH-009 | Fazer login com cada usuário de demonstração. | Cada perfil entra no painel/portal correspondente. |
| AUTH-010 | Errar a senha; tentar e-mail inexistente; enviar campos vazios. | Mensagem genérica segura, sem revelar se o e-mail existe; permanece deslogado. |
| AUTH-011 | Atualizar a página depois do login. | Sessão ativa permanece válida enquanto a API não reiniciar e tokens forem válidos. |
| AUTH-012 | Sair pelo menu; pressionar voltar do navegador; tentar abrir rota protegida. | Sessão encerrada; rota exige login novamente. |
| AUTH-013 | Alterar senha no perfil/conta; sair e entrar com senha nova; tentar senha antiga. | Nova senha funciona; antiga falha; refresh tokens anteriores são revogados. |
| AUTH-014 | Reiniciar/recriar API mantendo o navegador aberto e atualizar a aplicação. | Sessão antiga é descartada; usuário volta ao login sem 403 persistente; dados de negócio permanecem no banco. |
| AUTH-015 | Abrir a tela de login/cadastro e alternar tema claro/escuro; recarregar. | Tela pública usa o mesmo tema visual do sistema e a preferência persiste no navegador. |
| AUTH-016 | Redimensionar login/cadastro para celular, tablet e desktop. | Campos, botões, erros e links permanecem legíveis e utilizáveis; sem sobreposição/scroll horizontal inesperado. |
| AUTH-017 | Navegar por login/cadastro com Tab, Shift+Tab, Enter e leitor de tela básico. | Foco visível, ordem lógica, rótulos associados e botões acionáveis por teclado. |
| AUTH-018 | Tentar enviar cadastro público de paciente sem marcar o aceite (inclusive enviando `termsAccepted=false` diretamente à API). | Backend responde 400; nenhum paciente, usuário ou consentimento é criado. |

### AUTH — convite de funcionário

| ID | Passos | Resultado esperado |
|---|---|---|
| INV-001 | Como proprietário TEAM, abrir Equipe → Convidar funcionário. Selecionar cada papel disponível e gerar link. | Link único aponta para a clínica e a função selecionadas. |
| INV-002 | Copiar link e abrir em janela anônima. | Prévia mostra clínica/função sem permitir alterar tenant/cargo. |
| INV-003 | Abrir link no mesmo navegador logado como proprietário. | Página explica que há outra sessão e oferece sair/continuar com o convite; token não se perde. |
| INV-004 | Clicar “Sair e continuar com o convite”; preencher cadastro. | Abre formulário de funcionário com vínculo já predefinido; usuário não escolhe outra clínica/cargo. |
| INV-005 | Tentar adulterar tenant, role ou token na URL/body. | Backend ignora/rejeita dados adulterados; convite determina escopo real. |
| INV-006 | Concluir cadastro de funcionário. | Perfil fica pendente de aprovação/configuração e não entra antes da ativação. |
| INV-007 | Proprietário aprova/ativa depois de configurar dados exigidos. | Funcionário entra com o papel convidado, sem privilégios adicionais. |
| INV-008 | Tentar usar link após concluir cadastro. | Token de uso único é recusado. |
| INV-009 | Revogar convite ainda não utilizado e abrir URL antiga. | Convite é inválido. |
| INV-010 | Esperar expiração de convite ou simular data no banco de teste; abrir URL. | Convite expirado não cria usuário. |
| INV-011 | Abrir link de Clínica A enquanto logado em Clínica B. | Prévia continua apontando para Clínica A; sessão de B não altera o destino. |
| INV-012 | Tentar convite em tenant SOLO. | API bloqueia convites e tela não oferece opção de equipe. |

---

## 2. Proprietário de clínica com equipe — CLINIC_OWNER / TEAM

### OWNER — visão geral, clínica, navegação e preferências

| ID | Passos | Resultado esperado |
|---|---|---|
| OWN-001 | Entrar como proprietária da Clínica Modelo. Conferir todos os cards e atalhos. | Indicadores carregam sem erro e refletem dados daquela clínica. |
| OWN-002 | Clicar em cada indicador da visão geral: pacientes, equipe, atendimentos, saldo/financeiro e itens acionáveis. | Cada card abre listagem/detalhe relacionado; não abre rota errada. |
| OWN-003 | Clicar na marca/logo. | Retorna à Visão geral. |
| OWN-004 | Abrir menu da clínica/workspace. | Identifica clínica ativa e diferencia tenant de unidade/filial. |
| OWN-005 | Abrir Meu perfil, alterar nome/telefone/foto quando disponível, salvar e recarregar. | Dados do perfil persistem; foto pode ser exibida/removida; arquivo indevido é recusado. |
| OWN-006 | Alternar tema claro/escuro em página interna; navegar para login/cadastro após logout. | Tema consistente entre área pública e autenticada. |
| OWN-007 | Abrir Configurações e percorrer todos os cards/abas. | Cada opção exibida abre a tela correta ou explica claramente o que configura. |
| OWN-008 | Alterar nome, e-mail, telefone e documento da clínica; salvar; sair/entrar. | Dados persistem e não alteram tenant/slug indevidamente. |
| OWN-009 | Tentar enviar dados inválidos/obrigatórios vazios na clínica e perfil. | Validação clara sem gravar dado parcial. |
| OWN-010 | Conferir contagem de equipe ativa. | Dono da clínica não é contado como colaborador da equipe operacional nem aparece como funcionário a excluir. |

### OWNER — equipe, remuneração e convites

| ID | Passos | Resultado esperado |
|---|---|---|
| OWN-011 | Abrir Equipe; buscar por nome/e-mail; filtrar ativos/inativos. | Busca e filtros alteram lista corretamente. |
| OWN-012 | Criar funcionário de cada categoria disponível: terapeuta, coordenador, recepcionista, apoio e administrador. | Perfil é criado no tenant atual com cargo correto. |
| OWN-013 | Editar nome, contato, cargo/especialidade e jornada. | Alterações persistem e menu/permissões refletem o cargo. |
| OWN-014 | Cadastrar terapeuta CLT com salário fixo, dias, entrada/saída, faltas e mês de referência. | Dados são validados e persistidos; salário permanece fixo. |
| OWN-015 | Cadastrar terapeuta PJ com valor-hora e regra de falta. | Valor e política ficam sob controle da clínica; colaborador não consegue alterá-los. |
| OWN-016 | Cadastrar PJ administrativo/não clínico com remuneração mensal bruta. | Campo mensal é aceito; não exige atendimentos para compor valor fixo. |
| OWN-017 | Tentar ativar colaborador sem remuneração obrigatória. | Ativação é bloqueada com instrução do que falta configurar. |
| OWN-018 | Tentar ativar terapeuta sem jornada/dias. | Ativação é bloqueada até configurar disponibilidade. |
| OWN-019 | Desativar colaborador; tentar login/refresh; reativar após corrigir dados. | Sessão do desativado é revogada; colaborador inativo não recebe agenda nova; reativação exige dados válidos. |
| OWN-020 | Tentar excluir o próprio proprietário na tela de equipe. | Proprietário não aparece como colaborador excluível; operação é impossível também pela API. |
| OWN-021 | Alterar política de folha PJ entre as opções disponíveis. | Política salva e resultado da prévia muda conforme regra/documentação vigente. |
| OWN-022 | Gerar e revogar convites para cada cargo. | Link vincula clínica/função, expira e só pode ser usado uma vez. |
| OWN-023 | Aprovar funcionário pendente e tentar login antes/depois da aprovação. | Antes: negado; após configuração/ativação: permitido com role correto. |
| OWN-024 | Ver equipe ativa, inativa e pendente; comparar total do dashboard. | Totais têm regra consistente e o dono não entra na contagem operacional. |

### OWNER — pacientes, vínculos e privacidade

| ID | Passos | Resultado esperado |
|---|---|---|
| OWN-025 | Criar paciente com campos mínimos. | Paciente aparece na lista e ficha. |
| OWN-026 | Criar paciente com nome social, contatos, nascimento, documento, endereço, gênero, responsável e contato de emergência quando disponíveis. | Campos persistem e aparecem na ficha conforme preenchidos. |
| OWN-027 | Editar paciente; pesquisar por nome/e-mail; filtrar ativos/inativos/todos. | Lista e ficha refletem a alteração. |
| OWN-028 | Vincular paciente a um ou mais terapeutas. | Vínculos corretos são gravados; terapeutas acessam apenas pacientes vinculados. |
| OWN-029 | Remover vínculo com terapeuta e entrar como esse terapeuta. | Paciente deixa de ser acessível ao profissional quando não houver outro vínculo permitido. |
| OWN-030 | Registrar consentimento LGPD, revogar e registrar novamente. | Estado, data e auditoria de consentimento ficam corretos. |
| OWN-031 | Exportar dados do paciente. | Arquivo/resposta inclui os dados associados ao paciente na clínica selecionada. |
| OWN-032 | Liberar portal para paciente com conta nova. | Acesso é criado com senha temporária válida e e-mail correto. |
| OWN-033 | Liberar portal para e-mail que já possui conta PATIENT em outra clínica. | Reutiliza login existente, cria vínculo local e preserva senha. |
| OWN-034 | Tentar usar e-mail associado a role incompatível/inativa. | Operação é recusada sem criar vínculo indevido. |
| OWN-035 | Anonimizar paciente de teste. | Dados pessoais daquela clínica são anonimizados, associação local é tratada e auditoria é criada; não afeta outros vínculos de clínica. |
| OWN-036 | Tentar abrir ID de paciente de outra clínica alterando URL/API. | Não revela dados; retorna 404/403 conforme contrato. |

### OWNER — agenda e jornada

| ID | Passos | Resultado esperado |
|---|---|---|
| OWN-037 | Abrir Agenda, alternar dia/semana/período, filtros de profissional e data. | Lista/quadro mostra apenas dados da clínica e ordena por horário. |
| OWN-038 | Criar atendimento com paciente, terapeuta, unidade, sala, especialidade, título, descrição, data, duração e valor. | Registro aparece na agenda e cria vínculo paciente-profissional quando aplicável. |
| OWN-039 | Criar agendamento com data/hora no passado ou fim antes do início. | Operação inválida é recusada. |
| OWN-040 | Criar dois atendimentos sobrepostos para mesmo terapeuta. | Segundo é bloqueado. |
| OWN-041 | Repetir conflito com mesmo paciente e com mesma sala. | Conflito é bloqueado em cada cenário; outro recurso livre permite agendar. |
| OWN-042 | Criar recorrência semanal com 2, 12 e 13 ocorrências. | 2 e 12 seguem regra; acima do limite é recusado. |
| OWN-043 | Editar atendimento ainda agendado e conferir lista/histórico do paciente. | Alterações persistem nos locais relacionados. |
| OWN-044 | Cancelar atendimento pela recepção/proprietário. | Estado `CANCELED` fica explícito e não entra como realizado. |
| OWN-045 | Tentar concluir/iniciar/registrar falta antes de `startsAt`. | API rejeita; estado continua agendado/confirmado. |
| OWN-046 | Após o horário, iniciar e concluir atendimento. | Transições permitidas e estado final `COMPLETED`. |
| OWN-047 | Registrar falta com aviso e sem aviso após horário. | Diferencia `NO_SHOW_NOTICE` e `NO_SHOW`; histórico e folha refletem regra. |
| OWN-048 | Marcar cancelamento pelo profissional. | Estado `CANCELED_BY_PROFESSIONAL` é diferente de cancelamento administrativo. |
| OWN-049 | Tentar reabrir atendimento cancelado ou concluído. | Backend bloqueia alteração para estado anterior. |
| OWN-050 | Abrir um atendimento e acionar evolução do prontuário. | Paciente e `appointmentId` corretos são pré-selecionados. |

### OWNER — prontuário, anexos e assinatura

| ID | Passos | Resultado esperado |
|---|---|---|
| OWN-051 | Criar evolução, avaliação, anamnese, alta, relatório e prescrição, quando opções forem exibidas. | Cada tipo salva paciente, profissional, data e conteúdo corretos. |
| OWN-052 | Abrir novo registro a partir de atendimento. | Especialidade/profissional sugeridos são os do atendimento. |
| OWN-053 | Abrir registro sem atendimento associado. | Formulário exige/permite escolher contexto válido sem atribuir especialista errado. |
| OWN-054 | Editar registro não assinado e recarregar. | Alteração persiste. |
| OWN-055 | Anexar PDF/PNG/JPG/TXT/DOCX permitido e visualizar. | Arquivo aparece e é aberto em visualização compatível, sem download involuntário quando a ação for visualizar. |
| OWN-056 | Tentar arquivo acima do limite, MIME divergente, extensão proibida ou arquivo vazio. | API rejeita e não mantém arquivo órfão. |
| OWN-057 | Excluir anexo de registro não assinado. | Anexo e arquivo deixam de ser listados/acessíveis. |
| OWN-058 | Assinar registro. | Sistema informa que assinatura declara garantia de conclusão do atendimento e registra integridade/hash. |
| OWN-059 | Tentar editar ou excluir registro/anexo após assinatura. | Ação é bloqueada conforme regra de imutabilidade. |
| OWN-060 | Abrir o mesmo registro como terapeuta autorizado. | Só acessa pacientes vinculados e dados do seu contexto. |
| OWN-061 | Abrir um registro assinado no portal do paciente. | Paciente vê somente registros assinados próprios daquela clínica. |
| OWN-062 | Tentar abrir registro/anexo por UUID de outro tenant/paciente. | Requisição negada/404; nenhum conteúdo ou metadado sensível vazado. |

### OWNER — financeiro e folha

| ID | Passos | Resultado esperado |
|---|---|---|
| OWN-063 | Criar receita pendente vinculada a paciente e data de vencimento. | Lançamento aparece em receitas e totais. |
| OWN-064 | Criar despesa vinculada a fornecedor/colaborador/categoria conforme campos disponíveis. | Despesa aparece com tipo e associações corretos. |
| OWN-065 | Editar lançamento pendente; cancelar/excluir pendente. | Alteração/exclusão permitida e refletida em indicadores. |
| OWN-066 | Baixar/settle receita e despesa, com data de pagamento. | Status `PAID`, data e resumo de caixa atualizados. |
| OWN-067 | Tentar editar ou excluir lançamento pago. | API bloqueia; ajuste/estorno deve seguir procedimento suportado. |
| OWN-068 | Filtrar lançamentos por período, entrada/saída, CLT/PJ, situação, categoria e pesquisa quando visíveis. | Lista e total correspondem exatamente aos filtros. |
| OWN-069 | Selecionar intervalo que atravesse dois meses. | Consulta usa as duas datas, sem interpretação ambígua `MM-AAAA`/`AAAA-MM`. |
| OWN-070 | Abrir cards de receitas pagas, despesas pagas, saldo, a receber e a pagar. | Card abre detalhe com os mesmos valores que compõem o indicador. |
| OWN-071 | Exportar CSV financeiro. | CSV abre corretamente, inclui período/filtros e não contém outra clínica. |
| OWN-072 | Conferir salário CLT no mês com 0, 1 e várias faltas. | Valor-base continua salário mensal fixo; faltas ficam como histórico/auditoria e não recalculam salário automaticamente. |
| OWN-073 | Conferir PJ terapeuta com sessões concluídas, agendadas, faltas e cancelamentos. | Horas/valor respeitam regra atualmente configurada e a especificação da tela/API. |
| OWN-074 | Conferir PJ administrativo sem atendimentos e valor mensal bruto configurado. | Remuneração é mensal e não depende de quantidade de atendimentos. |
| OWN-075 | Alterar valor por hora/salário no cadastro do colaborador como proprietário. | Próximos cálculos usam a nova configuração; histórico não deve ser silenciosamente reescrito. |
| OWN-076 | Tentar abrir/alterar financeiro com UUID de outro tenant. | Acesso cruzado bloqueado. |

### OWNER — relatórios, cadastros, plano, auditoria e notificações

| ID | Passos | Resultado esperado |
|---|---|---|
| OWN-077 | Abrir Relatórios e selecionar intervalo de datas com calendário. | Data inicial/final são interpretadas corretamente e valores mudam ao alterar período. |
| OWN-078 | Consultar visão geral, agenda, financeiro e folha. | Totais batem com as listagens-fonte e regras do período. |
| OWN-079 | Exportar CSV de agenda e financeiro; abrir em planilha. | Colunas, acentos, datas, valores e filtros estão corretos. |
| OWN-080 | Abrir Cadastros e setores; criar/editar/desativar unidade. | Unidade persiste e fica disponível nos campos que realmente a utilizam. |
| OWN-081 | Criar/editar/desativar centro de custo. | Cadastro persiste; testar classificação financeira se o formulário oferece esse vínculo. |
| OWN-082 | Criar/editar/desativar especialidade, setor e sala. | Itens aparecem na listagem de catálogo; validar integração efetivamente disponível na UI. |
| OWN-083 | Criar template clínico, questionário e escala com configuração JSON. | Cadastro é persistido e validado; não presumir geração automática de formulário clínico. |
| OWN-084 | Criar disponibilidade, bloqueio de agenda e mensagem-modelo. | Cadastro fica salvo; conferir limites de integração descritos em `MODULOS.md`. |
| OWN-085 | Abrir Notificações, marcar uma, marcar todas como lidas. | Estado lido/unread é salvo para o usuário atual. |
| OWN-086 | Abrir Auditoria e filtrar/consultar eventos. | Eventos de operações críticas têm ator, ação, entidade e data sem expor segredo. |
| OWN-087 | Abrir Plano e assinatura; conferir plano/limites/recursos. | Dados e recursos do plano são coerentes. |
| OWN-088 | Fazer upgrade/downgrade entre planos de demonstração. | Feature gating e limites mudam conforme plano. |
| OWN-089 | Simular pagamento e conferir vencimento/estado. | Apenas simulação é registrada; não deve alegar pagamento real externo. |
| OWN-090 | Cancelar assinatura de teste. | Estado/expiração seguem regra de aplicação. |
| OWN-091 | Atingir limites de usuários/unidades do plano em ambiente descartável. | Cadastro acima do limite é bloqueado com mensagem. |
| OWN-092 | Conferir notificações de vencimento em dados de teste com datas 10, 5, 3 e 0 dias. | Notificações internas são geradas de acordo com scheduler e fuso esperado. |

---

## 3. Proprietário autônomo — CLINIC_OWNER / SOLO

> É o proprietário que também atende. Deve ter os módulos de uma clínica compatíveis com o plano, mas não deve precisar cadastrar equipe ou criar usuário de terapeuta fictício.

| ID | Passos | Resultado esperado |
|---|---|---|
| SOLO-001 | Entrar com `autonomo.ana@cliniccare.demo`. | Abre o espaço individual correto. |
| SOLO-002 | Conferir menu e indicadores. | Não há menu Equipe nem contagem de funcionários fictícios; módulos clínicos/administrativos permitidos continuam presentes. |
| SOLO-003 | Abrir `/app/equipe` diretamente e chamar endpoints de equipe/convite. | Acesso/ações bloqueados no backend; lista vazia conforme contrato. |
| SOLO-004 | Abrir Meu perfil → Configuração do espaço autônomo; alterar especialidade. | Especialidade do próprio proprietário é atualizada. |
| SOLO-005 | Alterar dias, horário inicial/final e salvar. | Disponibilidade persiste e é refletida nos calendários integrados. |
| SOLO-006 | Abrir recursos da agenda. | O próprio proprietário aparece como único profissional do espaço SOLO. |
| SOLO-007 | Criar paciente e vínculo de atendimento. | Paciente é criado no tenant solo e pode ser associado ao proprietário-profissional. |
| SOLO-008 | Criar agendamento com o próprio proprietário. | Atendimento aparece na agenda e no histórico. |
| SOLO-009 | Tentar selecionar profissional de outro tenant. | API rejeita; não há acesso cruzado. |
| SOLO-010 | Entrar no calendário público como paciente e selecionar o autônomo. | Disponibilidade exibe somente dias/horários livres; identidade de outros pacientes nunca é mostrada. |
| SOLO-011 | Criar solicitação de atendimento pelo portal. | Solicitação é associada ao proprietário como profissional e ao paciente local correto. |
| SOLO-012 | Registrar evolução e assinar. | Proprietário é o profissional responsável; registro aparece no prontuário local. |
| SOLO-013 | Criar receitas/despesas e consultar relatórios, respeitando plano. | Financeiro/relatórios filtram pelo espaço solo. |
| SOLO-014 | Abrir a agenda do segundo autônomo (`autonomo.marcos...`). | Somente dados do Consultório Vida Ativa; sem pacientes/agenda de Ana. |
| SOLO-015 | Comparar IDs de pacientes, registros, receitas e agendamentos dos dois autônomos. | Nenhum registro de Ana é acessível a Marcos e vice-versa. |
| SOLO-016 | Alterar tema, foto e dados de perfil; recarregar. | Preferências/dados persistem sem criar equipe. |

---

## 4. Administrador de clínica — CLINIC_ADMIN

| ID | Passos | Resultado esperado |
|---|---|---|
| ADM-001 | Entrar como `clinic_admin1.clinica1@cliniccare.demo`. | Menu inclui visão geral, pacientes, equipe, agenda, prontuários, financeiro, relatórios, cadastros, plano e configurações conforme features. |
| ADM-002 | Consultar/editar pacientes e seus vínculos. | Operações permitidas; escopo limitado ao tenant. |
| ADM-003 | Criar/editar colaborador, configurar salário/valor-hora e status. | Operações permitidas pelo TEAM_WRITE; owner permanece protegido. |
| ADM-004 | Gerar/revogar convite. | Permitido pelo papel atual; convite continua limitado ao tenant e cargo selecionável. |
| ADM-005 | Consultar e editar prontuário de paciente permitido. | Acesso clínico administrativo permitido conforme regra. |
| ADM-006 | Criar/editar/baixar lançamento financeiro e consultar folha. | Escrita financeira permitida. |
| ADM-007 | Editar clínica/configurações de conta/plano quando menu oferecer. | Ações autorizadas conforme controller/feature. |
| ADM-008 | Abrir Agenda; tentar criar, editar, cancelar agendamento pela UI e API. | **Comportamento atual esperado:** agenda é leitura para CLINIC_ADMIN; criação e alteração de status são negadas (APPOINTMENTS_WRITE/canSchedule não concedido). Se produto desejar outra regra, abrir requisito e alterar matriz deliberadamente. |
| ADM-009 | Tentar usar acesso SUPER_ADMIN ou suspender outro tenant. | Negado; CLINIC_ADMIN não é administrador da plataforma. |
| ADM-010 | Alterar URL/UUID para dado de outra clínica. | Sem vazamento; resposta 403/404. |

---

## 5. Coordenador — COORDINATOR

| ID | Passos | Resultado esperado |
|---|---|---|
| COOR-001 | Entrar como coordenador. | Menu contém Visão geral, Pacientes, Equipe (consulta), Agenda, Prontuários, Financeiro (consulta), Relatórios e Cadastros. |
| COOR-002 | Consultar dashboard e abrir cards permitidos. | Dados coerentes e detalhamentos acessíveis. |
| COOR-003 | Criar/editar paciente, seus contatos e vínculo de profissional. | Permitido e limitado ao tenant. |
| COOR-004 | Abrir Equipe e pesquisar colaboradores. | Consulta permitida; tentativa de criar/editar/desativar/alterar remuneração é negada. |
| COOR-005 | Abrir agenda geral e filtrar datas/profissionais. | Consulta permitida e ordenada. |
| COOR-006 | Tentar criar/editar/cancelar agendamento e alterar status. | Negado pela API e pela interface. |
| COOR-007 | Abrir prontuário de paciente permitido; criar/editar/assinar registro se a ação estiver autorizada. | Acesso clínico de coordenação respeita escopo de tenant e regras de assinatura. |
| COOR-008 | Abrir Financeiro, consultar períodos e exportações permitidas. | Leitura permitida. |
| COOR-009 | Tentar criar/editar/baixar/excluir lançamento financeiro. | Negado (sem FINANCE_WRITE). |
| COOR-010 | Abrir Relatórios e Cadastros; criar/editar catálogos. | Leitura de relatórios e escrita de catálogo permitidas conforme role. |
| COOR-011 | Tentar alterar plano, configurações restritas ou consentimento LGPD administrativo. | Ações sem permissão são negadas. |
| COOR-012 | Abrir paciente de outro tenant por ID direto. | Sem acesso. |

---

## 6. Terapeuta — THERAPIST (executar em CLT e PJ)

| ID | Passos | Resultado esperado |
|---|---|---|
| THER-001 | Entrar como `terapeuta@cliniccare.demo`. | Dashboard/menus coerentes; sem Equipe, Financeiro, Relatórios e Configurações. |
| THER-002 | Abrir Agenda e alternar dia/período/mês. | Só atendimentos atribuídos ao próprio terapeuta. |
| THER-003 | Abrir um atendimento próprio. | Mostra paciente autorizado, horário, estado e atalho ao prontuário. |
| THER-004 | Tentar abrir atendimento do terapeuta B por ID/endpoint. | 403/404, sem dados do paciente. |
| THER-005 | Tentar abrir paciente não vinculado. | 403/404. |
| THER-006 | Abrir ficha de paciente vinculado e consultar histórico permitido. | Só dados dentro do tenant/vínculo. |
| THER-007 | Criar/editar evolução, avaliação, anamnese ou outro registro clínico permitido. | Conteúdo salva com o terapeuta autenticado como autor/especialista. |
| THER-008 | Anexar, visualizar e excluir anexo antes de assinar. | Ações funcionam dentro do paciente/registro autorizado. |
| THER-009 | Assinar prontuário. | Confirmação explica a responsabilidade de garantir que atendimento foi concluído; integridade/hash fica registrada. |
| THER-010 | Tentar editar registro assinado ou acessar arquivo de outro paciente. | Bloqueado. |
| THER-011 | Antes de `startsAt`, tentar marcar IN_PROGRESS, COMPLETED, NO_SHOW ou NO_SHOW_NOTICE via UI/API. | Rejeitado pelo backend; estado não muda. |
| THER-012 | Após o início, marcar IN_PROGRESS e depois COMPLETED no próprio atendimento. | Permitido e registrado. |
| THER-013 | Tentar terapeuta marcar NO_SHOW, NO_SHOW_NOTICE ou CANCELED administrativo. | Negado; só pode iniciar/concluir ou usar CANCELED_BY_PROFESSIONAL conforme regra. |
| THER-014 | Cancelar pelo profissional. | Status `CANCELED_BY_PROFESSIONAL`; registro não é pago como atendimento concluído. |
| THER-015 | Tentar criar/editar/excluir atendimento administrativo. | Negado; agenda do terapeuta é consulta/atualização de status próprio. |
| THER-016 | Abrir notificações e marcar lida/todas lidas. | Notificações do usuário são atualizadas. |
| THER-017 | CLT: abrir Minha produção. | Menu/rota de produção PJ não deve aparecer; salário é fixo e não calculado por sessão. |
| THER-018 | PJ: abrir Minha produção e escolher um intervalo que atravesse meses. | Mostra sessões, horas concluídas, faltas e estimativa de acordo com regra efetiva da API; valor-hora não é editável pelo terapeuta. |
| THER-019 | PJ: comparar produção com agendamentos concluídos/cancelados/faltas. | Somente estados remuneráveis segundo a regra atual entram no cálculo. Faltas e cancelamentos são separados. |
| THER-020 | PJ: tentar alterar a própria remuneração ou regra de folha por API. | Negado. |
| THER-021 | Abrir perfil e alterar dados pessoais/foto permitidos. | Só dados próprios; não altera cargo, tenant ou remuneração. |
| THER-022 | Consultar agenda de mês anterior, atual e futuro. | Datas e fuso `America/Sao_Paulo` coerentes; nenhum atendimento de outro terapeuta. |

---

## 7. Recepcionista — RECEPTIONIST

| ID | Passos | Resultado esperado |
|---|---|---|
| REC-001 | Entrar como `recepcao@cliniccare.demo`. | Página inicial é a visão de recepção/agenda esperada; não deve redirecionar permanentemente para aba errada. |
| REC-002 | Consultar agenda do dia e alternar datas/períodos. | Visão geral da clínica, ordenada por horário, com nome do paciente/profissional conforme permitido. |
| REC-003 | Criar paciente com campos mínimos e completos. | Cadastro salva; paciente aparece na pesquisa. |
| REC-004 | Editar contato/dados administrativos do paciente. | Alteração persiste. |
| REC-005 | Abrir ficha clínica/prontuário. | Acesso clínico não é concedido à recepção; interface não expõe conteúdo clínico. |
| REC-006 | Criar agendamento para profissional/paciente/unidade/sala disponíveis. | Horário é criado; conflito é bloqueado. |
| REC-007 | Editar data/horário e cancelar agendamento. | Operação permitida e refletida na agenda. |
| REC-008 | Confirmar presença quando aplicável; tentar iniciar/concluir antes da hora. | Status de presença simples conforme fluxo; estados time-gated não podem ser registrados antes do início. |
| REC-009 | Após horário, marcar falta com aviso, sem aviso ou cancelamento pela recepção. | Estados distintos aparecem no histórico/folha. |
| REC-010 | Tentar criar evolução ou abrir conteúdo clínico por URL/API. | 403/ocultação; recepção não lê prontuário. |
| REC-011 | Tentar abrir Equipe, Financeiro, Relatórios, Cadastros restritos ou Plano. | Sem acesso. |
| REC-012 | Tentar alterar remuneração, convidar funcionário ou desativar usuário. | Negado. |
| REC-013 | Abrir atendimento e atalho de detalhes administrativos. | Dados administrativos corretos; sem conteúdo clínico restrito. |
| REC-014 | Conferir dashboard da recepção e clicar nos indicadores. | Links levam a Agenda/Pacientes coerentes e não a páginas que a role não pode abrir. |

---

## 8. Apoio — STAFF

| ID | Passos | Resultado esperado |
|---|---|---|
| STAFF-001 | Entrar como `staff1.clinica1@cliniccare.demo`. | Vai diretamente à agenda simplificada. |
| STAFF-002 | Consultar horários do período atual. | Somente horários vinculados ao usuário/escopo definido são mostrados. |
| STAFF-003 | Consultar outro intervalo de datas. | Datas são filtradas corretamente e continuam sem nome/documentos de pacientes. |
| STAFF-004 | Abrir detalhes permitidos de um horário. | Não revela paciente, prontuário, telefone, e-mail ou informação clínica. |
| STAFF-005 | Abrir `/app/pacientes`, `/app/equipe`, `/app/prontuarios`, `/app/financeiro`, `/app/relatorios` diretamente. | Bloqueado pela rota e pela API. |
| STAFF-006 | Tentar chamar endpoints de pacientes, financeiro, equipe e prontuário por API. | 403/401; ocultar menu não é a única proteção. |
| STAFF-007 | Abrir e marcar notificações próprias. | Apenas notificações do usuário são listadas/atualizadas. |
| STAFF-008 | Alterar UUID ou tenant em URL/request. | Não consegue consultar agenda de outro usuário ou clínica. |

---

## 9. Paciente — PATIENT / portal multi-clínica

### PAT — conta e seleção de clínica

| ID | Passos | Resultado esperado |
|---|---|---|
| PAT-001 | Entrar com `joao.paciente@cliniccare.demo`. | Abre Portal do Paciente, não painel administrativo. |
| PAT-002 | Conferir seletor de clínica ativa. | Lista somente clínicas em que a conta tem vínculo. |
| PAT-003 | Selecionar Clínica Horizonte. | Novo contexto/token é emitido; nome da clínica muda e dados anteriores não permanecem visualmente na tela. |
| PAT-004 | Abrir agendamentos futuros na Clínica Horizonte. | Só agendamentos locais a esse vínculo. |
| PAT-005 | Abrir histórico passado na Clínica Horizonte. | Só atendimentos daquela clínica. |
| PAT-006 | Voltar para Clínica Modelo e repetir. | Conteúdo muda para a outra clínica sem misturar histórico. |
| PAT-007 | Recarregar navegador depois de trocar clínica. | Contexto ativo é preservado ou restaurado conforme implementação; sem retorno a tenant não autorizado. |
| PAT-008 | Tentar alterar tenantId na URL/body para clínica sem vínculo. | Backend rejeita troca. |
| PAT-009 | Tentar solicitar vínculo por `POST /portal/clinics/link` ou pela interface. | A autoassociação é bloqueada (403); a tela orienta solicitar à recepção que confirme o cadastro e crie o vínculo. |
| PAT-010 | Como equipe autorizada da clínica de destino, abrir o paciente correspondente e usar a ação de conceder acesso ao portal. | O vínculo é criado pela equipe, com identidade e cadastro local sob validação da clínica; a conta do paciente passa a listar a nova clínica. |
| PAT-011 | Tentar ver prontuário/anexo de outra clínica. | Negado; nenhum conteúdo médico compartilhado implicitamente. |

### PAT — perfil e agendamento

| ID | Passos | Resultado esperado |
|---|---|---|
| PAT-012 | Abrir perfil e conferir nome, e-mail, telefone, nascimento e dados disponíveis. | Mostra apenas perfil do paciente na clínica ativa. |
| PAT-013 | Atualizar dados permitidos e recarregar. | Alterações persistem no vínculo atual sem afetar cadastro de outra clínica. |
| PAT-014 | Abrir profissionais. | Lista profissionais da clínica ativa; modo solo mostra o próprio autônomo. |
| PAT-015 | Selecionar profissional e abrir calendário. | Dias livres aparecem verdes; dias lotados/indisponíveis vermelhos e não clicáveis. |
| PAT-016 | Tentar clicar dia vermelho. | Clique não seleciona; mensagem informa agenda cheia e orienta outra data. |
| PAT-017 | Clicar dia verde e listar horários. | Horários livres/ocupados seguem legenda de cores. |
| PAT-018 | Tentar escolher horário ocupado. | Seleção e envio são bloqueados. O paciente não vê nome nem dados de quem ocupa o horário. |
| PAT-019 | Selecionar horário livre e solicitar atendimento. | Cria pedido na clínica/profissional selecionados e aparece no portal. |
| PAT-020 | Duas contas tentarem solicitar o mesmo horário quase simultaneamente. | Uma solicitação é aceita; outra recebe aviso de indisponibilidade; não cria sobreposição. |
| PAT-021 | Escolher horário fora da jornada, no passado, com duração inválida ou fora da disponibilidade. | API rejeita mesmo que o frontend seja manipulado. |
| PAT-022 | Consultar agenda depois da solicitação. | Status correto; não confundir solicitação com atendimento concluído. |
| PAT-023 | Tentar abrir endpoint administrativo de agenda/paciente/financeiro. | Bloqueado; portal expõe somente operações de paciente. |

### PAT — documentos e pagamentos

| ID | Passos | Resultado esperado |
|---|---|---|
| PAT-024 | Abrir documentos/prontuários. | Somente registros assinados vinculados ao próprio paciente e clínica ativa. |
| PAT-025 | Abrir anexo de documento assinado. | Conteúdo abre dentro das permissões; arquivo não é exposto se registro não estiver assinado. |
| PAT-026 | Tentar URL de anexo de outra pessoa/tenant. | Negado/404. |
| PAT-027 | Abrir pagamentos. | Somente lançamentos de receita associados ao paciente e à clínica ativa. |
| PAT-028 | Conferir status pendente/pago, datas, valor e método quando disponível. | Dados iguais ao financeiro administrativo, sem mostrar dados de outros pacientes. |
| PAT-029 | Tentar alterar/excluir lançamento pelo portal ou endpoint administrativo. | Negado. |
| PAT-030 | Sair e tentar voltar a `/portal`. | Exige login novamente. |

---

## 10. Superadministrador da plataforma — SUPER_ADMIN

| ID | Passos | Resultado esperado |
|---|---|---|
| SA-001 | Executar `scripts/start-demo.sh` em instalação nova e entrar com os dados SuperAdmin de `CREDENCIAIS_DE_TESTE.txt`. | Bootstrap cria a conta local configurada no `.env.example`; credenciais só servem para demonstração local e não devem ser expostas. |
| SA-002 | Entrar em `/admin`. | Abre painel da plataforma, não dashboard de uma clínica. |
| SA-003 | Listar clínicas/tenants. | Mostra nome, e-mail, estado, assinatura e contagem resumida; sem editar prontuários. |
| SA-004 | Abrir lista de planos. | Exibe planos ativos e atributos. |
| SA-005 | Suspender tenant de teste. | Estado muda; usuários da clínica não conseguem operar conforme política de suspensão. |
| SA-006 | Reativar tenant. | Acesso volta conforme regra da assinatura. |
| SA-007 | Tentar acessar dados clínicos, prontuários ou anexos como SuperAdmin. | Não assumir acesso clínico implícito; registrar comportamento real e validar menor privilégio. |
| SA-008 | Entrar como CLINIC_ADMIN/OWNER e tentar `/admin` ou endpoints `/super-admin`. | Negado. |

---

## 11. Testes transversais — repetir para cada perfil aplicável

### SEC — autorização, tenant e sessão

| ID | Passos | Resultado esperado |
|---|---|---|
| SEC-001 | Como cada papel, abrir diretamente URL que não consta no menu. | Frontend e backend protegem a rota. |
| SEC-002 | Copiar UUID de registro de outra clínica e consultar endpoint. | Sem vazamento; 403/404. |
| SEC-003 | Alterar tenantId em body/query/header/token não assinado. | Backend mantém tenant do principal/token, não aceita tenant arbitrário. |
| SEC-004 | Repetir teste cross-tenant para paciente, usuário, agendamento, prontuário, anexo, lançamento financeiro, centro de custo e unidade. | Nenhum dado de outro tenant é lido/alterado/excluído. |
| SEC-005 | Tentar acessar com JWT expirado/inválido. | 401 e solicitação de login. |
| SEC-006 | Fazer refresh duas vezes com o mesmo token anterior. | Rotação impede replay; token antigo deixa de funcionar. |
| SEC-007 | Logout e usar refresh revogado. | Rejeitado. |
| SEC-008 | Desativar usuário e tentar refresh/login. | Sessão/acesso revogado. |
| SEC-009 | Reiniciar API com navegador autenticado. | Nova inicialização invalida sessão antiga sem apagar dados persistidos. |
| SEC-010 | Inspecionar localStorage, logs e URL. | Senhas, refresh tokens ou conteúdo clínico não aparecem em logs, query string ou telemetria indevida. |
| SEC-011 | Fazer upload com arquivo de tipo/tamanho indevido e testar path traversal em nome de arquivo. | Rejeitado; armazenamento restrito ao diretório de uploads; sem path traversal. |
| SEC-012 | Fazer upload em tenant A e tentar ler/excluir via tenant B. | Negado. |
| SEC-013 | Acessar a API por HTTP sem autenticação para endpoint protegido. | 401/403 conforme contrato; nada de dados privados. |
| SEC-014 | Testar RLS usando usuário de runtime `cliniccare_app`, sem `app.tenant_id`, depois com tenant A e tentativa tenant B. | Sem contexto: sem linhas; com A: só A; inserir/ler B é bloqueado. Não executar como role proprietário do banco. |

### DATA — validação, consistência e persistência

| ID | Passos | Resultado esperado |
|---|---|---|
| DATA-001 | Submeter campos obrigatórios vazios em cada formulário. | Mensagem específica e sem gravação parcial. |
| DATA-002 | Submeter limite máximo e um caractere acima para campos texto. | Limite é aceito; excedente rejeitado sem 500/SQL exposto. |
| DATA-003 | Repetir com e-mail, datas, CPF/documento, valor negativo e UUID inválido. | Validação correta e segura. |
| DATA-004 | Salvar registro, sair, entrar com mesmo perfil e abrir novamente. | Persistência no banco; dados não existem apenas no estado da tela. |
| DATA-005 | Abrir a mesma entidade em duas abas e alterar em ambas. | Conflito de atualização é previsível; não há sobrescrita silenciosa inesperada. |
| DATA-006 | Atualizar página durante carregamento e durante envio. | Sem duplicar operações; feedback de carregamento/erro claro. |
| DATA-007 | Testar navegação em viewport 360 px, tablet e desktop. | Sem controles inacessíveis ou scroll horizontal indevido. |
| DATA-008 | Testar teclado, foco, labels, mensagens de erro e contraste em formulários principais. | Ações sem mouse e textos legíveis. |
| DATA-009 | Mudar fuso/data e conferir agenda e relatórios. | Datas são apresentadas no fuso configurado (`America/Sao_Paulo`) sem deslocamento de um dia. |
| DATA-010 | Executar duas ações concorrentes (duplo clique/resubmit). | Não duplica paciente, atendimento, lançamento ou convite. |

---

## 12. Limitações conhecidas: testar o que existe, não presumir automação futura

Os itens abaixo são cadastros, simulações ou pontos de extensão na versão atual (v21.6). Devem ser avaliados como tais; não marcar como bug se a automação ainda não está implementada, mas registrar como requisito pendente se for necessária ao produto.

| Área | Situação documentada na v21.6 | Como testar sem expectativa falsa |
|---|---|---|
| Templates, questionários e escalas | Configurações JSON são salvas; não geram automaticamente formulários no prontuário. | Testar CRUD, persistência e validação JSON; registrar como pendência a renderização dinâmica. |
| Disponibilidade/bloqueios | Cadastros persistem; validação completa de feriados, antecedência e bloqueios não está integralmente ligada a conflito da agenda. | Testar CRUD; em separado, tentar agendamento dentro de bloqueio e registrar lacuna. Calendário público aplica regras documentadas de profissional/horário/conflitos, mas deve ser testado contra edge cases. |
| Salas/especialidades/setores | São cadastros de referência; especialidade ainda pode ser texto livre, sala texto livre e setor não altera permissões. | Testar cadastro/edição/listagem; não esperar vínculo automático onde não existe. |
| Mensagens/e-mail/WhatsApp | Modelos armazenados; não há adaptador de envio externo conectado. | Testar cadastro e visualização de modelo; não esperar disparo real. |
| Pagamento SaaS | Pagamento é simulado, sem gateway real/PIX/boleto/cartão. | Testar simulação e atualização de estado; não usar cartão real nem esperar transação bancária. |
| Assinatura clínica | Hash SHA-256 de integridade, sem ICP-Brasil/gov.br. | Testar confirmação, imutabilidade e hash; não declarar assinatura qualificada. |
| Storage | Volume local do Docker, sem antivírus/DLP/object storage/política completa de retenção. | Testar tipo, tamanho, escopo e persistência no volume; não considerar isso solução antivírus. |
| Folha | Salário fixo CLT e cálculo base de prestador conforme regra; sem encargos, tributos, benefícios, férias, 13º e convenção coletiva. | Conferir cálculo-base da aplicação; não usar como folha legal definitiva. |
| Relatórios | Agregados básicos e CSV; sem BI avançado. | Conferir somas e CSV; não esperar cubos analíticos. |
| Notificações | Central interna e lembretes internos; sem canal externo. | Conferir persistência, leitura e scheduler; não esperar e-mail/WhatsApp. |

---

## 13. Encerramento de uma rodada de testes

Antes de considerar uma versão pronta para apresentação:

- [ ] Todos os casos aplicáveis foram executados por perfil.
- [ ] Todos os fluxos críticos foram repetidos após logout/login e atualização da página.
- [ ] Todos os perfis tiveram tentativa de acesso negativo a módulos proibidos.
- [ ] Testes de isolamento entre ao menos duas clínicas foram executados.
- [ ] Agenda: conflito, horário futuro, faltas, cancelamentos, recorrência e fuso foram verificados.
- [ ] Prontuário: autoria, assinatura, imutabilidade e anexos foram verificados.
- [ ] Financeiro/folha: cálculos conferidos manualmente e CSV aberto em planilha.
- [ ] Portal: troca de clínica e privacidade de horários/pacientes foram validadas.
- [ ] Seeds de equipe, autônomos e pacientes foram conferidas.
- [ ] Builds frontend/backend e testes automatizados foram executados no mesmo commit que será apresentado.
- [ ] Falhas foram registradas e corrigidas; regressão dos casos afetados foi repetida.
- [ ] Backup e restauração de banco e anexos foram testados em ambiente descartável.

**Regra de saída:** não declarar 100% aprovado se houver caso `FALHOU`, `BLOQUEADO` ou `NÃO EXECUTADO`. Reportar a cobertura real por caso e por papel.
