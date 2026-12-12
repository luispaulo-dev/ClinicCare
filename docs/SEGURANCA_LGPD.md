# Segurança e privacidade (LGPD)

## Controles incluídos

- Senhas com BCrypt custo 12.
- JWT assinado com chave HMAC configurável; access token curto e refresh token opaco rotativo (hash SHA-256 armazenado no banco).
- Revogação de refresh token em logout, alteração de senha e desativação de usuário.
- Verificação do usuário/tenant/role em cada requisição autenticada.
- Autorização de servidor por perfil e permissão via `PermissionGuard` e `@PreAuthorize`.
- Separação do papel de migração (`cliniccare`) e papel de runtime (`cliniccare_app`), sem `BYPASSRLS`.
- RLS + `FORCE ROW LEVEL SECURITY` nas tabelas centrais com `tenant_id`.
- Filtros por tenant em consultas e validação das referências de pacientes, profissionais, unidades e centros de custo.
- Acesso do terapeuta aos pacientes vinculados; acesso do paciente restrito ao seu registro.
- Vínculo de paciente com clínica adicional exige ação da equipe da clínica de destino; o endpoint de autoassociação por e-mail foi bloqueado.
- Auditoria de eventos relevantes e registro de consentimento; no cadastro público do paciente, a API exige checkbox explícito e não grava aceite automático.
- Anonimização de dados pessoais do paciente e revogação do acesso ao portal.
- Anexos em diretório segregado por tenant/registro, nome físico aleatório, limite de 15 MB e allowlist básica de MIME/assinatura.
- Agenda restrita de STAFF não retorna nome, ID ou dado identificável do paciente.

## Ressalvas técnicas conhecidas

- `app_users` e `refresh_tokens` ainda não usam RLS nas migrations desta versão. As operações normais aplicam filtros e verificações na aplicação, mas essas tabelas permanecem como exceção à defesa em profundidade do PostgreSQL. Não classifique o isolamento multitenant como integralmente validado até revisar login, refresh, bootstrap e consultas administrativas para introduzir políticas sem bloquear autenticação.
- O cadastro público de paciente exige aceite explícito, porém isso, isoladamente, não constitui parecer de adequação legal nem define a base legal aplicável a cada tratamento.
- O portal permite alternar somente entre clínicas às quais a equipe já vinculou a conta. O paciente não cria novos vínculos sozinho.

## Recomendações obrigatórias antes de produção

1. Exigir HTTPS, segredos gerenciados e rotação de chaves; substituir todas as senhas de exemplo.
2. Revisar o threat model, CORS, cabeçalhos, rate limiting, proteção contra brute force, bloqueio progressivo e monitoramento.
3. Implementar MFA para perfis administrativos e política de sessão/dispositivo.
4. Revisar base legal, finalidade, transparência, contratos controlador-operador, retenção, descarte, direitos dos titulares e processo de incidentes com assessoria jurídica/DPO.
5. Implementar criptografia de backups e, conforme análise de risco, criptografia de dados e anexos em repouso.
6. Mover anexos para object storage privado, adicionar verificação antivírus, logs de download e retenção/descarte automático.
7. Validar assinatura digital com profissional jurídico/técnico; a assinatura atual é apenas hash de integridade e **não é ICP-Brasil**.
8. Fazer pentest, análise de dependências/SBOM, teste de isolamento multi-tenant e revisão dos relatórios/auditoria.
9. Rever exposição de dados em logs, exportações, CSV, erros, telemetria e ferramentas administrativas.
10. Testar restore de backup, RPO/RTO, alta disponibilidade e plano de continuidade.

## Observação

O sistema é uma base de MVP e não constitui certificação de conformidade LGPD, segurança clínica ou assinatura digital. Não use dados reais de saúde até completar a validação técnica, legal e organizacional aplicável.


## Imutabilidade dos registros assinados

Após a assinatura, o conteúdo do registro e sua lista de anexos ficam bloqueados para inclusão, alteração ou exclusão pela API. Os anexos precisam ser enviados antes da assinatura. A assinatura simples calcula SHA-256 sobre o conteúdo do registro e metadados de identificação; ela não substitui certificado digital ICP-Brasil nem serviço de assinatura qualificada.
