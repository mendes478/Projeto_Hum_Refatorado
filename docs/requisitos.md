# Comunicação Interna HUM — Análise de Requisitos

> Transcrição do documento da equipe (Google Docs), organizada para consulta rápida pelo time.
> Disciplina Laboratório de Computação Aplicada (12038), DIN/CTC/UEM, 2026 —
> Profa. Raqueline Penteado. Equipe: Daniel Augusto Canhe, Ideraldo Luis Trentini Júnior,
> Jennifer Caroline Karoleski Borges, Kawã Gabriel Mendes da Silva, Paulo Guilherme Schnaufer.
>
> A tabela de rastreabilidade no fim liga cada requisito às issues do Linear e ao código.

## 1. Visão geral

A aplicação busca melhorar o alcance e permitir a análise de métricas da comunicação do Hospital
Universitário Regional de Maringá (HUM), feita pelo Setor de Comunicação.

Hoje a comunicação usa o HubSpot para mandar e-mails com as notícias para o e-mail de cada
diretoria, que os repassa aos colaboradores sob sua supervisão. Assim não é possível saber
quantos colaboradores tiveram acesso às notícias, e nem todas as diretorias leem os e-mails
(de 12% a 34% dos responsáveis pela disseminação os ignoravam).

Por isso é preciso uma comunicação mais direta entre o Setor de Comunicação e os colaboradores,
com maior disseminação das notícias e análise do impacto e das métricas de alcance.

- **Usuário interno / administrador:** funcionário do Setor de Comunicação que envia as notícias.
- **Usuários externos / receptores:** colaboradores do HUM e pessoal do Centro de Ciências da Saúde (CCS).

## 2. Requisitos funcionais

| ID | Requisito | Prioridade |
| --- | --- | --- |
| B1 | **Importação de contatos.** Cadastro em lote de usuários externos a partir da lista do cartão ponto ou de outras listas com as informações de comunicação (celular e e-mail). Extrair diretoria, departamento ou se é aluno/professor, quando a lista tiver. A única informação realmente necessária é o contato (celular ou e-mail, se possível ambos). A inserção é feita pelo usuário interno. | Importante |
| B2 | **Segmentação de público.** Envio para grupos específicos: diretorias, departamentos, alunos ou professores da UEM. | Importante |
| B3 | **Disparo multicanal.** Envio simultâneo por WhatsApp e e-mail, sem reenvio manual. O receptor recebe por **apenas um** dos meios se tiver celular e e-mail cadastrados. | Importante |
| B4 | **Agendamento de envios.** Programar data e hora do disparo da campanha. | Importante |
| B5 | **Dashboard de métricas.** Tela inicial com número total de acessos, taxas de abertura e momento de maior engajamento. | Importante |
| B6 | **Mapa de calor.** Visualização gráfica das áreas/links de maior interesse dentro da notícia. | Desejável |
| B7 | **Geração de relatórios.** Exportação de métricas de impacto em PDF ou Excel. | Importante |
| B8 | **Gestão de opt-out.** O usuário externo pode se descadastrar via link na mensagem ou pelo administrador. | Importante |

## 3. Requisitos não funcionais

| ID | Requisito |
| --- | --- |
| C1 | **Segurança.** Tratar os dados (nome, celular, e-mail) seguindo rigorosamente a LGPD. |
| C2 | **Eficiência.** Tempo de resposta de busca e disparo dentro do aceitável, para evitar falhas de integração. |
| C3 | **Portabilidade.** Dashboard funcional em diferentes sistemas operacionais (Java). |
| C4 | **Integração.** (1) O dashboard é cliente das APIs do Brevo. (2) O e-mail é gerido nativamente pelo Brevo. (3) O WhatsApp é integrado via API de terceiros que transmita as mensagens disparadas. |

## 4. Requisitos de negócio

- **D1 — Custo de operação.** Idealmente sem custo financeiro; se houver, o mínimo possível para o funcionamento pleno (custo gera burocracia e risco de continuidade).
- **D2 — Conformidade com a LGPD (Lei 13.709/2018).** Armazenamento e uso dos dados restritos à finalidade de comunicação interna do hospital. Nenhuma informação de contato pode ser exposta a outros receptores durante os disparos.

## 5. User stories

Usuário interno (gestor de comunicação):

- **E1 — Segmentação do público:** "quero segmentar o público para que apenas os enfermeiros recebam notícias específicas do setor."
- **E2 — Mapa de calor:** "quero visualizar um mapa de calor para entender qual conteúdo chama mais atenção dos servidores."
- **E3 — Atualização de contatos:** "quero importar a lista do cartão ponto para atualizar os contatos de forma automatizada."
- **E4 — Envio unificado de newsletter:** "quero uma opção para enviar a newsletter pelo WhatsApp e e-mail ao mesmo tempo, sem necessidade de reenvio."
- **E5 — Métricas precisas:** "se possível, ter métricas mais precisas de acessos e engajamento do que a API do Google fornece."
- **E6 — Login:** "gostaria de login com e-mail e senha, a fim de evitar acessos indesejáveis."
- **E7 — Tela inicial de campanha:** "gostaria que as métricas ficassem expostas logo na tela inicial de acesso à determinada campanha."
- **E8 — Horário de acesso:** "gostaria de uma estatística de que horário os receptores mais acessaram a newsletter."
- **E9 — Geração de relatórios:** "gostaria de gerar relatórios, em PDF ou Excel, de campanhas específicas, com métricas relevantes."
- **E10 — Descadastramento I:** "gostaria de descadastrar um receptor do banco de contatos, devido à alta rotatividade dos funcionários."
- **E11 — Estudantes e professores da UEM:** "gostaria que o sistema solucionasse o envio de notícias para estudantes e professores do CCS."

Usuários externos (receptores):

- **E12 — Comunicação pelo WhatsApp:** "quero receber a notícia no WhatsApp para ter acesso rápido sem abrir o e-mail."
- **E13 — Descadastramento II:** "quero ter a opção de me descadastrar a qualquer momento para respeitar minha privacidade."

## 6. Critérios de aceitação

### 6.1 Critérios detalhados (checklists do documento)

**Segmentação do público**
- [ ] Ao criar uma campanha, o usuário vê num campo específico todos os segmentos possíveis.
- [ ] Pode adicionar um segmento, que entra na lista de segmentos escolhidos (visível, para ter controle).
- [ ] Pode remover um segmento da lista de escolhidos.
- [ ] Existe a opção "todos os segmentos", para não adicionar um por um.

**Envio unificado de newsletter**
- [ ] Após criar a newsletter, o usuário escolhe o meio: WhatsApp, e-mail ou ambos.
- [ ] Ao liberar a newsletter, o sistema envia pelos canais escolhidos.

**Atualização de contatos**
- [ ] O usuário envia o arquivo (lista do cartão ponto ou lista com e-mails de docentes e discentes).
- [ ] O arquivo precisa estar formatado com as informações nos campos corretos.
- [ ] Se o arquivo estiver mal formatado, a atualização não ocorre. Cada linha precisa de CPF válido e do mínimo para envio (telefone ou e-mail; um dos dois basta); senão, a linha é recusada e vai para uma planilha de linhas recusadas, com uma coluna "Erro" explicando o motivo, que pode ser baixada após a importação.
- [ ] O usuário escolhe se a atualização é com sobreposição ou com remoção.
- [ ] O sistema mostra mensagem de sucesso, ou de erro caso contrário.

**Mapa de calor** — sem checklist no documento (ver E2 abaixo).

### 6.2 Critérios por user story (Dado / Quando / Então)

| Story | Critério |
| --- | --- |
| E1 | Dado que o gestor está na criação de campanha, quando selecionar o filtro de cargo ou departamento (ex.: enfermeiros), então o sistema lista apenas os contatos correspondentes e envia exclusivamente a esse grupo. |
| E2 | Dado que uma campanha foi finalizada, quando o gestor acessar a análise da campanha, então o sistema exibe um mapa de calor com as áreas e links de maior densidade de cliques. |
| E3 | Dado que o gestor tem o arquivo do cartão ponto, quando fizer o upload (CSV/Excel), então o sistema processa, valida e-mails/celulares e atualiza o banco sem duplicidade. |
| E4 | Dado que a newsletter foi redigida, quando o gestor acionar o disparo multicanal, então envia simultaneamente via WhatsApp e e-mail, priorizando um canal se ambos estiverem disponíveis, para evitar spam ao mesmo usuário. |
| E5, E7, E8 | Dado que o gestor acessa a tela inicial da campanha, quando o dashboard carregar, então exibe em tempo real o total de acessos, a taxa de abertura e o gráfico de horários de maior engajamento. |
| E6 | Dado que alguém tenta acessar o sistema, quando inserir e-mail e senha cadastrados, então o acesso só é liberado se estiverem corretos, bloqueando acessos não autorizados. |
| E9 | Dado que uma campanha foi concluída, quando o gestor clicar em "Exportar relatório", então é gerado um PDF ou Excel com todas as métricas de impacto e engajamento. |
| E10 | Dado que um funcionário foi desligado, quando o gestor buscar o contato e clicar em "Remover", então o contato é excluído permanentemente da lista de disparos ativos. |
| E11 | Dado que há novos alunos e professores no CCS, quando a lista da UEM for importada, então o sistema os categoriza para receberem as notícias do setor acadêmico. |
| E12 | Dado que o receptor tem celular cadastrado, quando uma notícia for disparada, então recebe no WhatsApp o link ou resumo da notícia de forma legível. |
| E13 | Dado que o receptor recebeu uma mensagem, quando clicar no link de opt-out do rodapé, então a solicitação é registrada na hora e ele não recebe novas mensagens até um novo cadastro. |

### 6.3 Critérios globais

- **LGPD:** dados de contato criptografados ou protegidos, nunca exibidos a outros receptores (cópia oculta obrigatória).
- **Custo:** usar preferencialmente as camadas gratuitas das APIs (Brevo) ou integrações de baixo custo.
- **Portabilidade:** acessível via navegador em Windows, Linux e macOS.

## 7. Rastreabilidade (requisito → Linear → implementação → verificação)

Verificação em 29/10/2026: testes automáticos (`mvn verify`) e roteiro pelas telas, com e-mail real
pelo Brevo e WhatsApp real pela InChats/ZapSac.

| Requisito | Issue / CA | Onde está no código | Verificação |
| --- | --- | --- | --- |
| B1, E3, E11 | HUM-15 / CA-01 | `importacao/Planilha`, `importacao/ImportacaoContatos`, `ContatoService.importar`, modal "Importar Contatos" em `contatos.zul` | OK — CSV/Excel, colunas de diretoria/setor/curso viram segmentos, linhas sem CPF válido ou sem contato válido são recusadas e baixadas numa planilha com o erro, sobrepor ou substituir |
| B1 | HUM-14 / CA-02 | `ContatoService.cadastrar`, modal "Adicionar Contato" | OK — exige celular ou e-mail; aparece na listagem |
| B1 | HUM-13 | `contatos.zul`, `ContatoDAO.buscar` | OK — busca por nome, CPF, telefone ou e-mail; filtros por segmento e situação |
| B2, E1 | HUM-18 / CA-03 | Público em `campanha.zul`, `ContatoDAO.destinatarios` | OK — lista todos os segmentos e "Todos os contatos"; escolhidos ficam visíveis e removíveis; só o segmento recebe |
| B2 | HUM-19 / CA-04 | Modal "Segmentos" (criar, "Incluir marcados") | OK |
| B2 | HUM-20 / CA-05 | Modal "Segmentos" (renomear, excluir); público da campanha guardado no envio | OK — campanhas enviadas mantêm o público e as métricas |
| B3, E4, E12, C4 | HUM-24, HUM-17, HUM-22, HUM-36 / CA-06 | `CampanhaService.planejar`, `Disparo`, `mensagem/Montador*`, `Brevo`, `InChats` | OK — e-mail e WhatsApp no mesmo disparo, um canal por pessoa (prioridade configurável), link rastreado no WhatsApp |
| B4 | HUM-28 / CA-07 | `CampanhaService.agendar`, `Agendador` | OK — verifica a cada minuto e dispara no horário |
| B5, E5, E7, E8 | HUM-21 / CA-08 | `index.zul` (Início), `relatorios.zul`, `Metricas`, `ResumoMetricas`, `SincronizacaoEventos` | OK — total de acessos, taxas de abertura e cliques, horário de pico; atualiza sozinho |
| — | HUM-30 / CA-09 | Períodos em Início e Relatórios | OK — último mês/semestre/ano, com comparação ao período anterior; vale também para a campanha escolhida |
| B6, E2 | HUM-31 | Mapa de calor em `relatorios.zul` (link × dia da semana) | OK |
| B7, E9 | HUM-25 / CA-10 | `relatorio/RelatorioPdf` e `relatorio/RelatorioExcel`, "Exportar" em Relatórios | OK — do período ou da campanha escolhida |
| — | HUM-29 / CA-11 | `CampanhaService.clonar` | OK — cópia em rascunho, sem datas |
| B8, E10 | HUM-27 / CA-12 | Coluna "Situação" e "Remover marcados" em contatos | OK — descadastrado não recebe; remoção é definitiva |
| B8, E13 | HUM-26 / CA-13 | `descadastro.zul`, link no rodapé de cada mensagem | OK — sem login e sem mostrar dados do contato |
| E6 | HUM-11, HUM-12 / CA-14 | `login.zul`, `FiltroAutenticacao`, `ContaService` | OK — rotas protegidas, senha com PBKDF2, recuperação por e-mail, gestão de contas |
| C1, D2 | HUM-16 / CA-15 | Uma mensagem por destinatário, aviso de consentimento no rodapé, segredos só no `.env`, contatos de teste fora do Git | OK |
| C2, C3, D1 | — | Java 11 no navegador; Brevo gratuito (300/dia) | OK |
