# ClinicCare v15 — ajustes de prontuário, perfil, relatórios e demonstração

## Prontuário e anexos

- A tela de detalhe do registro clínico lista os anexos com ação explícita **Abrir arquivo** e **Excluir**.
- PDF, JPG/PNG e TXT são exibidos no modal de pré-visualização; DOCX é convertido para uma visualização HTML simples. A rota de conteúdo usa `Content-Disposition: inline`.
- A inclusão e a exclusão ficam disponíveis somente antes da assinatura e para perfis com `CLINICAL_WRITE`. Depois de assinado, o conteúdo e os anexos ficam bloqueados para preservar a integridade do registro.
- O botão **Adicionar anexo** aceita PDF, JPG, PNG, TXT e DOCX, respeitando o limite existente de 15 MB.

## Perfil e foto

- O nome do usuário no canto superior direito abre `/app/perfil`.
- O usuário pode enviar ou remover foto JPG/PNG de até 5 MB.
- As imagens ficam no volume persistente `cliniccare_uploads`, dentro da pasta `profiles`, e a API só as entrega ao usuário autenticado correspondente.

## Remuneração PJ sem atendimento

- Terapeutas PJ continuam sendo calculados pelo valor/hora e pelas regras de faltas selecionadas.
- PJ de funções administrativas (por exemplo, coordenação, recepção, apoio e administração) usam um valor bruto mensal configurado no cadastro da equipe. Nesta versão, Proprietário e Administrador da clínica possuem permissão para editar remuneração; não existe um papel autônomo de RH no modelo atual.
- A folha proporcionaliza valores fixos pelo número de dias cobertos em cada mês do intervalo solicitado. Para intervalos que abrangem mais de um mês, cada mês é calculado proporcionalmente aos seus próprios dias.
- CLT permanece com salário fixo. Faltas ficam no histórico da agenda e não geram desconto automático nesta versão.

## Relatórios por intervalo

- Os seletores usam `input type=date`; não é necessário digitar mês no formato `AAAA-MM`.
- Financeiro, agenda e folha permitem selecionar início e fim do período, inclusive atravessando meses e anos.
- A tela de detalhamento da folha preserva as datas informadas ao abrir a memória de cálculo.

## Massa de demonstração (migration Flyway V11)

A migration `V11__perfil_foto_relatorios_e_massa_demo.sql` adiciona os campos de foto e, nas duas clínicas fictícias já criadas pela V10:

- Salas: Consultório 01, Consultório 02 e Sala de atividades em grupo.
- Templates: Evolução clínica padrão e Avaliação inicial.
- Questionários: Questionário de satisfação e Triagem inicial multidisciplinar.
- Escalas, disponibilidade, bloqueio de agenda e modelos de comunicação.
- Centros de custo para clínica, administração, pessoal e infraestrutura.
- Três agendamentos demonstrativos por paciente/profissional vinculado, distribuídos entre passado, período recente e futuro; status incluem concluído, agendado e faltas justificadas/injustificadas.
- Registros clínicos fictícios em rascunho para os atendimentos concluídos.
- Receitas para atendimentos concluídos e agendados (não cria receita para faltas), despesas de remuneração por colaborador e despesas operacionais fictícias.

Os dados não são dados clínicos reais. As notas de agenda e os textos do prontuário identificam seu caráter demonstrativo. A execução é automática pelo Flyway na inicialização da API e é idempotente para os IDs criados por esta migration.

## Configurações

O card **Privacidade e segurança** foi mantido. Ele resume controles que ajudam a entender o isolamento por clínica, autenticação e assinatura clínica; não é uma configuração redundante nem interfere no fluxo principal.

## Verificações desta entrega

- Sintaxe TS/TSX: analisada por TypeScript `transpileModule` em todos os 12 arquivos, sem diagnósticos de sintaxe.
- Build TypeScript/Vite completo: não executado porque `npm install` não concluiu dentro do ambiente de auditoria. A transpilação sintática foi repetida após os ajustes e não apontou erros.
- Build Maven/Spring Boot e execução do Flyway em PostgreSQL: não executados neste ambiente (Maven e Docker não estão disponíveis).
- A migration V11, o upload de foto no volume, a pré-visualização real de anexos e os fluxos de ponta a ponta ainda precisam ser validados ao executar `sudo docker compose up -d --build` localmente.
