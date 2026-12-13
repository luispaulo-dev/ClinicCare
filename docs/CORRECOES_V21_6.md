# Correções v21.6 — segurança do portal, autoria clínica e previsibilidade comercial

## Escopo

Esta revisão parte do pacote v21.5 e do novo parecer recebido. Foram priorizados os pontos de risco de prontuário, associação de identidade no portal, exposição da infraestrutura, consistência de agendamento e regras de assinatura. Não houve refatoração ampla da estrutura React/Spring.

## Correções incluídas

### Crítico

1. **Vínculo do portal por código individual:** a equipe gera um código aleatório de uso único para um paciente específico. O banco armazena somente SHA-256 do código; o código expira em 24 horas, códigos anteriores ativos são revogados e o resgate é protegido por lock transacional. O cadastro de paciente exige o código, e o diretório público de clínicas não retorna uma lista de estabelecimentos. O vínculo para outra clínica também exige código emitido pela equipe de destino. A captura da política de privacidade continua obrigatória na interface e no backend.
2. **Autoria e assinatura do prontuário:** apenas terapeuta ou proprietário que tenha especialidade profissional pode criar registros clínicos. Quando há agendamento, apenas o profissional responsável pelo atendimento pode criar o registro. Apenas o autor pode editar um rascunho e assiná-lo. O campo `signed_by` registra o signatário e integra o hash de integridade; leitura, alteração, assinatura, pré-visualização e download de anexos geram eventos de auditoria.
3. **Docker e pgAdmin:** pgAdmin usa modo servidor/autenticação, exige senha no `.env` e está limitado a `127.0.0.1`. PostgreSQL, API e frontend também só publicam portas em loopback. O container `tests` pertence ao profile `test` e não sobe no `docker compose up` padrão.
4. **Segredos e contas demo:** `.env.example` não contém valores secretos e o ZIP não distribui `.env`. Uma instalação nova gera segredos aleatórios de 32 bytes ou mais. A configuração Java não contém segredo JWT padrão. `DEMO_SEED_ENABLED` é falso por padrão; nesse modo, o bootstrap desativa contas `@cliniccare.demo` e `@teste.demo` e troca seus hashes por valores aleatórios. O script `start-demo.sh` habilita a massa fictícia somente para execução local de demonstração.

**Limitação de compatibilidade Flyway:** as migrations V4–V18 antigas não foram reescritas, pois isso alteraria checksums em bancos já instalados. Assim, os dados fictícios históricos ainda são inseridos pela cadeia antiga; a proteção padrão é desativar as contas na inicialização quando `DEMO_SEED_ENABLED=false`. Uma separação integral dos scripts de massa demo em um pacote de seeds opcional continua recomendada para uma distribuição comercial futura.

### Alto — agenda, telas e assinaturas

5. O perfil `STAFF` com especialidade pode ser profissional da agenda. A busca de profissionais do portal segue a mesma regra e também permite o proprietário que possua especialidade profissional.
6. Foram acrescentadas telas de edição/remarcação de atendimento, edição de rascunho de prontuário, edição de lançamento financeiro e alteração de senha. A API continua responsável pela autorização e validação; a interface não é a única barreira.
7. Pedido de atendimento do portal permanece com status `REQUESTED` e gera notificações internas para proprietário, administrador, coordenação e recepção.
8. Exportação da agenda usa nomes de pacientes e profissionais em vez de UUIDs; o CSV financeiro formata valores com vírgula decimal e separador apropriado para Excel pt-BR.
9. O link de ajuda usa o caminho relativo do Swagger servido pelo Nginx. A tela de cadastro passa a iniciar com o tipo proprietário; o cadastro de paciente só é possível com código individual.
10. Novos cadastros começam no plano Clínica em trial de 14 dias. Os endpoints de agenda e prontuário também verificam a assinatura, além dos módulos financeiros, relatórios e portal já protegidos. Após o trial expirar, a sessão de login continua possível para consultar e regularizar a assinatura, mas os módulos pagos protegidos deixam de funcionar.
11. Somente o proprietário pode solicitar cancelamento. O status passa a `CANCEL_REQUESTED`, preservando o acesso até o vencimento; após a data final, a camada de planos bloqueia os módulos protegidos. `BILLING_SIMULATION=false` desativa o endpoint de pagamento simulado.
12. Atendimentos concluídos ou encerrados não podem ser editados nem cancelados pela API. As transições de status também são validadas no backend.

### Médio — consistência, auditoria e infraestrutura

13. A regra individual de faltas é aplicada aos cálculos de folha/relatórios conforme o tipo de vínculo.
14. O lembrete de vencimento itera as clínicas com contexto tenant independente para evitar consultas cruzadas sob RLS.
15. A política de privacidade foi ligada à tela de cadastro; consentimento exige ação explícita. Eventos de leitura/alteração/assinatura de prontuário e acesso a anexos são auditados. Exportação/anonymização integral de todos os dados e documentos ainda precisa de uma rodada dedicada de validação LGPD.
16. Login aplica limite de cinco falhas por combinação de IP e e-mail em uma janela de 15 minutos. A lista pública de clínicas foi removida.
17. A migration V19 cria índice único de e-mail por clínica e constraints PostgreSQL para impedir sobreposição de horários do mesmo paciente ou profissional. A migration verifica duplicidades antigas e interrompe com mensagem explícita para correção manual antes de criar os índices/constraints.
18. O proprietário com especialidade pode ser selecionado como profissional também em clínica com equipe; o modo autônomo continua aceitando o proprietário como único profissional.
19. O Nginx adiciona cabeçalhos de proteção e oculta a versão. A versão de `react-router-dom` foi atualizada para a linha 7.18.7 em resposta ao alerta de segurança reportado; não foi possível compilar novamente neste ambiente. A remoção do `bootId` do JWT evita deslogar usuários a cada reinício da API, desde que `JWT_SECRET` permaneça igual.

## Planos comerciais registrados

A migration V20 cria Solo (R$ 59 / equivalente anual R$ 49; 1 profissional), Consultório (R$ 129 / R$ 109; até 3), Clínica (R$ 279 / R$ 232; até 8) e Rede (R$ 549 / R$ 457; até 20). Pacientes e usuários administrativos são ilimitados. Novos trials usam o plano Clínica por 14 dias.

Os valores anuais são equivalentes mensais informativos: o MVP não implementa cobrança anual. A promoção de 30% para as dez primeiras clínicas também não está automatizada, pois não existe gateway de pagamento. Pagamentos continuam simulados e devem ser apresentados como tal.

## Pontos ainda não resolvidos / ressalvas

- Não há integração de e-mail ou WhatsApp, pacotes de sessões, cobrança automática gerada pelo atendimento ou integração de convênios. São itens de roadmap, não funcionalidades entregues.
- A disponibilidade profissional, feriados e bloqueios ainda não estão completamente integrados às regras de criação de agenda administrativa; a validação de disponibilidade está presente no pedido do portal, mas precisa de cobertura unificada nos fluxos internos.
- A interface de centros de custo e alguns fluxos analíticos continuam aquém de uma solução comercial completa.
- A assinatura do prontuário é eletrônica simples com hash de integridade, não ICP-Brasil.
- O vínculo de identidade no portal usa código de uso único e melhora substancialmente a associação, mas não substitui validação documental ou verificação de identidade forte.
- `app_users` e `refresh_tokens` ainda não possuem RLS dedicado como as tabelas clínicas/financeiras. As operações comuns seguem filtros de tenant na aplicação; a proteção em nível de banco continua sendo melhoria importante.
- O rate limiter de login é em memória por instância; para múltiplas réplicas deve ser movido para Redis ou WAF.
- O ZIP não contém `package-lock.json`: a tentativa de gerar lockfile não concluiu porque o registry npm não respondeu. Não foi fabricado lockfile manualmente. O frontend ainda usa `npm install` e não há garantia de reprodução byte a byte das versões resolvidas.
- A cobertura global de 97% não está atingida/comprovada. O usuário informou que a versão anterior passou no build e em 36 testes frontend com 17% de cobertura; isso não comprova a cobertura nem os testes da v21.6.

## Validação disponível nesta geração

Verificações estáticas executáveis nesta estação: estrutura do ZIP, contagem de migrations (20), ausência de `.env` real e de dump de banco, JSON do `package.json`, sintaxe Bash e parse dos arquivos YAML. Não foi possível executar Docker, PostgreSQL, Maven ou a instalação/build npm nesta estação. Portanto, a migration V19/V20, os testes backend, o build React e a bateria E2E da v21.6 ainda precisam ser executados no ambiente Docker local antes de considerar a entrega aprovada.

Comandos recomendados após extrair:

```bash
sudo bash scripts/start-demo.sh
sudo bash scripts/test-frontend-docker.sh
sudo bash scripts/test-backend-docker.sh
sudo bash scripts/test-e2e-docker.sh
```

Ou execute a sequência completa:

```bash
sudo bash scripts/start-and-test.sh
```
