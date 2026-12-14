# Correções v21.7 — segurança de demo/produção, menor privilégio e planos

Versão gerada a partir da análise profunda da v21.6. Objetivo: demonstrar com segurança,
preparar piloto com dados reais e alinhar preços ao mercado brasileiro.

## Como rodar (extrair e rodar)

```bash
unzip ClinicCare_v21_7.zip
cd ClinicCare_v21_7
sudo bash scripts/start-demo.sh
# abrir http://localhost:5174
```

A v21.7 usa **volumes Docker novos** (`cliniccare_v21_7_*`). Dados de versões anteriores
permanecem intactos nos volumes antigos e não são migrados automaticamente — as
migrations demo mudaram de lugar e a V5 foi corrigida, então reaproveitar o banco antigo
sem `flyway repair` quebraria a subida. Para produção/piloto sem massa demo, suba com os
defaults do Compose (seed desligado, billing desligado, Flyway só `db/migration`).

## P0 corrigidos

- **Seed demo separado:** migrations de massa fictícia (V4, V10, V11, V12, V16, V18)
  movidas para `db/demo`. Produção roda só `db/migration` e nasce sem usuários/clínicas
  demo. O script de demonstração habilita explicitamente
  `SPRING_FLYWAY_LOCATIONS=classpath:db/migration,classpath:db/demo` e
  `DEMO_SEED_ENABLED=true`.
- **Billing seguro por padrão:** `BILLING_SIMULATION=false` fora da demo; troca de plano
  sem simulação retorna 403 (exige checkout/gateway); assinatura ativa/cancelada vencida
  além de 3 dias de carência não libera recursos; trial vencido bloqueia escrita.
- **Superfície técnica fechada:** pgAdmin só no profile `admin-tools`; Swagger/OpenAPI
  desligados por padrão (`SPRINGDOC_ENABLED=false`) e sem proxy no Nginx; Actuator não é
  exposto pelo frontend; link de documentação removido da interface do cliente.
- **Bug de instalação nova corrigido:** a massa demo tinha um atendimento sobreposto ao
  da V5 e a migration V19 (constraint anti-sobreposição) barrava a primeira subida.
  Horário do atendimento fictício da V5 ajustado.

## P1 corrigidos

- **Menor privilégio:** administrador sem prontuário/LGPD/escrita de plataforma;
  coordenação sem prontuário, financeiro, folha e escrita de catálogos; folha só para
  proprietário/administrador (`PAYROLL_READ`); admin não cria/promove/redefine senha de
  admin/owner; guardas de rota no frontend por papel, feature de plano, modo solo e
  vínculo, além do menu.
- **Sessão resiliente:** falha transitória não apaga tokens; 401 sem refresh expira a
  sessão; revalidação via `/auth/me`; corrida login/bootstrap tratada; senha temporária
  força troca no primeiro acesso (`mustChangePassword`).
- **Auth endurecida:** rate limit com TTL em login/registro/convite/código/refresh, IP
  sem confiar em `X-Real-IP`, mensagem genérica para e-mail duplicado, BCrypt dummy,
  política única de senha 12–72, refresh com rotação atômica e revogação da família em
  reuso, troca de senha invalida access tokens antigos.
- **LGPD:** anonimização em cascata (agenda, financeiro, rascunhos, anexos, códigos,
  vínculos e conta do portal), exportação com agenda/prontuários assinados/financeiro/
  consentimentos, consentimento com origem/ator/IP, auditoria com IP e grants mínimos
  (auditoria só SELECT/INSERT, planos só SELECT).
- **Portal:** limite de 3 solicitações pendentes, expiração de pedidos após 48h, vínculo
  só após confirmação e pagamentos sem cancelados.
- **Gates de plano:** folha e centros de custo exigem as features; escrita bloqueada com
  assinatura/trial vencidos; downgrade valida profissionais e unidades.
- **Validações e regras:** agenda (fim>início, duração, preço, passado, recorrência),
  prontuário (paciente ativo, limites, hash de assinatura mais completo, anexos só do
  autor/owner, DOCX com limite de expansão), financeiro (status/`paidAt` coerentes,
  cancelado não baixa, vencidos no resumo), CSV anti-injeção de fórmula e período
  limitado, folha incluindo inativos com produção e rótulos corrigidos.
- **Frontend:** payloads que zeravam responsável/faltas CLT corrigidos, prontuário
  reaplica filtro após criar, busca sem acentos, saudação por horário, Error Boundary,
  modal/menu acessíveis, contraste e alvos maiores, validações e trava de duplo envio.
- **Build reproduzível:** `package-lock.json` versionado, `npm ci` em Docker/CI/scripts,
  `.dockerignore`, dependências mortas removidas.
- **Testes alinhados:** backend (permissões, planos, senha, integração no fluxo de código
  do portal) e frontend/E2E (portal sem botão inexistente, menor privilégio).

## Planos comerciais (V21)

Solo **R$ 79** · Consultório **R$ 219** (até 3 profissionais) · Clínica **R$ 499**
(até 8) · Rede **R$ 999** (até 20 profissionais/5 unidades). Anual = 10 mensalidades.
Recepção, administradores e pacientes ilimitados. Detalhes em
`docs/PLANO_COMERCIAL_V21_7.md`. A feature “API” foi desligada no Rede até existir API
pública documentada.

## Validação executada nesta geração

- Backend: compilação completa (main + testes) e **43 testes unitários passando**.
- Frontend: `npm ci`, **38 testes passando** e build de produção OK.
- Stack nativa sem Docker: PostgreSQL 16 + backend com Flyway demo (V1–V21) subiu com
  health `UP`; login da proprietária demo OK; planos retornam 79/219/499/999; folha
  200 para proprietária e **403 para coordenação**; Swagger responde 404; frontend
  buildado servido localmente.
- Não executado aqui por ausência de Docker: `docker compose up`, E2E Playwright completo
  e teste de integração Testcontainers. Rode `sudo bash scripts/start-and-test.sh` na
  máquina com Docker para a bateria completa.

## Ainda é roadmap (não vender como funcional)

Pagamento real/gateway e cobrança anual integrada, validação de e-mail/CPF, recuperação
de senha por e-mail, MFA, WhatsApp oficial, TISS/convênios, prescrição digital,
telemedicina, NFS-e, API pública, folha oficial/eSocial, paginação completa das
listagens, refresh token em cookie HttpOnly e automações de catálogos (templates,
questionários, bloqueios e disponibilidade ainda são cadastros de referência).
