# ClinicCare v18 — Autônomo sem equipe

## Objetivo

A v18 acrescenta um terceiro fluxo de uso do ClinicCare: o profissional autônomo que trabalha sozinho. O modo é selecionado durante a criação do espaço e não exige cadastro de funcionários, convites ou colaboradores fictícios.

## Cadastro do espaço autônomo

Na tela pública de cadastro, o usuário pode selecionar **Sou profissional autônomo, sem equipe**. O formulário solicita:

- Nome do consultório ou espaço de atendimento;
- Nome, e-mail, telefone e senha do proprietário;
- Especialidade/área de atuação;
- Dias da semana de atendimento;
- Horário inicial e final da agenda.

O backend cria um tenant com `operating_mode = 'SOLO'` e uma conta `CLINIC_OWNER`. A mesma conta é utilizada como proprietário e profissional responsável. Não é criado funcionário adicional.

## Comportamento do modo SOLO

- O proprietário é listado como único profissional em `GET /api/appointments/resources`.
- O proprietário pode criar e gerenciar os próprios agendamentos.
- O proprietário é exibido no portal do paciente como profissional disponível.
- A disponibilidade usa especialidade, dias e horários configurados no perfil do proprietário.
- O cadastro de funcionários e a geração/revogação de convites ficam indisponíveis.
- A página Equipe explica que o espaço não precisa de funcionários.
- A navegação oculta a opção Equipe.
- O perfil exibe uma seção para alterar especialidade e disponibilidade.

## Modo de clínica com equipe

O valor padrão da coluna `operating_mode` é `TEAM`. Portanto, clínicas existentes e novas clínicas criadas como equipe mantêm o comportamento anterior. As regras especiais de profissional proprietário só são aplicadas quando o tenant está em modo `SOLO`.

## Banco de dados

A migration `V17__modo_autonomo_sem_equipe.sql` adiciona `tenants.operating_mode`, define `TEAM` como padrão, restringe os valores a `TEAM` e `SOLO` e cria um índice auxiliar. Nenhum dado existente é removido.

## Testes recomendados no ambiente local

1. Criar uma conta selecionando **Sou profissional autônomo, sem equipe**.
2. Confirmar que o dashboard identifica o espaço como autônomo e que a opção Equipe não aparece no menu.
3. Abrir Meu perfil e alterar especialidade, dias e horários; salvar e recarregar a página.
4. Criar um paciente e um agendamento pela agenda administrativa.
5. Confirmar que o proprietário é o único profissional selecionável.
6. Acessar o portal do paciente de teste, selecionar o espaço autônomo e confirmar que o proprietário aparece como profissional disponível.
7. Tentar acessar `/api/team` e `/api/team/invitations` diretamente: a listagem deve retornar vazia e operações de escrita devem ser negadas pelo backend.
8. Criar uma clínica no modo com equipe e confirmar que convites e equipe continuam disponíveis.

## Validação nesta entrega

A estrutura do ZIP, os arquivos de configuração e as verificações estáticas devem ser conferidos na entrega. A compilação Maven, o build Vite/TypeScript completo e a execução das migrations em PostgreSQL dependem de Docker/Maven/Node dependencies no ambiente de execução. Não considerar os fluxos acima aprovados até executá-los no ambiente local.
